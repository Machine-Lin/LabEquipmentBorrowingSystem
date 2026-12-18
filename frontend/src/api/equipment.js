import request from '@/utils/request'

// M02/M03 设备台账与状态（接口 #19~#32）
export const getCategoryTree = () => request.get('/portal/categories')
export const createCategory = (data) => request.post('/admin/categories', data)
export const updateCategory = (id, data) => request.put(`/admin/categories/${id}`, data)
export const deleteCategory = (id) => request.delete(`/admin/categories/${id}`)

export const getEquipmentPage = (params) => request.get('/portal/equipment', { params })
export const getEquipmentDetail = (id) => request.get(`/portal/equipment/${id}`)
export const createEquipment = (data) => request.post('/admin/equipment', data)
export const updateEquipment = (id, data) => request.put(`/admin/equipment/${id}`, data)
export const deleteEquipment = (id, type) =>
  request.delete(`/admin/equipment/${id}`, { params: { type } })
export const importEquipment = (items) => request.post('/admin/equipment/import', { items })
export const exportEquipment = (params) =>
  request.get('/admin/equipment/export', { params, responseType: 'blob' })
export const getEquipmentStatusBoard = () => request.get('/admin/equipment/status')

export const createRepair = (data) => request.post('/admin/repairs', data)
export const finishRepair = (id, data) => request.put(`/admin/repairs/${id}`, data)