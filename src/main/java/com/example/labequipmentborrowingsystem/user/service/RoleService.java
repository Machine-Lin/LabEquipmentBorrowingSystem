package com.example.labequipmentborrowingsystem.user.service;

import com.example.labequipmentborrowingsystem.common.exception.BizException;
import com.example.labequipmentborrowingsystem.common.util.ValueUtils;
import com.example.labequipmentborrowingsystem.user.entity.Permission;
import com.example.labequipmentborrowingsystem.user.entity.Role;
import com.example.labequipmentborrowingsystem.user.repository.PermissionRepository;
import com.example.labequipmentborrowingsystem.user.repository.RoleRepository;
import com.example.labequipmentborrowingsystem.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 角色与权限管理服务（M01）。
 * 角色增删改、角色-权限分配、权限列表查询。
 */
@Service
public class RoleService {

    private static final int PARAM_ERROR_CODE = 4000;
    private static final int NOT_FOUND_CODE = 4040;

    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final UserRepository userRepository;

    public RoleService(RoleRepository roleRepository, PermissionRepository permissionRepository,
                       UserRepository userRepository) {
        this.roleRepository = roleRepository;
        this.permissionRepository = permissionRepository;
        this.userRepository = userRepository;
    }

    /** GET /api/admin/roles —— 角色列表 */
    public List<Map<String, Object>> listRoles() {
        return roleRepository.findAll().stream().map(this::roleToMap).toList();
    }

    /** POST /api/admin/roles —— 创建角色 */
    @Transactional
    public Map<String, Object> createRole(Map<String, Object> body) {
        String roleCode = ValueUtils.str(body, "roleCode");
        String roleName = ValueUtils.str(body, "roleName");
        if (roleCode == null || roleCode.isBlank() || roleName == null || roleName.isBlank()) {
            throw new BizException(PARAM_ERROR_CODE, "角色编码与名称不能为空");
        }
        if (roleRepository.existsByRoleCode(roleCode)) {
            throw new BizException(1501, "配置键已存在");
        }
        Role role = new Role();
        role.setRoleCode(roleCode);
        role.setRoleName(roleName);
        role.setDescription(ValueUtils.str(body, "description"));
        role = roleRepository.save(role);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", role.getId());
        return data;
    }

    /** PUT /api/admin/roles/{id} —— 编辑角色 */
    @Transactional
    public void updateRole(Long id, Map<String, Object> body) {
        Role role = roleRepository.findById(id)
                .orElseThrow(() -> new BizException(NOT_FOUND_CODE, "角色不存在"));
        String roleName = ValueUtils.str(body, "roleName");
        if (roleName != null && !roleName.isBlank()) {
            role.setRoleName(roleName);
        }
        role.setDescription(ValueUtils.str(body, "description"));
        roleRepository.save(role);
    }

    /** DELETE /api/admin/roles/{id} —— 删除角色（存在关联用户时不允许删除） */
    @Transactional
    public void deleteRole(Long id) {
        Role role = roleRepository.findById(id)
                .orElseThrow(() -> new BizException(NOT_FOUND_CODE, "角色不存在"));
        if (userRepository.countByRoles_Id(id) > 0) {
            throw new BizException(4090, "该角色下存在用户，不允许删除");
        }
        role.setPermissions(new HashSet<>());
        roleRepository.save(role);
        roleRepository.delete(role);
    }

    /** GET /api/admin/roles/{id}/permissions —— 角色权限（接口 #16 约定 {roleId, permissionIds}） */
    public Map<String, Object> getRolePermissions(Long id) {
        Role role = roleRepository.findById(id)
                .orElseThrow(() -> new BizException(NOT_FOUND_CODE, "角色不存在"));
        List<Long> permissionIds = new ArrayList<>();
        if (role.getPermissions() != null) {
            role.getPermissions().forEach(p -> permissionIds.add(p.getId()));
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("roleId", role.getId());
        data.put("permissionIds", permissionIds);
        return data;
    }

    /** PUT /api/admin/roles/{id}/permissions —— 分配角色权限 */
    @Transactional
    public void assignRolePermissions(Long id, Map<String, Object> body) {
        Role role = roleRepository.findById(id)
                .orElseThrow(() -> new BizException(NOT_FOUND_CODE, "角色不存在"));
        Object raw = body == null ? null : body.get("permissionIds");
        Set<Permission> permissions = new HashSet<>();
        if (raw instanceof List<?> permissionIds) {
            for (Object item : permissionIds) {
                Long permissionId = toLong(item);
                if (permissionId != null) {
                    permissionRepository.findById(permissionId).ifPresent(permissions::add);
                }
            }
        }
        role.setPermissions(permissions);
        roleRepository.save(role);
    }

    /** GET /api/admin/permissions —— 权限列表 */
    public List<Map<String, Object>> listPermissions() {
        return permissionRepository.findAll().stream().map(this::permissionToMap).toList();
    }

    private Long toLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value == null) {
            return null;
        }
        try {
            return Long.parseLong(value.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Map<String, Object> roleToMap(Role role) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", role.getId());
        map.put("roleCode", role.getRoleCode());
        map.put("roleName", role.getRoleName());
        map.put("description", role.getDescription());
        return map;
    }

    private Map<String, Object> permissionToMap(Permission permission) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", permission.getId());
        map.put("permCode", permission.getPermCode());
        map.put("permName", permission.getPermName());
        map.put("description", permission.getDescription());
        return map;
    }
}