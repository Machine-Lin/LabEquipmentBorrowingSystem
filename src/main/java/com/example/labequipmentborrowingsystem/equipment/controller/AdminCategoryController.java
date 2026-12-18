package com.example.labequipmentborrowingsystem.equipment.controller;

import com.example.labequipmentborrowingsystem.common.result.R;
import com.example.labequipmentborrowingsystem.equipment.service.EquipmentCategoryService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/categories")
public class AdminCategoryController {

    private final EquipmentCategoryService categoryService;

    public AdminCategoryController(EquipmentCategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('equipment:category')")
    public R<Map<String, Object>> createCategory(@RequestBody Map<String, Object> body) {
        return R.ok(categoryService.createCategory(body));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('equipment:category')")
    public R<Void> updateCategory(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        categoryService.updateCategory(id, body);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('equipment:category')")
    public R<Void> deleteCategory(@PathVariable Long id) {
        categoryService.deleteCategory(id);
        return R.ok();
    }
}