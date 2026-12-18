package com.example.labequipmentborrowingsystem.borrow.controller;

import com.example.labequipmentborrowingsystem.borrow.service.BorrowReturnService;
import com.example.labequipmentborrowingsystem.common.model.PageResult;
import com.example.labequipmentborrowingsystem.common.result.R;
import com.example.labequipmentborrowingsystem.common.util.SecurityUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/records")
public class AdminRecordController {

    private final BorrowReturnService borrowReturnService;

    public AdminRecordController(BorrowReturnService borrowReturnService) {
        this.borrowReturnService = borrowReturnService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('return:verify')")
    public R<PageResult<Map<String, Object>>> pageRecords(@RequestParam Map<String, Object> query) {
        return R.ok(borrowReturnService.pageRecords(query));
    }

    @PostMapping("/{id}/verify")
    @PreAuthorize("hasAuthority('return:verify')")
    public R<Map<String, Object>> verifyRecord(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Long operatorId = SecurityUtils.requireCurrentUserId();
        return R.ok(borrowReturnService.verifyRecord(operatorId, id, body));
    }

    @PostMapping("/{id}/abnormal")
    @PreAuthorize("hasAuthority('return:verify')")
    public R<Map<String, Object>> abnormalRecord(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Long operatorId = SecurityUtils.requireCurrentUserId();
        return R.ok(borrowReturnService.abnormalRecord(operatorId, id, body));
    }
}