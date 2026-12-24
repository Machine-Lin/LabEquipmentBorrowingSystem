// 状态枚举与标签映射（对齐数据库设计文档第 6 章）

// 设备状态：IN_STOCK在库 BORROWED借出 RETURN_VERIFY_PENDING归还待验核 REPAIRING维修中 MAINTENANCE维护中 SCRAPPED报废
export const EQUIPMENT_STATUS = {
  IN_STOCK: { label: '在库', type: 'success' },
  BORROWED: { label: '借出', type: 'warning' },
  RETURN_VERIFY_PENDING: { label: '归还待验核', type: 'primary' },
  REPAIRING: { label: '维修中', type: 'danger' },
  MAINTENANCE: { label: '维护中', type: 'info' },
  SCRAPPED: { label: '报废', type: 'danger' }
}

// 申请单状态：DRAFT草稿 PENDING待审批 APPROVED已通过 REJECTED已驳回 CANCELLED已取消
export const APPLICATION_STATUS = {
  DRAFT: { label: '草稿', type: 'info' },
  PENDING: { label: '待审批', type: 'warning' },
  APPROVED: { label: '已通过', type: 'success' },
  REJECTED: { label: '已驳回', type: 'danger' },
  CANCELLED: { label: '已取消', type: 'info' }
}

// 借用记录状态：BORROWING借用中 RETURN_VERIFY_PENDING归还待验核 RETURNED已归还 ABNORMAL异常
export const RECORD_STATUS = {
  BORROWING: { label: '借用中', type: 'primary' },
  RETURN_VERIFY_PENDING: { label: '归还待验核', type: 'warning' },
  RETURNED: { label: '已归还', type: 'success' },
  ABNORMAL: { label: '异常', type: 'danger' }
}

// 消息类型（对齐后端 MessageType.java）
export const MESSAGE_TYPE = {
  APPROVE_RESULT: { label: '审批结果', type: 'primary' },
  RETURN_NOTICE: { label: '归还通知', type: 'success' },
  OVERDUE_REMIND: { label: '逾期提醒', type: 'danger' },
  REMIND: { label: '临期提醒', type: 'warning' },
  RECALL: { label: '催还通知', type: 'info' }
}

// 操作日志类型（对齐后端 OperationType.java）
export const OPERATION_TYPE = {
  LOGIN: '登录',
  LOGOUT: '退出',
  APPROVE: '审批通过',
  REJECT: '审批驳回',
  SUBMIT: '提交申请',
  CANCEL: '取消申请',
  RETURN: '归还',
  VERIFY: '归还验核',
  REPAIR_REPORT: '报修登记',
  REPAIR_FINISH: '维修完成',
  SCRAP: '报废',
  EQUIPMENT_EDIT: '设备编辑',
  AI_APPROVE: 'AI 自动审批',
  AI_APPROVE_CERTIFY: 'AI 审批认定'
}

export function statusLabel(map, key) {
  const item = map[key]
  return item ? item.label : (key || '-')
}

export function statusType(map, key) {
  const item = map[key]
  return item ? item.type : 'info'
}

// 状态语义色（对齐瑞士极简主题，保证图表圆环与图例颜色一致）
export const STATUS_TYPE_COLOR = {
  primary: '#34775b',
  success: '#34775b',
  warning: '#95651d',
  danger: '#d83b4b',
  info: '#777f7b'
}

export function statusColor(map, key) {
  const item = map[key]
  return (item && STATUS_TYPE_COLOR[item.type]) || '#777f7b'
}