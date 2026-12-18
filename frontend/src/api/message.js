import request from '@/utils/request'

// M09 通知消息（接口 #58~#61）
export const getMessages = (params) => request.get('/portal/messages', { params })
export const getUnreadCount = () => request.get('/portal/messages/unread-count')
export const markMessageRead = (id) => request.put(`/portal/messages/${id}/read`)
export const markAllRead = () => request.put('/portal/messages/read-all')