import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '@/router'

const service = axios.create({
  baseURL: '/api',
  timeout: 15000
})

// 请求拦截：注入 token
service.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('accessToken')
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  (error) => Promise.reject(error)
)

// 响应拦截：统一处理业务错误码
service.interceptors.response.use(
  (response) => {
    const res = response.data
    // 文件流（导出 Excel/CSV）直接返回
    if (response.config.responseType === 'blob') {
      return response
    }
    if (res && res.code === 0) {
      return res
    }
    if (res && res.code === 4010) {
      // 登录失效：清理并跳转登录页
      localStorage.removeItem('accessToken')
      localStorage.removeItem('userInfo')
      ElMessage.error(res.message || '未登录或凭证已过期')
      if (router.currentRoute.value.path !== '/login') {
        router.push('/login')
      }
      return Promise.reject(new Error(res.message))
    }
    ElMessage.error(res?.message || '请求失败')
    return Promise.reject(new Error(res?.message || '请求失败'))
  },
  (error) => {
    ElMessage.error(error.message || '网络异常，请稍后重试')
    return Promise.reject(error)
  }
)

export default service