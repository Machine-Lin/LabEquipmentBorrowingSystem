package com.example.labequipmentborrowingsystem.user.controller;

import com.example.labequipmentborrowingsystem.common.result.R;
import com.example.labequipmentborrowingsystem.common.util.SecurityUtils;
import com.example.labequipmentborrowingsystem.user.service.AuthService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public R<Map<String, Object>> register(@RequestBody Map<String, Object> body) {
        return R.ok(authService.register(body));
    }

    @PostMapping("/login")
    public R<Map<String, Object>> login(@RequestBody Map<String, Object> body) {
        return R.ok(authService.login(body));
    }

    @PostMapping("/logout")
    @PreAuthorize("isAuthenticated()")
    public R<Void> logout(@RequestHeader(value = "Authorization", required = false) String authorization) {
        String token = authorization != null && authorization.startsWith("Bearer ")
                ? authorization.substring(7)
                : null;
        authService.logout(token);
        return R.ok();
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public R<Map<String, Object>> me() {
        return R.ok(authService.me(SecurityUtils.requireCurrentUserId()));
    }

    @PutMapping("/password")
    @PreAuthorize("isAuthenticated()")
    public R<Void> updatePassword(@RequestBody Map<String, Object> body) {
        authService.updatePassword(SecurityUtils.requireCurrentUserId(), body);
        return R.ok();
    }

    @PutMapping("/profile")
    @PreAuthorize("isAuthenticated()")
    public R<Void> updateProfile(@RequestBody Map<String, Object> body) {
        authService.updateProfile(SecurityUtils.requireCurrentUserId(), body);
        return R.ok();
    }
}