package com.example.labequipmentborrowingsystem.overdue.controller;

import com.example.labequipmentborrowingsystem.common.result.R;
import com.example.labequipmentborrowingsystem.common.util.SecurityUtils;
import com.example.labequipmentborrowingsystem.overdue.service.OverdueService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/portal/reminders")
public class PortalReminderController {

    private final OverdueService overdueService;

    public PortalReminderController(OverdueService overdueService) {
        this.overdueService = overdueService;
    }

    @GetMapping
    @PreAuthorize("hasRole('USER')")
    public R<List<Map<String, Object>>> myReminders() {
        Long userId = SecurityUtils.requireCurrentUserId();
        return R.ok(overdueService.myReminders(userId));
    }
}