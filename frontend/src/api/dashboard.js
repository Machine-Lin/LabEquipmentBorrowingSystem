import request from '@/utils/request'

// 用户端首页数据看板：近期借用人数曲线 / 热门设备榜 / 个人借阅日历
export const getPortalDashboard = () => request.get('/portal/dashboard')