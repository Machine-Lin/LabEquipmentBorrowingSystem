package com.example.labequipmentborrowingsystem.equipment.service;

import com.example.labequipmentborrowingsystem.common.constant.OperationType;
import com.example.labequipmentborrowingsystem.common.exception.BizException;
import com.example.labequipmentborrowingsystem.common.util.DateTimeUtil;
import com.example.labequipmentborrowingsystem.common.util.ValueUtils;
import com.example.labequipmentborrowingsystem.equipment.constant.EquipmentStatus;
import com.example.labequipmentborrowingsystem.equipment.entity.Equipment;
import com.example.labequipmentborrowingsystem.equipment.entity.RepairRecord;
import com.example.labequipmentborrowingsystem.equipment.repository.EquipmentRepository;
import com.example.labequipmentborrowingsystem.equipment.repository.RepairRecordRepository;
import com.example.labequipmentborrowingsystem.system.service.OperationLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 设备报修/维修服务（M03）。
 * 报修登记将设备状态自动流转为 REPAIRING；维修完成后自动恢复在库（复用聚合组件刷新）。
 */
@Service
public class RepairService {

    private static final int PARAM_ERROR_CODE = 4000;
    private static final int NOT_FOUND_CODE = 4040;
    private static final int ILLEGAL_STATE_CODE = 4090;

    private final EquipmentRepository equipmentRepository;
    private final RepairRecordRepository repairRecordRepository;
    private final EquipmentStateService stateService;
    private final OperationLogService logService;

    public RepairService(EquipmentRepository equipmentRepository,
                         RepairRecordRepository repairRecordRepository,
                         EquipmentStateService stateService,
                         OperationLogService logService) {
        this.equipmentRepository = equipmentRepository;
        this.repairRecordRepository = repairRecordRepository;
        this.stateService = stateService;
        this.logService = logService;
    }

    /** POST /api/admin/repairs —— 报修登记（设备状态自动流转为 REPAIRING） */
    @Transactional
    public Map<String, Object> createRepairRecord(Long operatorId, Map<String, Object> body) {
        Long equipmentId = ValueUtils.longOf(body, "equipmentId");
        String reason = ValueUtils.str(body, "reason");
        if (equipmentId == null || reason == null || reason.isBlank()) {
            throw new BizException(PARAM_ERROR_CODE, "设备ID与报修原因不能为空");
        }
        Equipment equipment = equipmentRepository.findById(equipmentId)
                .filter(e -> e.getDeleted() == null || e.getDeleted() == 0)
                .orElseThrow(() -> new BizException(NOT_FOUND_CODE, "设备不存在"));
        if (EquipmentStatus.SCRAPPED.equals(equipment.getStatus())) {
            throw new BizException(ILLEGAL_STATE_CODE, "已报废设备无法报修");
        }

        RepairRecord repair = new RepairRecord();
        repair.setEquipmentId(equipmentId);
        repair.setReportUserId(operatorId);
        repair.setReason(reason);
        repair.setStatus("REPAIRING");
        repair.setRepairResult(null);
        repair.setRepairTime(null);
        repair = repairRecordRepository.save(repair);

        equipment.setStatus(EquipmentStatus.REPAIRING);
        equipmentRepository.save(equipment);
        logService.record(operatorId, OperationType.REPAIR_REPORT, "EQUIPMENT", equipmentId, "报修登记：" + reason);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", repair.getId());
        data.put("equipmentStatus", equipment.getStatus());
        return data;
    }

    /** PUT /api/admin/repairs/{id} —— 维修完成（设备状态自动恢复为在库） */
    @Transactional
    public Map<String, Object> finishRepair(Long id, Long operatorId, Map<String, Object> body) {
        RepairRecord repair = repairRecordRepository.findById(id)
                .orElseThrow(() -> new BizException(NOT_FOUND_CODE, "维修记录不存在"));
        if (!"REPAIRING".equals(repair.getStatus())) {
            throw new BizException(ILLEGAL_STATE_CODE, "该维修记录已完结");
        }
        repair.setStatus("FINISHED");
        repair.setRepairResult(ValueUtils.str(body, "repairResult"));
        repair.setRepairTime(LocalDateTime.now());
        repairRecordRepository.save(repair);

        // 维修完成后设备状态自动恢复（复用聚合组件刷新，避免覆盖维修/维护显式状态）
        Equipment equipment = equipmentRepository.findById(repair.getEquipmentId()).orElse(null);
        String equipmentStatus = null;
        if (equipment != null) {
            equipment = stateService.refreshStatus(equipment);
            equipmentStatus = equipment.getStatus();
        }
        logService.record(operatorId, OperationType.REPAIR_FINISH, "EQUIPMENT",
                repair.getEquipmentId(), "维修完成：" + repair.getRepairResult());

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", repair.getId());
        data.put("repairStatus", repair.getStatus());
        data.put("repairTime", DateTimeUtil.format(repair.getRepairTime()));
        data.put("equipmentStatus", equipmentStatus);
        return data;
    }
}