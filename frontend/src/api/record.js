import request from '@/utils/request'
import { genIdempotencyKey } from '@/utils/idempotency'

// M05/M06 借用记录与归还（接口 #42~#47）
export const getMyRecords = (params) => request.get('/portal/records', { params })
export const getMyRecordDetail = (id) => request.get(`/portal/records/${id}`)
export const registerReturn = (id, data) =>
  request.post(`/portal/records/${id}/return`, data, {
    headers: { 'Idempotency-Key': genIdempotencyKey() }
  })

export const getAdminRecords = (params) => request.get('/admin/records', { params })
export const verifyReturn = (id, data) =>
  request.post(`/admin/records/${id}/verify`, data, {
    headers: { 'Idempotency-Key': genIdempotencyKey() }
  })
export const abnormalReturn = (id, data) =>
  request.post(`/admin/records/${id}/abnormal`, data, {
    headers: { 'Idempotency-Key': genIdempotencyKey() }
  })