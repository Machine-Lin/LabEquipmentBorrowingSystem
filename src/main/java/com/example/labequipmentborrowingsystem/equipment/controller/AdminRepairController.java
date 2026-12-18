package com.example.labequipmentborrowingsystem.equipment.controller;

import com.example.labequipmentborrowingsystem.common.result.R;
import com.example.labequipmentborrowingsystem.common.util.SecurityUtils;
import com.example.labequipmentborrowingsystem.equipment.service.RepairService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/repairs")
public class AdminRepairController {

    private final RepairService repairService;

    public AdminRepairController(RepairService repairService) {
        this.repairService = repairService;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('equipment:edit')")
    public R<Map<String, Object>> createRepairRecord(@RequestBody Map<String, Object> body) {
        Long operatorId = SecurityUtils.requireCurrentUserId();
        return R.ok(repairService.createRepairRecord(operatorId, body));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('equipment:edit')")
    public R<Map<String, Object>> finishRepair(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Long operatorId = SecurityUtils.requireCurrentUserId();
        return R.ok(repairService.finishRepair(id, operatorId, body));
    }
}