package com.example.labequipmentborrowingsystem.overdue.controller;

import com.example.labequipmentborrowingsystem.common.model.PageResult;
import com.example.labequipmentborrowingsystem.common.result.R;
import com.example.labequipmentborrowingsystem.common.util.SecurityUtils;
import com.example.labequipmentborrowingsystem.overdue.service.OverdueService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/overdue")
public class AdminOverdueController {

    private final OverdueService overdueService;

    public AdminOverdueController(OverdueService overdueService) {
        this.overdueService = overdueService;
    }

    @GetMapping("/list")
    @PreAuthorize("hasAuthority('overdue:remind')")
    public R<PageResult<Map<String, Object>>> overdueSummary(@RequestParam Map<String, Object> query) {
        return R.ok(overdueService.pageOverdueSummaries(query));
    }

    @GetMapping("/reminders")
    @PreAuthorize("hasAuthority('overdue:remind')")
    public R<PageResult<Map<String, Object>>> remindRecords(@RequestParam Map<String, Object> query) {
        return R.ok(overdueService.pageReminders(query));
    }

    @PostMapping("/{recordId}/recall")
    @PreAuthorize("hasAuthority('overdue:remind')")
    public R<Map<String, Object>> recall(@PathVariable Long recordId,
                                         @RequestBody(required = false) Map<String, Object> body) {
        Long operatorId = SecurityUtils.requireCurrentUserId();
        return R.ok(overdueService.recall(operatorId, recordId, body));
    }
}