package com.example.labequipmentborrowingsystem.system.controller;

import com.example.labequipmentborrowingsystem.common.model.PageResult;
import com.example.labequipmentborrowingsystem.common.result.R;
import com.example.labequipmentborrowingsystem.system.service.OperationLogService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/logs")
public class AdminLogController {

    private final OperationLogService logService;

    public AdminLogController(OperationLogService logService) {
        this.logService = logService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('log:view')")
    public R<PageResult<Map<String, Object>>> pageLogs(@RequestParam Map<String, Object> query) {
        return R.ok(logService.pageLogs(query));
    }
}