package com.example.labequipmentborrowingsystem.common.util;

import com.example.labequipmentborrowingsystem.common.exception.BizException;
import com.example.labequipmentborrowingsystem.user.entity.User;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public final class SecurityUtils {

    private static final int NOT_LOGIN_CODE = 4010;

    private SecurityUtils() {
    }

    public static Long currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth instanceof AnonymousAuthenticationToken || !auth.isAuthenticated()) {
            return null;
        }
        Object principal = auth.getPrincipal();
        if (principal instanceof Long id) {
            return id;
        }
        if (principal instanceof User user) {
            return user.getId();
        }
        return null;
    }

    public static Long requireCurrentUserId() {
        Long userId = currentUserId();
        if (userId == null) {
            throw new BizException(NOT_LOGIN_CODE, "未登录或凭证已过期");
        }
        return userId;
    }
}