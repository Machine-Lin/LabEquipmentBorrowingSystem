package com.example.labequipmentborrowingsystem.equipment.service;

import com.example.labequipmentborrowingsystem.borrow.constant.RecordStatus;
import com.example.labequipmentborrowingsystem.borrow.entity.BorrowRecord;
import com.example.labequipmentborrowingsystem.borrow.repository.BorrowRecordRepository;
import com.example.labequipmentborrowingsystem.equipment.constant.EquipmentStatus;
import com.example.labequipmentborrowingsystem.equipment.entity.Equipment;
import com.example.labequipmentborrowingsystem.equipment.repository.EquipmentRepository;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 设备状态/库存聚合规则（与系统设计文档 3.4 保持对齐）：
 * 批次数量管理下，设备对外状态与可用库存按未归还借用记录聚合计算：
 * - 存在任一「归还待验核」记录 → RETURN_VERIFY_PENDING（优先级最高）；
 * - 否则存在任一「借用中」记录 → BORROWED；
 * - 否则 → IN_STOCK；可用库存 = stock_quantity − Σ 未归还借用数量。
 * <p>
 * 用于设备列表/详情/看板对外展示，以及借用、归还、验核等状态自动流转。
 */
@Service
public class EquipmentStateService {

    private final EquipmentRepository equipmentRepository;
    private final BorrowRecordRepository borrowRecordRepository;

    public EquipmentStateService(EquipmentRepository equipmentRepository, BorrowRecordRepository borrowRecordRepository) {
        this.equipmentRepository = equipmentRepository;
        this.borrowRecordRepository = borrowRecordRepository;
    }

    /**
     * 按聚合规则计算设备对外状态。
     */
    public String aggregateStatus(Long equipmentId) {
        List<BorrowRecord> records = borrowRecordRepository.findByEquipmentIdAndStatusIn(
                equipmentId, List.of(RecordStatus.BORROWING, RecordStatus.RETURN_VERIFY_PENDING));
        boolean returnPending = records.stream()
                .anyMatch(r -> RecordStatus.RETURN_VERIFY_PENDING.equals(r.getStatus()));
        if (returnPending) {
            return EquipmentStatus.RETURN_VERIFY_PENDING;
        }
        if (!records.isEmpty()) {
            return EquipmentStatus.BORROWED;
        }
        return EquipmentStatus.IN_STOCK;
    }

    /**
     * 计算可用库存：stock_quantity − Σ 未归还借用数量。
     */
    public int availableQuantity(Equipment equipment) {
        List<BorrowRecord> records = borrowRecordRepository.findByEquipmentIdAndStatusIn(
                equipment.getId(), List.of(RecordStatus.BORROWING, RecordStatus.RETURN_VERIFY_PENDING));
        int borrowed = records.stream().mapToInt(BorrowRecord::getBorrowQuantity).sum();
        return Math.max(0, equipment.getStockQuantity() - borrowed);
    }

    /**
     * 库存细分：借用中、归还待验核、可借数量（供列表/详情对外展示）。
     */
    public Map<String, Object> inventoryBreakdown(Equipment equipment) {
        List<BorrowRecord> records = borrowRecordRepository.findByEquipmentIdAndStatusIn(
                equipment.getId(), List.of(RecordStatus.BORROWING, RecordStatus.RETURN_VERIFY_PENDING));
        int borrowing = 0;
        int returnVerify = 0;
        for (BorrowRecord record : records) {
            int quantity = record.getBorrowQuantity() == null ? 0 : record.getBorrowQuantity();
            if (RecordStatus.BORROWING.equals(record.getStatus())) {
                borrowing += quantity;
            } else if (RecordStatus.RETURN_VERIFY_PENDING.equals(record.getStatus())) {
                returnVerify += quantity;
            }
        }
        int available = Math.max(0, equipment.getStockQuantity() - borrowing - returnVerify);
        Map<String, Object> breakdown = new LinkedHashMap<>();
        breakdown.put("availableQuantity", available);
        breakdown.put("borrowingQuantity", borrowing);
        breakdown.put("returnVerifyQuantity", returnVerify);
        return breakdown;
    }

    /**
     * 借用/归还/验核等状态自动流转后刷新设备状态字段（自动状态流转，杜绝手工改状态）。
     * 维修中/维护中/报废状态由对应状态机显式控制，这里不过度覆盖。
     */
    public Equipment refreshStatus(Equipment equipment) {
        String stored = equipment.getStatus();
        if (!stored.equals(EquipmentStatus.REPAIRING)
                && !stored.equals(EquipmentStatus.MAINTENANCE)
                && !stored.equals(EquipmentStatus.SCRAPPED)) {
            String aggregate = aggregateStatus(equipment.getId());
            if (!aggregate.equals(stored)) {
                equipment.setStatus(aggregate);
            }
        }
        return equipmentRepository.save(equipment);
    }
}