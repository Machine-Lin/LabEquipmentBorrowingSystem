import request from '@/utils/request'

// M10/M11 系统管理与管理员后台（接口 #62~#65）
export const getConfigs = () => request.get('/admin/configs')
export const updateConfigs = (configs) => request.put('/admin/configs', { configs })
export const getLogPage = (params) => request.get('/admin/logs', { params })
export const getDashboard = () => request.get('/admin/dashboard')