package com.example.labequipmentborrowingsystem.user.controller;

import com.example.labequipmentborrowingsystem.common.result.R;
import com.example.labequipmentborrowingsystem.user.service.RoleService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminRoleController {

    private final RoleService roleService;

    public AdminRoleController(RoleService roleService) {
        this.roleService = roleService;
    }

    @GetMapping("/roles")
    @PreAuthorize("hasAuthority('user:manage')")
    public R<List<Map<String, Object>>> listRoles() {
        return R.ok(roleService.listRoles());
    }

    @PostMapping("/roles")
    @PreAuthorize("hasAuthority('user:manage')")
    public R<Map<String, Object>> createRole(@RequestBody Map<String, Object> body) {
        return R.ok(roleService.createRole(body));
    }

    @PutMapping("/roles/{id}")
    @PreAuthorize("hasAuthority('user:manage')")
    public R<Void> updateRole(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        roleService.updateRole(id, body);
        return R.ok();
    }

    @DeleteMapping("/roles/{id}")
    @PreAuthorize("hasAuthority('user:manage')")
    public R<Void> deleteRole(@PathVariable Long id) {
        roleService.deleteRole(id);
        return R.ok();
    }

    @GetMapping("/roles/{id}/permissions")
    @PreAuthorize("hasAuthority('user:manage')")
    public R<Map<String, Object>> getRolePermissions(@PathVariable Long id) {
        return R.ok(roleService.getRolePermissions(id));
    }

    @PutMapping("/roles/{id}/permissions")
    @PreAuthorize("hasAuthority('user:manage')")
    public R<Void> assignRolePermissions(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        roleService.assignRolePermissions(id, body);
        return R.ok();
    }

    @GetMapping("/permissions")
    @PreAuthorize("hasAuthority('user:manage')")
    public R<List<Map<String, Object>>> listPermissions() {
        return R.ok(roleService.listPermissions());
    }
}