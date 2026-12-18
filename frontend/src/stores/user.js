import { defineStore } from 'pinia'
import { login as loginApi, logout as logoutApi, me as meApi } from '@/api/auth'

export const useUserStore = defineStore('user', {
  state: () => ({
    token: localStorage.getItem('accessToken') || '',
    userInfo: JSON.parse(localStorage.getItem('userInfo') || 'null')
  }),

  getters: {
    isLoggedIn: (state) => !!state.token,
    roles: (state) => (state.userInfo && state.userInfo.roles) || [],
    isAdmin: (state) => ((state.userInfo && state.userInfo.roles) || []).includes('ADMIN'),
    isUser: (state) => ((state.userInfo && state.userInfo.roles) || []).includes('USER'),
    realName: (state) => (state.userInfo && state.userInfo.realName) || ''
  },

  actions: {
    setAuth(token, user) {
      this.token = token
      this.userInfo = user
      localStorage.setItem('accessToken', token)
      localStorage.setItem('userInfo', JSON.stringify(user))
    },

    async login(loginNo, password) {
      const res = await loginApi({ loginNo, password })
      this.setAuth(res.data.accessToken, res.data.user)
      return res.data
    },

    async fetchMe() {
      const res = await meApi()
      this.userInfo = res.data
      localStorage.setItem('userInfo', JSON.stringify(res.data))
      return res.data
    },

    async logout() {
      try {
        await logoutApi()
      } catch (e) {
        // 忽略登出接口异常
      } finally {
        this.token = ''
        this.userInfo = null
        localStorage.removeItem('accessToken')
        localStorage.removeItem('userInfo')
      }
    }
  }
})