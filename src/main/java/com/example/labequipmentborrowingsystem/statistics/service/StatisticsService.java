package com.example.labequipmentborrowingsystem.statistics.service;

import com.example.labequipmentborrowingsystem.borrow.constant.ApplicationStatus;
import com.example.labequipmentborrowingsystem.borrow.constant.RecordStatus;
import com.example.labequipmentborrowingsystem.borrow.entity.BorrowRecord;
import com.example.labequipmentborrowingsystem.borrow.repository.BorrowApplicationRepository;
import com.example.labequipmentborrowingsystem.borrow.repository.BorrowRecordRepository;
import com.example.labequipmentborrowingsystem.borrow.repository.ReturnRecordRepository;
import com.example.labequipmentborrowingsystem.equipment.constant.EquipmentStatus;
import com.example.labequipmentborrowingsystem.equipment.entity.Equipment;
import com.example.labequipmentborrowingsystem.equipment.repository.EquipmentRepository;
import com.example.labequipmentborrowingsystem.equipment.service.EquipmentService;
import com.example.labequipmentborrowingsystem.system.repository.OperationLogRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * 统计报表服务（M08）。
 * 提供统计概览、设备使用率、借用频次、逾期统计、设备状态分布与报表导出，
 * 严格遵循接口设计文档 #52-#57 的数据结构约定。
 */
@Service
public class StatisticsService {

    private static final DateTimeFormatter MONTH_FMT = DateTimeFormatter.ofPattern("yyyy-MM");

    private final EquipmentRepository equipmentRepository;
    private final BorrowRecordRepository borrowRecordRepository;
    private final BorrowApplicationRepository borrowApplicationRepository;
    private final ReturnRecordRepository returnRecordRepository;
    private final OperationLogRepository operationLogRepository;
    private final EquipmentService equipmentService;
    private final PortalDashboardService portalDashboardService;

    public StatisticsService(EquipmentRepository equipmentRepository,
                             BorrowRecordRepository borrowRecordRepository,
                             BorrowApplicationRepository borrowApplicationRepository,
                             ReturnRecordRepository returnRecordRepository,
                             OperationLogRepository operationLogRepository,
                             EquipmentService equipmentService,
                             PortalDashboardService portalDashboardService) {
        this.equipmentRepository = equipmentRepository;
        this.borrowRecordRepository = borrowRecordRepository;
        this.borrowApplicationRepository = borrowApplicationRepository;
        this.returnRecordRepository = returnRecordRepository;
        this.operationLogRepository = operationLogRepository;
        this.equipmentService = equipmentService;
        this.portalDashboardService = portalDashboardService;
    }

    /** 统计概览（#52） */
    public Map<String, Object> summary() {
        long equipmentTotal = equipmentRepository.countByDeleted(0);
        Map<String, Long> board = equipmentStatusSummary();
        LocalDateTime todayStart = LocalDate.now().atStartOfDay();
        long activeOverdue = countActiveOverdue();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("equipmentTotal", equipmentTotal);
        result.put("inStock", board.getOrDefault(EquipmentStatus.IN_STOCK, 0L));
        result.put("borrowed", board.getOrDefault(EquipmentStatus.BORROWED, 0L));
        result.put("pendingVerify", borrowRecordRepository.countByStatus(RecordStatus.RETURN_VERIFY_PENDING));
        result.put("overdueCount", activeOverdue);
        result.put("pendingApproval", borrowApplicationRepository.countByStatus(ApplicationStatus.PENDING));
        result.put("todayReturns", returnRecordRepository.countByReturnTimeBetween(todayStart, LocalDateTime.now()));
        return result;
    }

    /** 设备状态分布（#30 复用 / #56） */
    public Map<String, Object> equipmentStatus() {
        return equipmentService.equipmentStatusBoard();
    }

    /** 设备使用率（#53）：区间内设备被占用的天数占比 */
    public List<Map<String, Object>> usage(Long categoryId, Long equipmentId, LocalDate startDate, LocalDate endDate) {
        LocalDate[] range = normalizeRange(startDate, endDate, 30);
        LocalDate start = range[0];
        LocalDate end = range[1];
        long totalDays = ChronoUnit.DAYS.between(start, end) + 1;
        List<Equipment> equipments = equipmentRepository.findByDeleted(0);
        if (categoryId != null) {
            equipments = equipments.stream().filter(e -> categoryId.equals(e.getCategoryId())).collect(Collectors.toList());
        }
        if (equipmentId != null) {
            equipments = equipments.stream().filter(e -> equipmentId.equals(e.getId())).collect(Collectors.toList());
        }
        List<BorrowRecord> records = borrowRecordRepository.findOverlappingRange(start.atStartOfDay(), end.atTime(LocalTime.MAX));
        Map<Long, Set<LocalDate>> occupiedDays = new LinkedHashMap<>();
        for (Equipment e : equipments) {
            occupiedDays.put(e.getId(), new TreeSet<>());
        }
        for (BorrowRecord r : records) {
            Set<LocalDate> days = occupiedDays.get(r.getEquipmentId());
            if (days == null) {
                continue;
            }
            LocalDate from = r.getBorrowedTime().toLocalDate().isAfter(start) ? r.getBorrowedTime().toLocalDate() : start;
            LocalDate to = r.getActualReturnTime() != null ? r.getActualReturnTime().toLocalDate() : end;
            if (to.isAfter(end)) {
                to = end;
            }
            for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
                days.add(d);
            }
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Equipment e : equipments) {
            int covered = occupiedDays.get(e.getId()).size();
            // 使用率 = 被占用天数 / 区间总天数，返回 0~1 小数比率（接口 #53 约定 0.32）
            BigDecimal rate = BigDecimal.valueOf(covered)
                    .divide(BigDecimal.valueOf(totalDays), 4, RoundingMode.HALF_UP)
                    .setScale(2, RoundingMode.HALF_UP);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("equipmentId", e.getId());
            item.put("equipmentName", e.getName());
            item.put("usageRate", rate);
            result.add(item);
        }
        result.sort((a, b) -> ((BigDecimal) b.get("usageRate")).compareTo((BigDecimal) a.get("usageRate")));
        return result;
    }

    /** 借用频次（#54）：区间内每台设备的借用次数 */
    public List<Map<String, Object>> borrowFrequency(Long categoryId, Long equipmentId, LocalDate startDate, LocalDate endDate) {
        LocalDate[] range = normalizeRange(startDate, endDate, null);
        LocalDate start = range[0];
        LocalDate end = range[1];
        List<Equipment> equipments = equipmentRepository.findByDeleted(0);
        if (categoryId != null) {
            equipments = equipments.stream().filter(e -> categoryId.equals(e.getCategoryId())).collect(Collectors.toList());
        }
        if (equipmentId != null) {
            equipments = equipments.stream().filter(e -> equipmentId.equals(e.getId())).collect(Collectors.toList());
        }
        List<BorrowRecord> records = borrowRecordRepository.findByBorrowedTimeBetween(start.atStartOfDay(), end.atTime(LocalTime.MAX));
        Set<Long> equipmentIds = equipments.stream().map(Equipment::getId).collect(Collectors.toSet());
        Map<Long, Long> countMap = records.stream()
                .filter(r -> equipmentIds.contains(r.getEquipmentId()))
                .collect(Collectors.groupingBy(BorrowRecord::getEquipmentId, Collectors.counting()));
        List<Map<String, Object>> result = new ArrayList<>();
        for (Equipment e : equipments) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("equipmentId", e.getId());
            item.put("equipmentName", e.getName());
            item.put("borrowCount", countMap.getOrDefault(e.getId(), 0L));
            result.add(item);
        }
        result.sort((a, b) -> Long.compare((Long) b.get("borrowCount"), (Long) a.get("borrowCount")));
        return result;
    }

    /** 逾期统计（#55） */
    public Map<String, Object> overdue(LocalDate startDate, LocalDate endDate) {
        LocalDate[] range = normalizeRange(startDate, endDate, 30);
        LocalDate start = range[0];
        LocalDate end = range[1];
        List<BorrowRecord> active = overdueRecords(start.atStartOfDay(), end.atTime(LocalTime.MAX));
        long aggregate = active.size();
        long totalDelay = 0;
        Map<String, Long> trend = new LinkedHashMap<>();
        for (BorrowRecord r : active) {
            LocalDate overEnd = r.getActualReturnTime() != null ? r.getActualReturnTime().toLocalDate() : LocalDate.now();
            totalDelay += Math.max(0, ChronoUnit.DAYS.between(r.getExpectReturnTime().toLocalDate(), overEnd));
            String month = r.getExpectReturnTime().format(MONTH_FMT);
            trend.merge(month, 1L, Long::sum);
        }
        BigDecimal avgDays = aggregate == 0
                ? BigDecimal.ZERO
                : BigDecimal.valueOf(totalDelay).divide(BigDecimal.valueOf(aggregate), 1, RoundingMode.HALF_UP);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalOverdueCount", aggregate);
        result.put("avgOverdueDays", avgDays);
        List<Map<String, Object>> trendList = new ArrayList<>();
        trend.forEach((month, count) -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("month", month);
            item.put("count", count);
            trendList.add(item);
        });
        result.put("trend", trendList);
        return result;
    }

    /** 一键导出（#57）：按类型输出 CSV 文本 */
    public String export(String type, Long categoryId, Long equipmentId, LocalDate startDate, LocalDate endDate) {
        StringBuilder sb = new StringBuilder();
        if ("usage".equalsIgnoreCase(type)) {
            sb.append("设备编号,设备名称,使用率\n");
            for (Map<String, Object> item : usage(categoryId, equipmentId, startDate, endDate)) {
                sb.append(item.get("equipmentId")).append(',')
                        .append(item.get("equipmentName")).append(',')
                        .append(item.get("usageRate")).append("\n");
            }
        } else if ("borrow-frequency".equalsIgnoreCase(type)) {
            sb.append("设备编号,设备名称,借用次数\n");
            for (Map<String, Object> item : borrowFrequency(categoryId, equipmentId, startDate, endDate)) {
                sb.append(item.get("equipmentId")).append(',')
                        .append(item.get("equipmentName")).append(',')
                        .append(item.get("borrowCount")).append("\n");
            }
        } else if ("overdue".equalsIgnoreCase(type)) {
            sb.append("月份,逾期单数\n");
            Map<String, Object> data = overdue(startDate, endDate);
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> trend = (List<Map<String, Object>>) data.get("trend");
            for (Map<String, Object> item : trend) {
                sb.append(item.get("month")).append(',').append(item.get("count")).append("\n");
            }
        } else if ("status".equalsIgnoreCase(type) || "equipment-status".equalsIgnoreCase(type)) {
            sb.append("状态,数量\n");
            for (Map.Entry<String, Object> entry : equipmentStatus().entrySet()) {
                sb.append(entry.getKey()).append(',').append(entry.getValue()).append("\n");
            }
        } else {
            throw new IllegalArgumentException("不支持的导出类型: " + type);
        }
        return sb.toString();
    }

    /** 后台工作台看板（#65） */
    public Map<String, Object> dashboard() {
        Map<String, Object> todo = new LinkedHashMap<>();
        todo.put("pendingApproval", borrowApplicationRepository.countByStatus(ApplicationStatus.PENDING));
        todo.put("pendingVerify", borrowRecordRepository.countByStatus(RecordStatus.RETURN_VERIFY_PENDING));
        todo.put("overdueCount", countActiveOverdue());

        Map<String, Long> board = equipmentStatusSummary();
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("equipmentTotal", equipmentRepository.countByDeleted(0));
        summary.put("inStock", board.getOrDefault(EquipmentStatus.IN_STOCK, 0L));
        summary.put("borrowed", board.getOrDefault(EquipmentStatus.BORROWED, 0L));

        List<Map<String, Object>> recentLogs = operationLogRepository.findTop5ByOrderByCreateTimeDesc().stream()
                .map(log -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", log.getId());
                    item.put("operatorName", log.getOperatorName());
                    item.put("operationType", log.getOperationType());
                    item.put("targetType", log.getTargetType());
                    item.put("targetId", log.getTargetId());
                    item.put("detail", log.getDetail());
                    item.put("createTime", log.getCreateTime() == null ? null : log.getCreateTime().toString());
                    return item;
                })
                .collect(Collectors.toList());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("todo", todo);
        result.put("summary", summary);
        result.put("recentLogs", recentLogs);
        // 与用户端首页一致的数据看板：近期借用人数曲线 + 热门设备榜（全局统计）
        result.put("borrowTrend", portalDashboardService.borrowTrend());
        result.put("hotEquipment", portalDashboardService.hotEquipment());
        return result;
    }

    /** 当前存在逾期行为的活跃记录数 */
    private long countActiveOverdue() {
        // MySQL DATETIME 最小合法值（1000-01-01），LocalDateTime.MIN 超范围会抛 SQLException
        LocalDateTime minSupported = LocalDateTime.of(1000, 1, 1, 0, 0, 0);
        return overdueRecords(minSupported, LocalDateTime.now()).size();
    }

    private List<BorrowRecord> overdueRecords(LocalDateTime start, LocalDateTime end) {
        List<BorrowRecord> records = borrowRecordRepository.findOverlappingRange(start, end);
        LocalDateTime now = LocalDateTime.now();
        return records.stream()
                .filter(r -> r.getStatus().equals(RecordStatus.BORROWING) || r.getStatus().equals(RecordStatus.RETURN_VERIFY_PENDING))
                .filter(r -> r.getIsOverdue() != null && r.getIsOverdue() == 1
                        || r.getExpectReturnTime() != null && r.getExpectReturnTime().isBefore(now)
                        && (r.getActualReturnTime() == null || r.getActualReturnTime().isAfter(r.getExpectReturnTime())))
                .collect(Collectors.toList());
    }

    private Map<String, Long> equipmentStatusSummary() {
        Map<String, Object> board = equipmentService.equipmentStatusBoard();
        Map<String, Long> result = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : board.entrySet()) {
            result.put(entry.getKey(), ((Number) entry.getValue()).longValue());
        }
        return result;
    }

    private LocalDate[] normalizeRange(LocalDate startDate, LocalDate endDate, Integer defaultDays) {
        LocalDate end = endDate != null ? endDate : LocalDate.now();
        LocalDate start = startDate != null
                ? startDate
                : (defaultDays != null ? end.minusDays(defaultDays - 1) : LocalDate.now().minusYears(1));
        if (start.isAfter(end)) {
            LocalDate tmp = start;
            start = end;
            end = tmp;
        }
        return new LocalDate[]{start, end};
    }
}