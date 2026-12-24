import request from '@/utils/request'
import { genIdempotencyKey } from '@/utils/idempotency'

// M04/M05 借用申请与审批（接口 #33~#41）
export const createApplication = (data) =>
  request.post('/portal/applications', data, {
    headers: { 'Idempotency-Key': genIdempotencyKey() }
  })

export const updateApplication = (id, data) => request.put(`/portal/applications/${id}`, data)
// 提交可能同步触发 AI 自动审批（含大模型调用），放宽超时时间
export const submitApplication = (id) =>
  request.post(`/portal/applications/${id}/submit`, null, { timeout: 60000 })
export const cancelApplication = (id) => request.post(`/portal/applications/${id}/cancel`)

export const getMyApplications = (params) => request.get('/portal/applications', { params })
export const getMyApplicationDetail = (id) => request.get(`/portal/applications/${id}`)

export const getAdminApplications = (params) => request.get('/admin/applications', { params })
export const approveApplication = (id, data) =>
  request.post(`/admin/applications/${id}/approve`, data, {
    headers: { 'Idempotency-Key': genIdempotencyKey() }
  })
export const rejectApplication = (id, data) =>
  request.post(`/admin/applications/${id}/reject`, data, {
    headers: { 'Idempotency-Key': genIdempotencyKey() }
  })

export const getAiSuggestion = (id) =>
  request.post(`/admin/applications/${id}/ai-suggestion`, null, { timeout: 60000 })

export const getAiOpinion = (id) =>
  request.post(`/admin/applications/${id}/ai-opinion`, null, { timeout: 60000 })

export const certifyAiApproval = (id, data) =>
  request.post(`/admin/applications/${id}/certify`, data)