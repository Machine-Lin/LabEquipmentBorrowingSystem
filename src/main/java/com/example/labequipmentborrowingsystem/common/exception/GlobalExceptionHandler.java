package com.example.labequipmentborrowingsystem.common.exception;

import com.example.labequipmentborrowingsystem.common.result.R;
import com.example.labequipmentborrowingsystem.common.util.SecurityUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final int NOT_LOGIN_CODE = 4010;
    private static final int NO_PERMISSION_CODE = 4030;
    private static final int NOT_FOUND_CODE = 4040;

    @ExceptionHandler(BizException.class)
    public R<Void> handleBizException(BizException e) {
        return R.fail(e.getCode(), e.getMessage());
    }

    /** 未登录/凭证无效或过期（Token 缺失、无效、过期） */
    @ExceptionHandler(AuthenticationException.class)
    public R<Void> handleAuthenticationException(AuthenticationException e) {
        log.warn("认证失败: {}", e.getMessage());
        return R.fail(NOT_LOGIN_CODE, "未登录或凭证已过期");
    }

    /** 鉴权失败：无 token 访问返回 4010，已登录但权限不足返回 4030 */
    @ExceptionHandler(AccessDeniedException.class)
    public R<Void> handleAccessDenied(AccessDeniedException e) {
        boolean loggedIn = SecurityUtils.currentUserId() != null;
        if (!loggedIn) {
            return R.fail(NOT_LOGIN_CODE, "未登录或凭证已过期");
        }
        log.warn("权限不足: {}", e.getMessage());
        return R.fail(NO_PERMISSION_CODE, "无权限");
    }

    /** 请求路径不存在（文档未定义的 URL） */
    @ExceptionHandler(NoResourceFoundException.class)
    public R<Void> handleNoResourceFound(NoResourceFoundException e) {
        return R.fail(NOT_FOUND_CODE, "资源不存在");
    }

    @ExceptionHandler(Exception.class)
    public R<Void> handleException(Exception e) {
        log.error("系统内部错误", e);
        return R.fail(5000, "系统内部错误");
    }
}