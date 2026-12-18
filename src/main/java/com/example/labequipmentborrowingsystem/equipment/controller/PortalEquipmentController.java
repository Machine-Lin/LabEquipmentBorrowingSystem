package com.example.labequipmentborrowingsystem.equipment.controller;

import com.example.labequipmentborrowingsystem.common.model.PageResult;
import com.example.labequipmentborrowingsystem.common.result.R;
import com.example.labequipmentborrowingsystem.equipment.service.EquipmentService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/portal/equipment")
public class PortalEquipmentController {

    private final EquipmentService equipmentService;

    public PortalEquipmentController(EquipmentService equipmentService) {
        this.equipmentService = equipmentService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('equipment:view')")
    public R<PageResult<Map<String, Object>>> pageEquipment(@RequestParam Map<String, Object> query) {
        return R.ok(equipmentService.pageEquipment(query));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('equipment:view')")
    public R<Map<String, Object>> equipmentDetail(@PathVariable Long id) {
        return R.ok(equipmentService.equipmentDetail(id));
    }
}