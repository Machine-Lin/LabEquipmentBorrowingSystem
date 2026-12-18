package com.example.labequipmentborrowingsystem.equipment.controller;

import com.example.labequipmentborrowingsystem.common.result.R;
import com.example.labequipmentborrowingsystem.equipment.service.EquipmentService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/equipment")
public class AdminEquipmentController {

    private final EquipmentService equipmentService;

    public AdminEquipmentController(EquipmentService equipmentService) {
        this.equipmentService = equipmentService;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('equipment:add')")
    public R<Map<String, Object>> createEquipment(@RequestBody Map<String, Object> body) {
        return R.ok(equipmentService.createEquipment(body));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('equipment:edit')")
    public R<Void> updateEquipment(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        equipmentService.updateEquipment(id, body);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('equipment:delete')")
    public R<Void> deleteEquipment(@PathVariable Long id, @RequestParam(defaultValue = "delete") String type) {
        equipmentService.deleteEquipment(id, type);
        return R.ok();
    }

    @PostMapping("/import")
    @PreAuthorize("hasAuthority('equipment:import')")
    public R<Map<String, Object>> importEquipment(@RequestBody Map<String, Object> body) {
        return R.ok(equipmentService.importEquipment(body));
    }

    @GetMapping("/export")
    @PreAuthorize("hasAuthority('equipment:export')")
    public void exportEquipment(@RequestParam Map<String, Object> query, HttpServletResponse response) throws IOException {
        String csv = equipmentService.exportEquipment(query);
        response.setContentType("text/csv;charset=UTF-8");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader("Content-Disposition", "attachment; filename=equipment.csv");
        response.getOutputStream().write(("\uFEFF" + csv).getBytes(StandardCharsets.UTF_8));
        response.getOutputStream().flush();
    }

    @GetMapping("/status")
    @PreAuthorize("hasAuthority('equipment:view')")
    public R<Map<String, Object>> equipmentStatusBoard() {
        return R.ok(equipmentService.equipmentStatusBoard());
    }
}