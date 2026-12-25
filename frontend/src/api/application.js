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
// 急用借用申请：AI 归还核验可能调用大模型，放宽超时时间
export const urgentApply = (data) =>
  request.post('/portal/applications/urgent', data, {
    headers: { 'Idempotency-Key': genIdempotencyKey() },
    timeout: 60000
  })

export const getMyApplications = (params) => request.get('/portal/applications', { params })
export const getMyApplicationDetail = (id) => request.get(`/portal/applications/${id}`)
// 借用规则（最长借用天数等），用于前端日期高亮与超时提示
export const getBorrowRule = () => request.get('/portal/applications/borrow-rule')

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