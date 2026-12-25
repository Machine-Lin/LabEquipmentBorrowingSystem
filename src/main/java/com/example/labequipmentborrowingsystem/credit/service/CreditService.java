package com.example.labequipmentborrowingsystem.credit.service;

import com.example.labequipmentborrowingsystem.borrow.repository.BorrowRecordRepository;
import com.example.labequipmentborrowingsystem.common.constant.ConfigKeys;
import com.example.labequipmentborrowingsystem.common.util.DateTimeUtil;
import com.example.labequipmentborrowingsystem.credit.entity.CreditDeduction;
import com.example.labequipmentborrowingsystem.credit.repository.CreditDeductionRepository;
import com.example.labequipmentborrowingsystem.system.service.SystemConfigService;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 信用分服务。
 * 信用分实时计算：基础分（默认 100） - 历史逾期扣分 - 失信扣分（归还声明与验核不符）
 *   - 设备损坏扣分 - 设备丢失扣分，下限 0。
 * 逾期扣分 = 历史逾期次数 × 每次逾期扣分（实时累计，不落库）；
 * 失信/损坏/丢失扣分通过 t_credit_deduction 表记录（按 deductionType 区分，同一借用记录同类型只扣一次）。
 * 统一由本服务提供查询/明细/扣分入口，保证 AI 审批、用户中心、管理员用户列表数据一致。
 */
@Service
public class CreditService {

    public static final int DEFAULT_FULL_SCORE = 100;
    public static final int DEFAULT_DEDUCT_PER_OVERDUE = 10;
    public static final int DEFAULT_DEDUCT_MISMATCH = 10;
    public static final int DEFAULT_DEDUCT_DAMAGE = 20;
    public static final int DEFAULT_DEDUCT_LOST = 50;
    /** 违规扣分恢复天数：违规发生后超过该天数（期间无新违规）扣分自动恢复，记录仍保留 */
    public static final int DEFAULT_RESTORE_DAYS = 45;

    /** 扣分类型：MISMATCH 失信声明不符；DAMAGE 设备损坏；LOST 设备丢失 */
    public static final String TYPE_MISMATCH = "MISMATCH";
    public static final String TYPE_DAMAGE = "DAMAGE";
    public static final String TYPE_LOST = "LOST";

    private final BorrowRecordRepository recordRepository;
    private final CreditDeductionRepository deductionRepository;
    private final SystemConfigService configService;

    public CreditService(BorrowRecordRepository recordRepository,
                         CreditDeductionRepository deductionRepository,
                         SystemConfigService configService) {
        this.recordRepository = recordRepository;
        this.deductionRepository = deductionRepository;
        this.configService = configService;
    }

    /** 用户历史逾期次数（实时） */
    public long overdueCount(Long userId) {
        if (userId == null) {
            return 0;
        }
        return recordRepository.countByUserIdAndIsOverdue(userId, 1);
    }

    /** 指定类型扣分的累计值（实时，t_credit_deduction 落库记录） */
    public int typeDeductScore(Long userId, String deductionType) {
        if (userId == null || deductionType == null) {
            return 0;
        }
        return deductionRepository.findByUserIdAndDeductionType(userId, deductionType).stream()
                .mapToInt(CreditDeduction::getDeductionScore).sum();
    }

    /** 指定类型「有效（未恢复）」扣分：仅统计发生时间在恢复窗口内的记录 */
    public int typeActiveDeductScore(Long userId, String deductionType) {
        if (userId == null || deductionType == null) {
            return 0;
        }
        LocalDateTime cutoff = LocalDateTime.now().minusDays(restoreDays());
        return deductionRepository.findByUserIdAndDeductionType(userId, deductionType).stream()
                .filter(d -> !isRestored(d, cutoff))
                .mapToInt(CreditDeduction::getDeductionScore).sum();
    }

    /** 指定类型「已恢复」扣分：发生时间已超过恢复窗口，不再计入当前信用分 */
    public int typeRestoredDeductScore(Long userId, String deductionType) {
        if (userId == null || deductionType == null) {
            return 0;
        }
        LocalDateTime cutoff = LocalDateTime.now().minusDays(restoreDays());
        return deductionRepository.findByUserIdAndDeductionType(userId, deductionType).stream()
                .filter(d -> isRestored(d, cutoff))
                .mapToInt(CreditDeduction::getDeductionScore).sum();
    }

    /** 判断某条扣分记录是否已恢复（发生时间早于恢复窗口下限即恢复；无时间视为未恢复） */
    private boolean isRestored(CreditDeduction d, LocalDateTime cutoff) {
        return d.getCreateTime() != null && d.getCreateTime().isBefore(cutoff);
    }

    /** 失信（归还声明与验核不符）累计扣分（实时） */
    public int mismatchDeductScore(Long userId) {
        return typeDeductScore(userId, TYPE_MISMATCH);
    }

    /** 设备损坏累计扣分（实时） */
    public int damageDeductScore(Long userId) {
        return typeDeductScore(userId, TYPE_DAMAGE);
    }

    /** 设备丢失累计扣分（实时） */
    public int lostDeductScore(Long userId) {
        return typeDeductScore(userId, TYPE_LOST);
    }

    /**
     * 当前信用分（基础分 - 逾期扣分 - 有效失信/损坏/丢失扣分，下限 0）。
     * 违规（失信/损坏/丢失）扣分发生超过恢复窗口（默认 45 天）后自动恢复，不再计入。
     */
    public int getCreditScore(Long userId) {
        int fullScore = fullScore();
        long totalDeduct = overdueCount(userId) * (long) deductPerOverdue()
                + typeActiveDeductScore(userId, TYPE_MISMATCH)
                + typeActiveDeductScore(userId, TYPE_DAMAGE)
                + typeActiveDeductScore(userId, TYPE_LOST);
        return Math.max(0, fullScore - (int) Math.min(fullScore, totalDeduct));
    }

    /**
     * 记录一次「归还声明与验核不符」失信扣分。
     * 同一借用记录同类型只扣一次（幂等）。返回实际扣分数值；未新增（重复或参数缺失）返回 null。
     */
    public Integer recordMismatchDeduction(Long userId, Long borrowRecordId, String reason) {
        return recordDeduction(userId, borrowRecordId, TYPE_MISMATCH, mismatchDeductPerTime(), reason);
    }

    /**
     * 记录一次「设备损坏」责任扣分（无论归还声明是否诚实）。
     * 同一借用记录同类型只扣一次（幂等）。返回实际扣分数值；未新增（重复或参数缺失）返回 null。
     */
    public Integer recordDamageDeduction(Long userId, Long borrowRecordId, String reason) {
        return recordDeduction(userId, borrowRecordId, TYPE_DAMAGE, damageDeductPerTime(), reason);
    }

    /**
     * 记录一次「设备丢失」责任扣分（无论归还声明是否诚实）。
     * 同一借用记录同类型只扣一次（幂等）。返回实际扣分数值；未新增（重复或参数缺失）返回 null。
     */
    public Integer recordLostDeduction(Long userId, Long borrowRecordId, String reason) {
        return recordDeduction(userId, borrowRecordId, TYPE_LOST, lostDeductPerTime(), reason);
    }

    private Integer recordDeduction(Long userId, Long borrowRecordId, String deductionType,
                                    int score, String reason) {
        if (userId == null || borrowRecordId == null || deductionType == null
                || deductionRepository.existsByBorrowRecordIdAndDeductionType(borrowRecordId, deductionType)) {
            return null;
        }
        CreditDeduction deduction = new CreditDeduction();
        deduction.setUserId(userId);
        deduction.setBorrowRecordId(borrowRecordId);
        deduction.setDeductionType(deductionType);
        deduction.setDeductionScore(score);
        deduction.setReason(reason);
        deductionRepository.save(deduction);
        return score;
    }

    /** 信用分构成明细（含已恢复扣分；creditScore 仅扣减有效扣分） */
    public Map<String, Object> getCreditDetail(Long userId) {
        long overdueCount = overdueCount(userId);
        int fullScore = fullScore();
        int deductPerOverdue = deductPerOverdue();
        long overdueDeduct = overdueCount * deductPerOverdue;

        int mismatchCount = deductionRepository.findByUserIdAndDeductionType(userId, TYPE_MISMATCH).size();
        int mismatchDeduct = mismatchDeductScore(userId);
        int mismatchActiveDeduct = typeActiveDeductScore(userId, TYPE_MISMATCH);
        int mismatchRestoredDeduct = typeRestoredDeductScore(userId, TYPE_MISMATCH);

        int damageCount = deductionRepository.findByUserIdAndDeductionType(userId, TYPE_DAMAGE).size();
        int damageDeduct = damageDeductScore(userId);
        int damageActiveDeduct = typeActiveDeductScore(userId, TYPE_DAMAGE);
        int damageRestoredDeduct = typeRestoredDeductScore(userId, TYPE_DAMAGE);

        int lostCount = deductionRepository.findByUserIdAndDeductionType(userId, TYPE_LOST).size();
        int lostDeduct = lostDeductScore(userId);
        int lostActiveDeduct = typeActiveDeductScore(userId, TYPE_LOST);
        int lostRestoredDeduct = typeRestoredDeductScore(userId, TYPE_LOST);

        // 逾期不落库、不参与恢复；有效总扣分 = 逾期 + 各类有效扣分
        long activeRawTotal = overdueDeduct + mismatchActiveDeduct + damageActiveDeduct + lostActiveDeduct;
        int totalDeduct = (int) Math.min(fullScore, activeRawTotal);
        int restoredDeduct = mismatchRestoredDeduct + damageRestoredDeduct + lostRestoredDeduct;
        int current = Math.max(0, fullScore - totalDeduct);

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("fullScore", fullScore);
        detail.put("creditScore", current);
        detail.put("restoreDays", restoreDays());
        detail.put("overdueCount", overdueCount);
        detail.put("deductPerOverdue", deductPerOverdue);
        detail.put("overdueDeduct", (int) Math.min(fullScore, overdueDeduct));
        detail.put("mismatchCount", mismatchCount);
        detail.put("mismatchDeduct", mismatchDeduct);
        detail.put("mismatchActiveDeduct", mismatchActiveDeduct);
        detail.put("mismatchRestoredDeduct", mismatchRestoredDeduct);
        detail.put("damageCount", damageCount);
        detail.put("damageDeduct", damageDeduct);
        detail.put("damageActiveDeduct", damageActiveDeduct);
        detail.put("damageRestoredDeduct", damageRestoredDeduct);
        detail.put("lostCount", lostCount);
        detail.put("lostDeduct", lostDeduct);
        detail.put("lostActiveDeduct", lostActiveDeduct);
        detail.put("lostRestoredDeduct", lostRestoredDeduct);
        detail.put("totalDeduct", totalDeduct);
        detail.put("restoredDeduct", restoredDeduct);
        return detail;
    }

    /** 指定借用记录的扣分流水（用于管理员验核详情展示） */
    public List<Map<String, Object>> listDeductionsByBorrowRecord(Long borrowRecordId) {
        if (borrowRecordId == null) {
            return new ArrayList<>();
        }
        List<Map<String, Object>> list = new ArrayList<>();
        for (CreditDeduction d : deductionRepository.findByBorrowRecordId(borrowRecordId)) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", d.getId());
            item.put("deductionType", d.getDeductionType());
            item.put("deductionScore", d.getDeductionScore());
            item.put("reason", d.getReason());
            item.put("createTime", DateTimeUtil.format(d.getCreateTime()));
            list.add(item);
        }
        return list;
    }

    /** 用户信用分记录（汇总 + 扣分明细），供管理员用户管理点击分数查看记录 */
    public Map<String, Object> getCreditRecords(Long userId) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("detail", getCreditDetail(userId));
        LocalDateTime cutoff = LocalDateTime.now().minusDays(restoreDays());

        List<Map<String, Object>> records = new ArrayList<>();
        // 逾期扣分为累计项（不逐条落库），存在逾期时置顶展示一条汇总记录
        long overdueCount = overdueCount(userId);
        if (overdueCount > 0) {
            Map<String, Object> over = new LinkedHashMap<>();
            over.put("deductionType", "OVERDUE");
            over.put("deductionScore", (int) (overdueCount * deductPerOverdue()));
            over.put("reason", "历史逾期归还累计 " + overdueCount + " 次");
            over.put("createTime", null);
            over.put("restored", false);
            records.add(over);
        }
        // 失信/损坏/丢失扣分流水，按时间倒序；历史记录全部保留，仅标注是否已恢复
        deductionRepository.findByUserId(userId).stream()
                .sorted((a, b) -> b.getCreateTime().compareTo(a.getCreateTime()))
                .forEach(d -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", d.getId());
                    item.put("deductionType", d.getDeductionType());
                    item.put("deductionScore", d.getDeductionScore());
                    item.put("reason", d.getReason());
                    item.put("createTime", DateTimeUtil.format(d.getCreateTime()));
                    item.put("restored", isRestored(d, cutoff));
                    records.add(item);
                });
        data.put("records", records);
        return data;
    }

    private int fullScore() {
        return configService.getInt(ConfigKeys.CREDIT_FULL_SCORE, DEFAULT_FULL_SCORE);
    }

    /** 违规扣分恢复天数（超过该天数且期间无新违规，扣分自动恢复） */
    private int restoreDays() {
        return configService.getInt(ConfigKeys.CREDIT_RESTORE_DAYS, DEFAULT_RESTORE_DAYS);
    }

    private int deductPerOverdue() {
        return configService.getInt(ConfigKeys.CREDIT_DEDUCT_PER_OVERDUE, DEFAULT_DEDUCT_PER_OVERDUE);
    }

    private int mismatchDeductPerTime() {
        return configService.getInt(ConfigKeys.CREDIT_DEDUCT_MISMATCH, DEFAULT_DEDUCT_MISMATCH);
    }

    private int damageDeductPerTime() {
        return configService.getInt(ConfigKeys.CREDIT_DEDUCT_DAMAGE, DEFAULT_DEDUCT_DAMAGE);
    }

    private int lostDeductPerTime() {
        return configService.getInt(ConfigKeys.CREDIT_DEDUCT_LOST, DEFAULT_DEDUCT_LOST);
    }
}