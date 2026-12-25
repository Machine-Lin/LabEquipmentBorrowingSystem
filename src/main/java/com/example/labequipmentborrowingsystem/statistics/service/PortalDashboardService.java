package com.example.labequipmentborrowingsystem.statistics.service;

import com.example.labequipmentborrowingsystem.borrow.constant.RecordStatus;
import com.example.labequipmentborrowingsystem.borrow.entity.BorrowRecord;
import com.example.labequipmentborrowingsystem.borrow.repository.BorrowRecordRepository;
import com.example.labequipmentborrowingsystem.common.util.DateTimeUtil;
import com.example.labequipmentborrowingsystem.equipment.entity.Equipment;
import com.example.labequipmentborrowingsystem.equipment.repository.EquipmentRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * 用户端首页数据看板服务。
 * 提供近期借用人数曲线、热门设备榜与个人借阅日历数据，
 * 供 GET /api/portal/dashboard 聚合返回。
 */
@Service
public class PortalDashboardService {

    private static final int TREND_DAYS = 14;
    private static final int HOT_DAYS = 30;
    private static final int HOT_LIMIT = 5;

    private final BorrowRecordRepository borrowRecordRepository;
    private final EquipmentRepository equipmentRepository;

    public PortalDashboardService(BorrowRecordRepository borrowRecordRepository,
                                  EquipmentRepository equipmentRepository) {
        this.borrowRecordRepository = borrowRecordRepository;
        this.equipmentRepository = equipmentRepository;
    }

    public Map<String, Object> dashboard(Long userId) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("borrowTrend", borrowTrend());
        result.put("hotEquipment", hotEquipment());
        result.put("myBorrowDates", myBorrowDates(userId));
        result.put("myReturnDates", myReturnDates(userId));
        return result;
    }

    /** 近期借用人数曲线：最近 N 天每日新增借用单数与新增借用人数 */
    private List<Map<String, Object>> borrowTrend() {
        LocalDate end = LocalDate.now();
        LocalDate start = end.minusDays(TREND_DAYS - 1L);
        List<BorrowRecord> records = borrowRecordRepository.findByBorrowedTimeBetween(
                start.atStartOfDay(), end.atTime(LocalTime.MAX));
        Map<LocalDate, Long> counts = new LinkedHashMap<>();
        Map<LocalDate, Set<Long>> borrowers = new LinkedHashMap<>();
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            counts.put(d, 0L);
            borrowers.put(d, new TreeSet<>());
        }
        for (BorrowRecord r : records) {
            LocalDate d = r.getBorrowedTime().toLocalDate();
            if (counts.containsKey(d)) {
                counts.merge(d, 1L, Long::sum);
                borrowers.get(d).add(r.getUserId());
            }
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", d.toString());
            item.put("borrowCount", counts.get(d));
            item.put("borrowerCount", (long) borrowers.get(d).size());
            result.add(item);
        }
        return result;
    }

    /** 热门设备榜：最近 N 天借用次数最多的前若干台设备 */
    private List<Map<String, Object>> hotEquipment() {
        LocalDate end = LocalDate.now();
        LocalDate start = end.minusDays(HOT_DAYS - 1L);
        List<BorrowRecord> records = borrowRecordRepository.findByBorrowedTimeBetween(
                start.atStartOfDay(), end.atTime(LocalTime.MAX));
        Map<Long, Long> counts = records.stream()
                .collect(Collectors.groupingBy(BorrowRecord::getEquipmentId, Collectors.counting()));
        List<Map<String, Object>> result = new ArrayList<>();
        counts.entrySet().stream()
                .sorted(Map.Entry.<Long, Long>comparingByValue().reversed())
                .limit(HOT_LIMIT)
                .forEach(e -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("equipmentId", e.getKey());
                    item.put("equipmentName", equipmentName(e.getKey()));
                    item.put("borrowCount", e.getValue());
                    result.add(item);
                });
        return result;
    }

    /** 个人借阅日历：当前用户全部借用记录按借用日期聚合详情 */
    private List<Map<String, Object>> myBorrowDates(Long userId) {
        List<BorrowRecord> records = borrowRecordRepository.findByUserIdOrderByBorrowedTimeAsc(userId);
        Map<LocalDate, List<Map<String, Object>>> dateItems = new LinkedHashMap<>();
        for (BorrowRecord r : records) {
            LocalDate d = r.getBorrowedTime().toLocalDate();
            Map<String, Object> detail = recordDetail(r);
            if (detail == null) {
                continue;
            }
            dateItems.computeIfAbsent(d, k -> new ArrayList<>()).add(detail);
        }
        return toDateList(dateItems);
    }

    /** 个人借阅日历：当前用户尚未归还的借用记录按应还日期聚合详情 */
    private List<Map<String, Object>> myReturnDates(Long userId) {
        List<BorrowRecord> records = borrowRecordRepository.findByUserIdAndStatusIn(
                userId, List.of(RecordStatus.BORROWING, RecordStatus.RETURN_VERIFY_PENDING));
        Map<LocalDate, List<Map<String, Object>>> dateItems = new LinkedHashMap<>();
        for (BorrowRecord r : records) {
            if (r.getExpectReturnTime() == null) {
                continue;
            }
            LocalDate d = r.getExpectReturnTime().toLocalDate();
            Map<String, Object> detail = recordDetail(r);
            if (detail == null) {
                continue;
            }
            dateItems.computeIfAbsent(d, k -> new ArrayList<>()).add(detail);
        }
        return toDateList(dateItems);
    }

    /** 单条借用记录的日历详情，用于悬停展示 */
    private Map<String, Object> recordDetail(BorrowRecord r) {
        String name = equipmentName(r.getEquipmentId());
        if (name == null) {
            return null;
        }
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("equipmentName", name);
        detail.put("borrowQuantity", r.getBorrowQuantity());
        detail.put("borrowedTime", DateTimeUtil.format(r.getBorrowedTime()));
        detail.put("expectReturnTime", DateTimeUtil.format(r.getExpectReturnTime()));
        detail.put("actualReturnTime", DateTimeUtil.format(r.getActualReturnTime()));
        detail.put("status", r.getStatus());
        return detail;
    }

    /** 将日期 → 详情列表 转为按日期升序的列表 */
    private List<Map<String, Object>> toDateList(Map<LocalDate, List<Map<String, Object>>> dateItems) {
        List<Map<String, Object>> result = new ArrayList<>();
        dateItems.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(e -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("date", e.getKey().toString());
                    item.put("items", e.getValue());
                    result.add(item);
                });
        return result;
    }

    private String equipmentName(Long equipmentId) {
        return equipmentRepository.findById(equipmentId).map(Equipment::getName).orElse(null);
    }
}