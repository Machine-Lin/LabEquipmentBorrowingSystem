package com.example.labequipmentborrowingsystem.borrow.service;

import com.example.labequipmentborrowingsystem.borrow.constant.RecordStatus;
import com.example.labequipmentborrowingsystem.borrow.entity.BorrowApplication;
import com.example.labequipmentborrowingsystem.borrow.entity.BorrowRecord;
import com.example.labequipmentborrowingsystem.borrow.entity.ReturnRecord;
import com.example.labequipmentborrowingsystem.borrow.repository.BorrowApplicationRepository;
import com.example.labequipmentborrowingsystem.borrow.repository.BorrowRecordRepository;
import com.example.labequipmentborrowingsystem.borrow.repository.ReturnRecordRepository;
import com.example.labequipmentborrowingsystem.common.constant.MessageType;
import com.example.labequipmentborrowingsystem.common.constant.OperationType;
import com.example.labequipmentborrowingsystem.common.exception.BizException;
import com.example.labequipmentborrowingsystem.common.model.PageResult;
import com.example.labequipmentborrowingsystem.common.util.DateTimeUtil;
import com.example.labequipmentborrowingsystem.common.util.IdempotencyGuard;
import com.example.labequipmentborrowingsystem.common.util.ValueUtils;
import com.example.labequipmentborrowingsystem.equipment.constant.EquipmentStatus;
import com.example.labequipmentborrowingsystem.equipment.entity.Equipment;
import com.example.labequipmentborrowingsystem.equipment.entity.RepairRecord;
import com.example.labequipmentborrowingsystem.equipment.repository.EquipmentRepository;
import com.example.labequipmentborrowingsystem.equipment.repository.RepairRecordRepository;
import com.example.labequipmentborrowingsystem.equipment.service.EquipmentStateService;
import com.example.labequipmentborrowingsystem.overdue.entity.OverdueReminder;
import com.example.labequipmentborrowingsystem.overdue.repository.OverdueReminderRepository;
import com.example.labequipmentborrowingsystem.system.service.MessageService;
import com.example.labequipmentborrowingsystem.system.service.OperationLogService;
import com.example.labequipmentborrowingsystem.user.entity.User;
import com.example.labequipmentborrowingsystem.user.repository.UserRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 归还管理服务（M06）。
 * 归还状态机：BORROWING → RETURN_VERIFY_PENDING（归还登记）→ RETURNED（验核通过）或
 * ABNORMAL（损坏/丢失），全部由服务层触发事件流转，并自动联动设备状态与站内通知。
 */
@Service
public class BorrowReturnService {

    private static final int PARAM_ERROR_CODE = 4000;
    private static final int NOT_FOUND_CODE = 4040;
    private static final int ILLEGAL_OP_CODE = 4090;
    private static final int DUPLICATE_SUBMIT = 4093;
    private static final int RETURN_NOT_ALLOWED = 1301;
    private static final int VERIFY_NOT_ALLOWED = 1302;
    private static final int VERIFY_FAILED = 1401;

    private final BorrowRecordRepository recordRepository;
    private final BorrowApplicationRepository applicationRepository;
    private final ReturnRecordRepository returnRecordRepository;
    private final OverdueReminderRepository reminderRepository;
    private final EquipmentRepository equipmentRepository;
    private final RepairRecordRepository repairRecordRepository;
    private final EquipmentStateService stateService;
    private final UserRepository userRepository;
    private final MessageService messageService;
    private final OperationLogService logService;

    public BorrowReturnService(BorrowRecordRepository recordRepository,
                               BorrowApplicationRepository applicationRepository,
                               ReturnRecordRepository returnRecordRepository,
                               OverdueReminderRepository reminderRepository,
                               EquipmentRepository equipmentRepository,
                               RepairRecordRepository repairRecordRepository,
                               EquipmentStateService stateService,
                               UserRepository userRepository,
                               MessageService messageService,
                               OperationLogService logService) {
        this.recordRepository = recordRepository;
        this.applicationRepository = applicationRepository;
        this.returnRecordRepository = returnRecordRepository;
        this.reminderRepository = reminderRepository;
        this.equipmentRepository = equipmentRepository;
        this.repairRecordRepository = repairRecordRepository;
        this.stateService = stateService;
        this.userRepository = userRepository;
        this.messageService = messageService;
        this.logService = logService;
    }

    /** GET /api/portal/records —— 我的借用记录 */
    public PageResult<Map<String, Object>> pageMyRecords(Long userId, Map<String, Object> query) {
        Integer page = ValueUtils.intOf(query, "page", 1);
        Integer size = ValueUtils.intOf(query, "size", 10);
        String status = ValueUtils.str(query, "status");
        Integer isOverdue = ValueUtils.intOf(query, "isOverdue", null);

        Specification<BorrowRecord> spec = (root, criteria, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("userId"), userId));
            if (status != null && !status.isBlank()) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (isOverdue != null) {
                predicates.add(cb.equal(root.get("isOverdue"), isOverdue));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        PageRequest pageable = PageRequest.of(Math.max(0, page - 1), size, Sort.by(Sort.Direction.DESC, "createTime"));
        Page<BorrowRecord> result = recordRepository.findAll(spec, pageable);
        List<Map<String, Object>> list = result.getContent().stream().map(this::toListMap).toList();
        return PageResult.of(list, result.getTotalElements(), page, size);
    }

    /** GET /api/portal/records/{id} —— 借用记录详情 */
    public Map<String, Object> recordDetail(Long userId, Long id) {
        BorrowRecord record = findOwnedOrThrow(userId, id);
        Map<String, Object> map = toDetailMap(record);

        // 归还登记与验核信息
        returnRecordRepository.findByBorrowRecordId(id).ifPresent(rr -> {
            Map<String, Object> returned = new LinkedHashMap<>();
            returned.put("id", rr.getId());
            returned.put("returnTime", DateTimeUtil.format(rr.getReturnTime()));
            returned.put("returnUserId", rr.getReturnUserId());
            returned.put("verifyUserId", rr.getVerifyUserId());
            returned.put("verifyResult", rr.getVerifyResult());
            returned.put("verifyTime", DateTimeUtil.format(rr.getVerifyTime()));
            returned.put("exceptionDesc", rr.getExceptionDesc());
            map.put("returnRecord", returned);
            map.put("verifyResult", rr.getVerifyResult());
            map.put("exceptionDesc", rr.getExceptionDesc());
        });

        // 逾期与提醒信息
        List<Map<String, Object>> reminders = reminderRepository.findByBorrowRecordId(id).stream()
                .map(this::toReminderMap)
                .toList();
        map.put("reminders", reminders);
        return map;
    }

    /** POST /api/portal/records/{id}/return —— 归还登记（BORROWING → RETURN_VERIFY_PENDING） */
    @Transactional
    public Map<String, Object> registerReturn(Long userId, Long id, Map<String, Object> body, String idempotencyKey) {
        BorrowRecord record = recordRepository.findById(id)
                .orElseThrow(() -> new BizException(NOT_FOUND_CODE, "借用记录不存在"));
        if (!record.getUserId().equals(userId)) {
            throw new BizException(NOT_FOUND_CODE, "借用记录不存在");
        }
        if (!RecordStatus.BORROWING.equals(record.getStatus())) {
            throw new BizException(RETURN_NOT_ALLOWED, "该借用记录不能发起归还");
        }

        String guardKey = "return:" + idempotencyKey + ":" + userId + ":" + id;
        if (!IdempotencyGuard.tryAcquire(guardKey)) {
            throw new BizException(DUPLICATE_SUBMIT, "重复提交，请勿重复操作");
        }
        try {
            LocalDateTime returnTime = DateTimeUtil.parseDateTime(ValueUtils.str(body, "returnTime"));
            if (returnTime == null) {
                returnTime = LocalDateTime.now();
            }

            ReturnRecord returnRecord = new ReturnRecord();
            returnRecord.setBorrowRecordId(id);
            returnRecord.setReturnUserId(userId);
            returnRecord.setReturnTime(returnTime);
            returnRecord = returnRecordRepository.save(returnRecord);

            record.setStatus(RecordStatus.RETURN_VERIFY_PENDING);
            recordRepository.save(record);

            // 设备状态自动流转：借出 → 归还待验核（存在多条借用时按聚合规则判定）
            Equipment equipment = equipmentRepository.findById(record.getEquipmentId()).orElse(null);
            if (equipment != null) {
                stateService.refreshStatus(equipment);
            }

            notifyAdmins("归还待验核", "设备「" + equipmentName(record.getEquipmentId())
                    + "」已发起归还，请及时验核。", MessageType.RETURN_NOTICE);
            logService.record(userId, OperationType.RETURN, "BORROW_RECORD", id, "归还登记");

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("returnRecordId", returnRecord.getId());
            data.put("borrowRecordStatus", record.getStatus());
            return data;
        } finally {
            IdempotencyGuard.release(guardKey);
        }
    }

    /** GET /api/admin/records —— 借用记录列表（验核工作台） */
    public PageResult<Map<String, Object>> pageRecords(Map<String, Object> query) {
        Integer page = ValueUtils.intOf(query, "page", 1);
        Integer size = ValueUtils.intOf(query, "size", 10);
        String status = ValueUtils.str(query, "status");
        Long userId = ValueUtils.longOf(query, "userId");
        Long equipmentId = ValueUtils.longOf(query, "equipmentId");
        Integer isOverdue = ValueUtils.intOf(query, "isOverdue", null);
        String keyword = ValueUtils.str(query, "keyword");

        Specification<BorrowRecord> spec = (root, criteria, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null && !status.isBlank()) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (userId != null) {
                predicates.add(cb.equal(root.get("userId"), userId));
            }
            if (equipmentId != null) {
                predicates.add(cb.equal(root.get("equipmentId"), equipmentId));
            }
            if (isOverdue != null) {
                predicates.add(cb.equal(root.get("isOverdue"), isOverdue));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        // keyword（借用人姓名/设备名称）在内存过滤后分页，与设备状态过滤口径一致
        Page<BorrowRecord> result = recordRepository.findAll(spec, PageRequest.of(0, Integer.MAX_VALUE,
                Sort.by(Sort.Direction.DESC, "createTime")));
        List<Map<String, Object>> all = result.getContent().stream().map(this::toAdminMap).toList();
        if (keyword != null && !keyword.isBlank()) {
            String like = keyword.toLowerCase();
            all = all.stream().filter(item -> {
                String realName = String.valueOf(item.get("realName"));
                String equipmentName = String.valueOf(item.get("equipmentName"));
                return realName != null && realName.toLowerCase().contains(like)
                        || equipmentName != null && equipmentName.toLowerCase().contains(like);
            }).toList();
        }
        int total = all.size();
        int from = Math.min(Math.max(0, page - 1) * size, total);
        int to = Math.min(from + size, total);
        return PageResult.of(all.subList(from, to), total, page, size);
    }

    /** POST /api/admin/records/{id}/verify —— 归还验核通过（RETURN_VERIFY_PENDING → RETURNED） */
    @Transactional
    public Map<String, Object> verifyRecord(Long operatorId, Long id, Map<String, Object> body) {
        BorrowRecord record = findVerifyPendingOrThrow(id);
        String verifyResult = ValueUtils.str(body, "verifyResult");
        if (verifyResult == null || verifyResult.isBlank()) {
            throw new BizException(PARAM_ERROR_CODE, "缺少验核结果");
        }
        // 验核通过接口仅接受 OK；损坏/丢失走验核异常接口（1401 校验失败）
        if (!RecordStatus.VERIFY_OK.equals(verifyResult)) {
            throw new BizException(VERIFY_FAILED, "校验失败：设备丢失/损坏");
        }
        ReturnRecord returnRecord = returnRecordRepository.findByBorrowRecordId(id)
                .orElseThrow(() -> new BizException(NOT_FOUND_CODE, "归还登记记录不存在"));

        LocalDateTime now = LocalDateTime.now();
        record.setStatus(RecordStatus.RETURNED);
        record.setActualReturnTime(returnRecord.getReturnTime());
        record.setVerifyResult(RecordStatus.VERIFY_OK);
        record.setVerifyUserId(operatorId);
        record.setVerifyTime(now);
        record.setVerifyRemark(ValueUtils.str(body, "verifyRemark"));
        recordRepository.save(record);

        // 回填归还记录验核结果（t_return_record 无 verify_remark 列，备注落在借用记录验核备注上）
        returnRecord.setVerifyUserId(operatorId);
        returnRecord.setVerifyResult(RecordStatus.VERIFY_OK);
        returnRecord.setVerifyTime(now);
        returnRecordRepository.save(returnRecord);

        // 设备状态自动流转：归还待验核 → 在库（存在其他未归还借用时按聚合规则判定）
        Equipment equipment = equipmentRepository.findById(record.getEquipmentId()).orElse(null);
        String equipmentStatus = null;
        if (equipment != null) {
            equipment = stateService.refreshStatus(equipment);
            equipmentStatus = equipment.getStatus();
        }

        messageService.send(record.getUserId(), "归还完成通知",
                "设备「" + equipmentName(record.getEquipmentId()) + "」已验核通过并完成归还。",
                MessageType.RETURN_NOTICE);
        logService.record(operatorId, OperationType.VERIFY, "BORROW_RECORD", id, "归还验核通过");

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("borrowRecordStatus", record.getStatus());
        data.put("equipmentStatus", equipmentStatus);
        return data;
    }

    /** POST /api/admin/records/{id}/abnormal —— 验核异常（RETURN_VERIFY_PENDING → ABNORMAL） */
    @Transactional
    public Map<String, Object> abnormalRecord(Long operatorId, Long id, Map<String, Object> body) {
        BorrowRecord record = findVerifyPendingOrThrow(id);
        String verifyResult = ValueUtils.str(body, "verifyResult");
        String exceptionDesc = ValueUtils.str(body, "exceptionDesc");
        boolean repairFlag = ValueUtils.boolOf(body, "repairFlag", true);
        if (!RecordStatus.VERIFY_DAMAGE.equals(verifyResult)
                && !RecordStatus.VERIFY_LOST.equals(verifyResult)) {
            throw new BizException(PARAM_ERROR_CODE, "验核结果仅支持 DAMAGE/LOST");
        }

        ReturnRecord returnRecord = returnRecordRepository.findByBorrowRecordId(id)
                .orElseThrow(() -> new BizException(NOT_FOUND_CODE, "归还登记记录不存在"));

        LocalDateTime now = LocalDateTime.now();
        record.setStatus(RecordStatus.ABNORMAL);
        record.setVerifyResult(verifyResult);
        record.setVerifyUserId(operatorId);
        record.setVerifyTime(now);
        record.setVerifyRemark(exceptionDesc);
        recordRepository.save(record);

        returnRecord.setVerifyUserId(operatorId);
        returnRecord.setVerifyResult(verifyResult);
        returnRecord.setVerifyTime(now);
        returnRecord.setExceptionDesc(exceptionDesc);
        returnRecordRepository.save(returnRecord);

        // 设备状态：损坏 → 维修中（repairFlag=false 需报废）；丢失 → 报废；同步生成维修/报废单据
        Equipment equipment = equipmentRepository.findById(record.getEquipmentId()).orElse(null);
        String equipmentStatus = null;
        Long repairId = null;
        if (equipment != null) {
            if (RecordStatus.VERIFY_LOST.equals(verifyResult)) {
                equipment.setStatus(EquipmentStatus.SCRAPPED);
                repairId = createRepairRecord(operatorId, equipment, record.getId(),
                        "归还验核丢失：" + (exceptionDesc == null ? "" : exceptionDesc), "SCRAPPED");
            } else if (repairFlag) {
                equipment.setStatus(EquipmentStatus.REPAIRING);
                repairId = createRepairRecord(operatorId, equipment, record.getId(),
                        "归还验核损坏：" + (exceptionDesc == null ? "" : exceptionDesc), "REPAIRING");
            } else {
                equipment.setStatus(EquipmentStatus.SCRAPPED);
                repairId = createRepairRecord(operatorId, equipment, record.getId(),
                        "归还验核损坏（报废）：" + (exceptionDesc == null ? "" : exceptionDesc), "SCRAPPED");
            }
            equipmentRepository.save(equipment);
            equipmentStatus = equipment.getStatus();
        }

        messageService.send(record.getUserId(), "归还异常通知",
                "设备「" + equipmentName(record.getEquipmentId()) + "」归还验核异常（"
                        + (RecordStatus.VERIFY_LOST.equals(verifyResult) ? "丢失" : "损坏") + "）。",
                MessageType.RETURN_NOTICE);
        logService.record(operatorId, OperationType.VERIFY, "BORROW_RECORD", id, "归还验核异常：" + verifyResult);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("borrowRecordStatus", record.getStatus());
        data.put("equipmentStatus", equipmentStatus);
        data.put("repairId", repairId);
        return data;
    }

    // ==================== 内部方法 ====================

    private Long createRepairRecord(Long operatorId, Equipment equipment, Long borrowRecordId,
                                    String reason, String status) {
        RepairRecord repair = new RepairRecord();
        repair.setEquipmentId(equipment.getId());
        repair.setBorrowRecordId(borrowRecordId);
        repair.setReportUserId(operatorId);
        repair.setReason(reason);
        repair.setStatus(status);
        return repairRecordRepository.save(repair).getId();
    }

    private BorrowRecord findVerifyPendingOrThrow(Long id) {
        BorrowRecord record = recordRepository.findById(id)
                .orElseThrow(() -> new BizException(NOT_FOUND_CODE, "借用记录不存在"));
        if (!RecordStatus.RETURN_VERIFY_PENDING.equals(record.getStatus())) {
            throw new BizException(VERIFY_NOT_ALLOWED, "该借用记录不能验核");
        }
        return record;
    }

    private BorrowRecord findOwnedOrThrow(Long userId, Long id) {
        BorrowRecord record = recordRepository.findById(id)
                .orElseThrow(() -> new BizException(NOT_FOUND_CODE, "借用记录不存在"));
        if (!record.getUserId().equals(userId)) {
            throw new BizException(NOT_FOUND_CODE, "借用记录不存在");
        }
        return record;
    }

    private void notifyAdmins(String title, String content, String msgType) {
        userRepository.findByDeletedAndRoles_RoleCode(0, "ADMIN")
                .forEach(admin -> messageService.send(admin.getId(), title, content, msgType));
    }

    private String equipmentName(Long equipmentId) {
        return equipmentRepository.findById(equipmentId).map(Equipment::getName).orElse(null);
    }

    private Map<String, Object> toListMap(BorrowRecord record) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", record.getId());
        map.put("equipmentName", equipmentName(record.getEquipmentId()));
        map.put("borrowQuantity", record.getBorrowQuantity());
        map.put("borrowedTime", DateTimeUtil.format(record.getBorrowedTime()));
        map.put("expectReturnTime", DateTimeUtil.format(record.getExpectReturnTime()));
        map.put("actualReturnTime", DateTimeUtil.format(record.getActualReturnTime()));
        map.put("status", record.getStatus());
        map.put("isOverdue", record.getIsOverdue());
        return map;
    }

    private Map<String, Object> toAdminMap(BorrowRecord record) {
        Map<String, Object> map = toListMap(record);
        map.put("userId", record.getUserId());
        map.put("realName", userRepository.findById(record.getUserId())
                .map(User::getRealName).orElse(null));
        map.put("verifyResult", record.getVerifyResult());

        // 关联申请单信息：审批通过时间、审批来源（AI/人工），供验核详情展示 AI 审批标记与日志
        map.put("applicationId", record.getApplicationId());
        BorrowApplication application = record.getApplicationId() != null
                ? applicationRepository.findById(record.getApplicationId()).orElse(null) : null;
        map.put("applicationNo", application != null ? application.getApplicationNo() : null);
        map.put("approveTime", DateTimeUtil.format(application != null ? application.getApproveTime() : null));
        map.put("approveSource", application != null ? application.getApproveSource() : null);
        return map;
    }

    private Map<String, Object> toDetailMap(BorrowRecord record) {
        Map<String, Object> map = toAdminMap(record);
        map.put("equipmentId", record.getEquipmentId());
        map.put("verifyUserId", record.getVerifyUserId());
        map.put("verifyTime", DateTimeUtil.format(record.getVerifyTime()));
        map.put("verifyRemark", record.getVerifyRemark());
        return map;
    }

    private Map<String, Object> toReminderMap(OverdueReminder reminder) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", reminder.getId());
        map.put("remindType", reminder.getRemindType());
        map.put("remindTime", DateTimeUtil.format(reminder.getRemindTime()));
        map.put("result", reminder.getResult());
        return map;
    }
}