import request from '@/utils/request'
import { genIdempotencyKey } from '@/utils/idempotency'

// M07 逾期管理与提醒（接口 #48~#51 / #61）
// 逾期汇总列表：/admin/overdue/list 返回 { id, realName, equipmentName, borrowedTime, expectReturnTime, overdueDays, remindCount, status }
export const getOverdueList = (params) => request.get('/admin/overdue/list', { params })

// 提醒/催还记录：/admin/overdue/reminders 返回 { id, borrowRecordId, remindType, remindUserId, remindTime, result }
export const getReminders = (params) => request.get('/admin/overdue/reminders', { params })

// 管理员手动催还：/admin/overdue/{recordId}/recall
export const manualRecall = (recordId, data) =>
  request.post(`/admin/overdue/${recordId}/recall`, data, {
    headers: { 'Idempotency-Key': genIdempotencyKey() }
  })

// 我的临期/逾期提醒：/portal/reminders
export const getMyReminders = () => request.get('/portal/reminders')