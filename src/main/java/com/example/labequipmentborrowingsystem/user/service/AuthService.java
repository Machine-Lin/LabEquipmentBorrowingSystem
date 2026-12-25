package com.example.labequipmentborrowingsystem.user.service;

import com.example.labequipmentborrowingsystem.common.auth.TokenService;
import com.example.labequipmentborrowingsystem.common.constant.ConfigKeys;
import com.example.labequipmentborrowingsystem.common.constant.OperationType;
import com.example.labequipmentborrowingsystem.common.exception.BizException;
import com.example.labequipmentborrowingsystem.common.util.SecurityUtils;
import com.example.labequipmentborrowingsystem.common.util.ValueUtils;
import com.example.labequipmentborrowingsystem.credit.service.CreditService;
import com.example.labequipmentborrowingsystem.system.service.OperationLogService;
import com.example.labequipmentborrowingsystem.system.service.SystemConfigService;
import com.example.labequipmentborrowingsystem.user.entity.Role;
import com.example.labequipmentborrowingsystem.user.entity.User;
import com.example.labequipmentborrowingsystem.user.repository.RoleRepository;
import com.example.labequipmentborrowingsystem.user.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 认证与个人中心服务（M01）。
 * 注册默认赋予「普通用户」角色（default_role 配置）；密码 BCrypt 加密存储；
 * 登录签发令牌（内存实现，可替换为 JWT），权限由认证过滤器实时从库组装。
 */
@Service
public class AuthService {

    private static final int LOGIN_ERROR_CODE = 4011;
    private static final int DISABLED_ERROR_CODE = 4012;
    private static final int PASSWORD_ERROR_CODE = 4013;
    private static final int PARAM_ERROR_CODE = 4000;

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final SystemConfigService configService;
    private final OperationLogService logService;
    private final CreditService creditService;

    public AuthService(UserRepository userRepository, RoleRepository roleRepository,
                       PasswordEncoder passwordEncoder, TokenService tokenService,
                       SystemConfigService configService, OperationLogService logService,
                       CreditService creditService) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.configService = configService;
        this.logService = logService;
        this.creditService = creditService;
    }

    /** POST /api/auth/register —— 用户注册 */
    @Transactional
    public Map<String, Object> register(Map<String, Object> body) {
        String loginNo = ValueUtils.str(body, "loginNo");
        String password = ValueUtils.str(body, "password");
        String realName = ValueUtils.str(body, "realName");
        if (loginNo == null || loginNo.isBlank() || password == null || password.isBlank()
                || realName == null || realName.isBlank()) {
            throw new BizException(PARAM_ERROR_CODE, "登录账号、密码、姓名不能为空");
        }
        if (userRepository.findByLoginNo(loginNo).isPresent()) {
            throw new BizException(1001, "学号/工号已存在");
        }

        User user = new User();
        user.setLoginNo(loginNo);
        user.setPassword(passwordEncoder.encode(password));
        user.setRealName(realName);
        user.setPhone(ValueUtils.str(body, "phone"));
        user.setEmail(ValueUtils.str(body, "email"));
        user.setStatus(1);
        user.setCreditScore(100);
        user.setDeleted(0);

        // 默认角色（default_role 配置，缺省 USER）
        String defaultRoleCode = configService.getString(ConfigKeys.DEFAULT_ROLE);
        if (defaultRoleCode == null || defaultRoleCode.isBlank()) {
            defaultRoleCode = "USER";
        }
        String roleCode = defaultRoleCode;
        Set<Role> defaultRoles = roleRepository.findByRoleCode(roleCode)
                .map(role -> {
                    Set<Role> roles = new HashSet<>();
                    roles.add(role);
                    return roles;
                })
                .orElse(null);
        if (defaultRoles != null) {
            user.setRoles(defaultRoles);
        }
        user = userRepository.save(user);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", user.getId());
        return data;
    }

    /** POST /api/auth/login —— 登录 */
    @Transactional
    public Map<String, Object> login(Map<String, Object> body) {
        String loginNo = ValueUtils.str(body, "loginNo");
        String password = ValueUtils.str(body, "password");
        User user = userRepository.findByLoginNo(loginNo)
                .orElseThrow(() -> new BizException(LOGIN_ERROR_CODE, "账号或密码错误"));
        if (user.getDeleted() != null && user.getDeleted() == 1) {
            throw new BizException(LOGIN_ERROR_CODE, "账号或密码错误");
        }
        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new BizException(LOGIN_ERROR_CODE, "账号或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() == 0) {
            throw new BizException(DISABLED_ERROR_CODE, "账号已被禁用");
        }

        String token = tokenService.issue(user.getId());
        logService.record(user.getId(), OperationType.LOGIN, "USER", user.getId(), "用户登录");

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("accessToken", token);
        data.put("tokenType", "Bearer");
        data.put("expiresIn", TimeUnit.HOURS.toSeconds(2));
        data.put("user", buildUserProfile(user));
        return data;
    }

    /** POST /api/auth/logout —— 退出登录 */
    public void logout(String token) {
        if (token != null) {
            tokenService.revoke(token);
        }
    }

    /** GET /api/auth/me —— 当前用户信息 */
    public Map<String, Object> me(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BizException(4040, "资源不存在"));
        return buildUserProfile(user);
    }

    /** PUT /api/auth/password —— 修改密码 */
    @Transactional
    public void updatePassword(Long userId, Map<String, Object> body) {
        String oldPassword = ValueUtils.str(body, "oldPassword");
        String newPassword = ValueUtils.str(body, "newPassword");
        if (newPassword == null || newPassword.length() < 6) {
            throw new BizException(PASSWORD_ERROR_CODE, "旧密码错误或新密码不合规");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BizException(PASSWORD_ERROR_CODE, "旧密码错误或新密码不合规"));
        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw new BizException(PASSWORD_ERROR_CODE, "旧密码错误或新密码不合规");
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }

    /** PUT /api/auth/profile —— 修改个人信息 */
    @Transactional
    public void updateProfile(Long userId, Map<String, Object> body) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BizException(4040, "资源不存在"));
        String realName = ValueUtils.str(body, "realName");
        if (realName != null && !realName.isBlank()) {
            user.setRealName(realName);
        }
        user.setPhone(ValueUtils.str(body, "phone"));
        user.setEmail(ValueUtils.str(body, "email"));
        userRepository.save(user);
    }

    /** 当前用户 Id 校验（登录态） */
    public Long requireCurrentUserId() {
        Long userId = SecurityUtils.requireCurrentUserId();
        if (userId == null) {
            throw new BizException(4010, "未登录或凭证已过期");
        }
        return userId;
    }

    private Map<String, Object> buildUserProfile(User user) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", user.getId());
        map.put("loginNo", user.getLoginNo());
        map.put("realName", user.getRealName());
        map.put("phone", user.getPhone());
        map.put("email", user.getEmail());
        map.put("status", user.getStatus());
        map.put("creditScore", creditService.getCreditScore(user.getId()));
        map.put("creditDetail", creditService.getCreditDetail(user.getId()));
        map.put("createTime", user.getCreateTime() == null
                ? "" : DateTimeFormatter
                .ofPattern("yyyy-MM-dd HH:mm:ss").format(user.getCreateTime()));
        if (user.getRoles() != null) {
            List<String> roles = user.getRoles().stream()
                    .map(Role::getRoleCode)
                    .toList();
            map.put("roles", roles);
        }
        return map;
    }
}