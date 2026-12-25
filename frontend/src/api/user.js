import request from '@/utils/request'

// M01 用户与权限管理（接口 #7~#18）
export const getUserPage = (params) => request.get('/admin/users', { params })
export const createUser = (data) => request.post('/admin/users', data)
export const updateUser = (id, data) => request.put(`/admin/users/${id}`, data)
export const updateUserStatus = (id, status) => request.put(`/admin/users/${id}/status`, { status })
export const assignUserRoles = (id, roleIds) => request.put(`/admin/users/${id}/roles`, { roleIds })
export const getUserCredit = (id) => request.get(`/admin/users/${id}/credit`)

export const getRoleList = () => request.get('/admin/roles')
export const createRole = (data) => request.post('/admin/roles', data)
export const updateRole = (id, data) => request.put(`/admin/roles/${id}`, data)
export const deleteRole = (id) => request.delete(`/admin/roles/${id}`)
export const getRolePermissions = (id) => request.get(`/admin/roles/${id}/permissions`)
export const assignRolePermissions = (id, permissionIds) =>
  request.put(`/admin/roles/${id}/permissions`, { permissionIds })

export const getPermissionList = () => request.get('/admin/permissions')