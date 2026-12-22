import { defineStore } from 'pinia'
import { authApi } from '../api'

export const useUserStore = defineStore('user', {
  state: () => ({
    token: localStorage.getItem('kb_token') || '',
    user: JSON.parse(localStorage.getItem('kb_user') || 'null')
  }),
  getters: {
    isLogin: (state) => !!state.token,
    roleCode: (state) => (state.user ? state.user.roleCode : ''),
    isAdmin: (state) => state.user && state.user.roleCode === 'ADMIN',
    isDoctor: (state) => state.user && state.user.roleCode === 'DOCTOR',
    isPatient: (state) => state.user && state.user.roleCode === 'PATIENT',
    userId: (state) => (state.user ? (state.user.userId ?? state.user.id ?? null) : null),
    displayName: (state) => (state.user ? state.user.realName : '')
  },
  actions: {
    async login(payload) {
      const data = await authApi.login(payload)
      this.token = data.token
      this.user = {
        userId: data.userId,
        username: data.username,
        realName: data.realName,
        roleCode: data.roleCode
      }
      localStorage.setItem('kb_token', this.token)
      localStorage.setItem('kb_user', JSON.stringify(this.user))
    },
    async loadMe() {
      const data = await authApi.me()
      this.user = data
      localStorage.setItem('kb_user', JSON.stringify(data))
    },
    logout() {
      this.token = ''
      this.user = null
      localStorage.removeItem('kb_token')
      localStorage.removeItem('kb_user')
    }
  }
})