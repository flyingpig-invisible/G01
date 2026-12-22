import { defineStore } from 'pinia'
import { chatApi } from '../api'

/**
 * 会话状态：会话列表、当前会话、消息缓存
 * 切换栏目不会丢失，刷新页面后从后端重新加载
 */
export const useChatStore = defineStore('chat', {
  state: () => ({
    sessions: [],
    currentId: null,
    messages: {},
    pending: null,
    loading: false,
    sending: false,
    provider: 'AI'
  }),
  getters: {
    currentMessages: (state) => {
      if (state.currentId) return state.messages[state.currentId] || []
      return state.pending ? [state.pending] : []
    },
    currentSession: (state) => state.sessions.find((s) => s.id === state.currentId) || null
  },
  actions: {
    async loadSessions() {
      this.sessions = await chatApi.sessions()
      return this.sessions
    },
    async openSession(id) {
      this.currentId = id
      if (!this.messages[id]) {
        this.messages[id] = await chatApi.messages(id)
      }
      return this.messages[id]
    },
    newSession() {
      this.currentId = null
      this.pending = null
    },
    async ask(question, diseaseId) {
      // 先把用户提问放进消息列表，等待 AI 回复期间也能看到自己发的内容
      const pendingUser = {
        id: `local-${Date.now()}`,
        role: 'USER',
        content: question,
        createdAt: new Date().toISOString(),
        local: true
      }
      const targetId = this.currentId
      if (targetId) {
        if (!this.messages[targetId]) this.messages[targetId] = []
        this.messages[targetId].push(pendingUser)
      } else {
        this.pending = pendingUser
      }
      this.sending = true
      try {
        const data = await chatApi.ask({
          sessionId: targetId,
          diseaseId,
          question
        }, this.provider)
        const id = data.sessionId
        if (!this.messages[id]) {
          this.messages[id] = []
        }
        // 用后端返回的真实消息替换本地占位（新会话的占位不在 messages 缓存里）
        const list = this.messages[id]
        const localIndex = list.findIndex((m) => m.local)
        if (localIndex >= 0) {
          list.splice(localIndex, 1, data.userMessage)
        } else {
          list.push(data.userMessage)
        }
        list.push(data.answerMessage)
        this.pending = null
        this.currentId = id
        const existing = this.sessions.find((s) => s.id === id)
        if (existing) {
          existing.title = data.sessionTitle
          existing.messageCount = (existing.messageCount || 0) + 2
        } else {
          this.sessions.unshift({
            id,
            title: data.sessionTitle,
            messageCount: 2,
            lastTime: new Date().toISOString()
          })
        }
        return data
      } catch (e) {
        // 请求失败时撤回本地占位消息
        if (targetId) {
          const list = this.messages[targetId]
          const localIndex = list ? list.findIndex((m) => m.local) : -1
          if (localIndex >= 0) list.splice(localIndex, 1)
        } else if (this.pending && this.pending.local) {
          this.pending = null
        }
        throw e
      } finally {
        this.sending = false
      }
    },
    async rename(id, title) {
      await chatApi.rename(id, title)
      const s = this.sessions.find((x) => x.id === id)
      if (s) s.title = title
      if (this.messages[id]) {
        this.messages[id].forEach((m) => { m.sessionTitle = title })
      }
    },
    async remove(id) {
      await chatApi.remove(id)
      this.sessions = this.sessions.filter((s) => s.id !== id)
      delete this.messages[id]
      if (this.currentId === id) {
        this.currentId = this.sessions.length ? this.sessions[0].id : null
        if (this.currentId) await this.openSession(this.currentId)
      }
    },
    async refreshCurrent() {
      if (this.currentId) {
        this.messages[this.currentId] = await chatApi.messages(this.currentId)
      }
    }
  }
})