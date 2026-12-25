package com.example.labequipmentborrowingsystem.user.service;

import com.example.labequipmentborrowingsystem.common.exception.BizException;
import com.example.labequipmentborrowingsystem.common.model.PageResult;
import com.example.labequipmentborrowingsystem.common.util.DateTimeUtil;
import com.example.labequipmentborrowingsystem.common.util.ValueUtils;
import com.example.labequipmentborrowingsystem.credit.service.CreditService;
import com.example.labequipmentborrowingsystem.user.entity.Role;
import com.example.labequipmentborrowingsystem.user.entity.User;
import com.example.labequipmentborrowingsystem.user.repository.RoleRepository;
import com.example.labequipmentborrowingsystem.user.repository.UserRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 用户管理服务（M01）。
 * 后台用户分页 / 新增 / 编辑 / 启停用 / 分配角色。
 */
@Service
public class UserService {

    private static final int NOT_FOUND_CODE = 4040;

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final CreditService creditService;

    public UserService(UserRepository userRepository, RoleRepository roleRepository,
                       PasswordEncoder passwordEncoder, CreditService creditService) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.creditService = creditService;
    }

    /** GET /api/admin/users —— 用户分页列表 */
    public PageResult<Map<String, Object>> pageUsers(Map<String, Object> query) {
        Integer page = ValueUtils.intOf(query, "page", 1);
        Integer size = ValueUtils.intOf(query, "size", 10);
        String keyword = ValueUtils.str(query, "keyword");
        String loginNo = ValueUtils.str(query, "loginNo");
        Integer status = ValueUtils.intOf(query, "status", null);
        Long roleId = ValueUtils.longOf(query, "roleId");

        Specification<User> spec = (root, criteria, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("deleted"), 0));
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (keyword != null && !keyword.isBlank()) {
                String like = "%" + keyword + "%";
                predicates.add(cb.or(
                        cb.like(root.get("loginNo"), like),
                        cb.like(root.get("realName"), like)));
            }
            if (loginNo != null && !loginNo.isBlank()) {
                predicates.add(cb.like(root.get("loginNo"), "%" + loginNo + "%"));
            }
            if (roleId != null) {
                predicates.add(cb.equal(root.join("roles").get("id"), roleId));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        PageRequest pageable = PageRequest.of(Math.max(0, page - 1), size, Sort.by(Sort.Direction.DESC, "createTime"));
        Page<User> result = userRepository.findAll(spec, pageable);
        List<Map<String, Object>> list = result.getContent().stream().map(this::toMap).toList();
        return PageResult.of(list, result.getTotalElements(), page, size);
    }

    /** POST /api/admin/users —— 创建用户 */
    @Transactional
    public Map<String, Object> createUser(Map<String, Object> body) {
        String loginNo = ValueUtils.str(body, "loginNo");
        String password = ValueUtils.str(body, "password");
        String realName = ValueUtils.str(body, "realName");
        if (loginNo == null || loginNo.isBlank() || password == null || password.isBlank()
                || realName == null || realName.isBlank()) {
            throw new BizException(4000, "登录账号、密码、姓名不能为空");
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
        user.setStatus(ValueUtils.intOf(body, "status", 1));
        user.setCreditScore(100);
        user.setDeleted(0);
        assignRolesToUser(user, body);
        user = userRepository.save(user);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", user.getId());
        return data;
    }

    /** PUT /api/admin/users/{id} —— 编辑用户（不含角色与密码，见单独接口） */
    @Transactional
    public void updateUser(Long id, Map<String, Object> body) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new BizException(NOT_FOUND_CODE, "用户不存在"));
        String realName = ValueUtils.str(body, "realName");
        if (realName != null && !realName.isBlank()) {
            user.setRealName(realName);
        }
        user.setPhone(ValueUtils.str(body, "phone"));
        user.setEmail(ValueUtils.str(body, "email"));
        user.setStatus(ValueUtils.intOf(body, "status", user.getStatus()));
        userRepository.save(user);
    }

    /** PUT /api/admin/users/{id}/status —— 启用/禁用 */
    @Transactional
    public void updateUserStatus(Long id, Map<String, Object> body) {
        Integer status = ValueUtils.intOf(body, "status", null);
        if (status == null || (status != 0 && status != 1)) {
            throw new BizException(4000, "status 取值仅支持 0/1");
        }
        User user = userRepository.findById(id)
                .orElseThrow(() -> new BizException(NOT_FOUND_CODE, "用户不存在"));
        user.setStatus(status);
        userRepository.save(user);
    }

    /** PUT /api/admin/users/{id}/roles —— 分配角色 */
    @Transactional
    public void assignRoles(Long id, Map<String, Object> body) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new BizException(NOT_FOUND_CODE, "用户不存在"));
        assignRolesToUser(user, body);
        userRepository.save(user);
    }

    private void assignRolesToUser(User user, Map<String, Object> body) {
        Object raw = body == null ? null : body.get("roleIds");
        Set<Role> roles = new HashSet<>();
        if (raw instanceof List<?> roleIds) {
            for (Object roleId : roleIds) {
                if (roleId == null) {
                    continue;
                }
                Long id = toLong(roleId);
                if (id != null) {
                    roleRepository.findById(id).ifPresent(roles::add);
                }
            }
        }
        user.setRoles(roles);
    }

    private Long toLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.parseLong(value.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Map<String, Object> toMap(User user) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", user.getId());
        map.put("loginNo", user.getLoginNo());
        map.put("realName", user.getRealName());
        map.put("phone", user.getPhone());
        map.put("email", user.getEmail());
        map.put("status", user.getStatus());
        map.put("creditScore", creditService.getCreditScore(user.getId()));
        map.put("createTime", DateTimeUtil.format(user.getCreateTime()));
        if (user.getRoles() != null) {
            map.put("roles", user.getRoles().stream().map(Role::getRoleCode).toList());
        }
        return map;
    }
}