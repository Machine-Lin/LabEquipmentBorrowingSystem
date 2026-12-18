package com.example.labequipmentborrowingsystem.borrow.controller;

import com.example.labequipmentborrowingsystem.borrow.service.BorrowReturnService;
import com.example.labequipmentborrowingsystem.common.model.PageResult;
import com.example.labequipmentborrowingsystem.common.result.R;
import com.example.labequipmentborrowingsystem.common.util.SecurityUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/portal/records")
public class PortalRecordController {

    private final BorrowReturnService borrowReturnService;

    public PortalRecordController(BorrowReturnService borrowReturnService) {
        this.borrowReturnService = borrowReturnService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('borrow:view')")
    public R<PageResult<Map<String, Object>>> pageMyRecords(@RequestParam Map<String, Object> query) {
        Long userId = SecurityUtils.requireCurrentUserId();
        return R.ok(borrowReturnService.pageMyRecords(userId, query));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('borrow:view')")
    public R<Map<String, Object>> recordDetail(@PathVariable Long id) {
        Long userId = SecurityUtils.requireCurrentUserId();
        return R.ok(borrowReturnService.recordDetail(userId, id));
    }

    @PostMapping("/{id}/return")
    @PreAuthorize("hasAuthority('return:register')")
    public R<Map<String, Object>> registerReturn(@PathVariable Long id,
                                                 @RequestBody(required = false) Map<String, Object> body,
                                                 @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        Long userId = SecurityUtils.requireCurrentUserId();
        return R.ok(borrowReturnService.registerReturn(userId, id, body, idempotencyKey));
    }
}