package com.example.labequipmentborrowingsystem.borrow.controller;

import com.example.labequipmentborrowingsystem.common.model.PageResult;
import com.example.labequipmentborrowingsystem.common.result.R;
import com.example.labequipmentborrowingsystem.common.util.SecurityUtils;
import com.example.labequipmentborrowingsystem.borrow.service.BorrowApplicationService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/applications")
public class AdminApplicationController {

    private final BorrowApplicationService applicationService;

    public AdminApplicationController(BorrowApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('borrow:approve')")
    public R<PageResult<Map<String, Object>>> pageApplications(@RequestParam Map<String, Object> query) {
        return R.ok(applicationService.pageApplications(query));
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAuthority('borrow:approve')")
    public R<Map<String, Object>> approveApplication(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Long approverId = SecurityUtils.requireCurrentUserId();
        return R.ok(applicationService.approveApplication(approverId, id, body));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAuthority('borrow:approve')")
    public R<Void> rejectApplication(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Long approverId = SecurityUtils.requireCurrentUserId();
        applicationService.rejectApplication(approverId, id, body);
        return R.ok();
    }

    @PostMapping("/{id}/ai-suggestion")
    @PreAuthorize("hasAuthority('borrow:approve')")
    public R<Map<String, Object>> aiSuggestion(@PathVariable Long id) {
        return R.ok(applicationService.generateApprovalSuggestion(id));
    }

    @PostMapping("/{id}/ai-opinion")
    @PreAuthorize("hasAuthority('borrow:approve')")
    public R<Map<String, Object>> aiOpinion(@PathVariable Long id) {
        return R.ok(applicationService.generateApprovalOpinion(id));
    }

    @PostMapping("/{id}/certify")
    @PreAuthorize("hasAuthority('borrow:approve')")
    public R<Void> certifyAiApproval(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Long approverId = SecurityUtils.requireCurrentUserId();
        applicationService.certifyAiApproval(approverId, id, body);
        return R.ok();
    }
}