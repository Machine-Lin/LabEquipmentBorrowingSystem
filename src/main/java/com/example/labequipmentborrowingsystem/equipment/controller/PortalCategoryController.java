package com.example.labequipmentborrowingsystem.equipment.controller;

import com.example.labequipmentborrowingsystem.common.result.R;
import com.example.labequipmentborrowingsystem.equipment.service.EquipmentCategoryService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/portal/categories")
public class PortalCategoryController {

    private final EquipmentCategoryService categoryService;

    public PortalCategoryController(EquipmentCategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public R<List<Map<String, Object>>> categoryTree() {
        return R.ok(categoryService.categoryTree());
    }
}