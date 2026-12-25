package com.example.labequipmentborrowingsystem.user.controller;

import com.example.labequipmentborrowingsystem.common.model.PageResult;
import com.example.labequipmentborrowingsystem.common.result.R;
import com.example.labequipmentborrowingsystem.credit.service.CreditService;
import com.example.labequipmentborrowingsystem.user.service.UserService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {

    private final UserService userService;
    private final CreditService creditService;

    public AdminUserController(UserService userService, CreditService creditService) {
        this.userService = userService;
        this.creditService = creditService;
    }

    @GetMapping("/{id}/credit")
    @PreAuthorize("hasAuthority('user:manage')")
    public R<Map<String, Object>> userCreditRecords(@PathVariable Long id) {
        return R.ok(creditService.getCreditRecords(id));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('user:manage')")
    public R<PageResult<Map<String, Object>>> pageUsers(@RequestParam Map<String, Object> query) {
        return R.ok(userService.pageUsers(query));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('user:manage')")
    public R<Map<String, Object>> createUser(@RequestBody Map<String, Object> body) {
        return R.ok(userService.createUser(body));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('user:manage')")
    public R<Void> updateUser(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        userService.updateUser(id, body);
        return R.ok();
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAuthority('user:manage')")
    public R<Void> updateUserStatus(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        userService.updateUserStatus(id, body);
        return R.ok();
    }

    @PutMapping("/{id}/roles")
    @PreAuthorize("hasAuthority('user:manage')")
    public R<Void> assignRoles(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        userService.assignRoles(id, body);
        return R.ok();
    }
}