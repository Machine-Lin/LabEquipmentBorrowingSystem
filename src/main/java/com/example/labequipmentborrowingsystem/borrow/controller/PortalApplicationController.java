package com.example.labequipmentborrowingsystem.borrow.controller;

import com.example.labequipmentborrowingsystem.common.model.PageResult;
import com.example.labequipmentborrowingsystem.common.result.R;
import com.example.labequipmentborrowingsystem.common.util.SecurityUtils;
import com.example.labequipmentborrowingsystem.borrow.service.BorrowApplicationService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/portal/applications")
public class PortalApplicationController {

    private final BorrowApplicationService applicationService;

    public PortalApplicationController(BorrowApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('borrow:create')")
    public R<Map<String, Object>> createApplication(@RequestBody Map<String, Object> body,
                                                    @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        Long userId = SecurityUtils.requireCurrentUserId();
        return R.ok(applicationService.createApplication(userId, body, idempotencyKey));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('borrow:create')")
    public R<Void> editApplication(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Long userId = SecurityUtils.requireCurrentUserId();
        applicationService.editApplication(userId, id, body);
        return R.ok();
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("hasAuthority('borrow:create')")
    public R<Map<String, Object>> submitApplication(@PathVariable Long id) {
        Long userId = SecurityUtils.requireCurrentUserId();
        return R.ok(applicationService.submitApplication(userId, id));
    }

    @PostMapping("/urgent")
    @PreAuthorize("hasAuthority('borrow:create')")
    public R<Map<String, Object>> urgentApply(@RequestBody Map<String, Object> body,
                                              @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        Long userId = SecurityUtils.requireCurrentUserId();
        return R.ok(applicationService.urgentApply(userId, body, idempotencyKey));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAuthority('borrow:cancel')")
    public R<Void> cancelApplication(@PathVariable Long id) {
        Long userId = SecurityUtils.requireCurrentUserId();
        applicationService.cancelApplication(userId, id);
        return R.ok();
    }

    @GetMapping
    @PreAuthorize("hasAuthority('borrow:create')")
    public R<PageResult<Map<String, Object>>> pageMyApplications(@RequestParam Map<String, Object> query) {
        Long userId = SecurityUtils.requireCurrentUserId();
        return R.ok(applicationService.pageMyApplications(userId, query));
    }

    @GetMapping("/borrow-rule")
    @PreAuthorize("hasAuthority('borrow:create')")
    public R<Map<String, Object>> borrowRule() {
        return R.ok(applicationService.borrowRule());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('borrow:create')")
    public R<Map<String, Object>> applicationDetail(@PathVariable Long id) {
        Long userId = SecurityUtils.requireCurrentUserId();
        return R.ok(applicationService.applicationDetail(userId, id));
    }
}