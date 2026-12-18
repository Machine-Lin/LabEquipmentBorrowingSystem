package com.example.labequipmentborrowingsystem.system.controller;

import com.example.labequipmentborrowingsystem.common.result.R;
import com.example.labequipmentborrowingsystem.system.service.SystemConfigService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/configs")
public class AdminConfigController {

    private final SystemConfigService configService;

    public AdminConfigController(SystemConfigService configService) {
        this.configService = configService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('system:config')")
    public R<Map<String, Object>> listConfigs() {
        return R.ok(configService.listConfigs());
    }

    @PutMapping
    @PreAuthorize("hasAuthority('system:config')")
    public R<Void> updateConfigs(@RequestBody Map<String, Object> body) {
        configService.updateConfigs(body);
        return R.ok();
    }
}