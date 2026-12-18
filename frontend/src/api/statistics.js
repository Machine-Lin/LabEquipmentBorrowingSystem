import request from '@/utils/request'

// M08 统计报表（接口 #52~#57）
export const getStatisticsSummary = () => request.get('/admin/statistics/summary')
export const getUsageStatistics = (params) => request.get('/admin/statistics/usage', { params })
export const getBorrowFrequency = (params) =>
  request.get('/admin/statistics/borrow-frequency', { params })
export const getOverdueStatistics = (params) => request.get('/admin/statistics/overdue', { params })
export const getEquipmentStatusStatistics = () => request.get('/admin/statistics/equipment-status')
export const exportStatistics = (params) =>
  request.get('/admin/statistics/export', { params, responseType: 'blob' })