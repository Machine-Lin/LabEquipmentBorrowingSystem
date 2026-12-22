package com.example.labequipmentborrowingsystem.statistics.controller;

import com.example.labequipmentborrowingsystem.common.result.R;
import com.example.labequipmentborrowingsystem.common.util.SecurityUtils;
import com.example.labequipmentborrowingsystem.statistics.service.PortalDashboardService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 用户端首页数据看板接口。
 * 返回近期借用人数曲线、热门设备榜与个人借阅日历数据。
 */
@RestController
@RequestMapping("/api/portal/dashboard")
public class PortalDashboardController {

    private final PortalDashboardService portalDashboardService;

    public PortalDashboardController(PortalDashboardService portalDashboardService) {
        this.portalDashboardService = portalDashboardService;
    }

    @GetMapping
    @PreAuthorize("hasRole('USER')")
    public R<Map<String, Object>> dashboard() {
        Long userId = SecurityUtils.requireCurrentUserId();
        return R.ok(portalDashboardService.dashboard(userId));
    }
}