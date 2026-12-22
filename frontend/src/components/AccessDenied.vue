<template>
  <div class="card denied">
    <div class="denied-icon">⛔</div>
    <span class="denied-badge">越权访问已被后端拒绝</span>
    <h2>无权限访问</h2>
    <p class="denied-msg">{{ message }}</p>

    <div class="denied-meta">
      <div>
        <span>当前角色</span>
        <strong>{{ roleLabel }}</strong>
      </div>
      <div>
        <span>请求接口</span>
        <strong class="mono">{{ requestLine }}</strong>
      </div>
      <div>
        <span>响应结果</span>
        <strong>HTTP {{ httpStatus }} · 业务码 {{ code }}</strong>
      </div>
    </div>

    <p class="denied-hint">
      前端菜单与页面入口已对所有角色开放，但权限校验在后端：本次请求被后端权限校验拦截，返回业务码
      <strong>{{ code }}</strong>。
    </p>

    <div class="row" style="justify-content: center">
      <button class="btn btn--primary" @click="router.push('/workbench')">返回工作台</button>
      <button class="btn" @click="$emit('retry')">重新请求</button>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '../store/user'

const props = defineProps({
  error: { type: Object, required: true }
})
defineEmits(['retry'])

const router = useRouter()
const userStore = useUserStore()

const code = computed(() => (props.error && props.error.code != null ? props.error.code : 2003))
const message = computed(() => (props.error && (props.error.serverMessage || props.error.message)) || '无权限访问')
const httpStatus = computed(() => (props.error && props.error.httpStatus) || 200)
const requestLine = computed(() => {
  const method = (props.error && props.error.method) || ''
  const path = (props.error && props.error.requestPath) || ''
  return [method, path].filter(Boolean).join(' ') || '-'
})

const roleLabel = computed(() => {
  const map = { ADMIN: '管理员', DOCTOR: '医护', PATIENT: '患者' }
  return map[userStore.roleCode] || '未登录'
})
</script>

<style scoped>
.denied {
  max-width: 720px;
  margin: 24px auto;
  padding: 36px 32px;
  text-align: center;
}

.denied-icon {
  width: 64px;
  height: 64px;
  margin: 0 auto 12px;
  border-radius: 50%;
  background: #fdecea;
  color: #c0392b;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 30px;
}

.denied-badge {
  display: inline-block;
  padding: 4px 12px;
  border-radius: 999px;
  background: #fdecea;
  color: #a93226;
  font-size: 12px;
  font-weight: 600;
  margin-bottom: 10px;
}

.denied h2 {
  font-size: 22px;
  margin-bottom: 8px;
}

.denied-msg {
  color: var(--muted);
  margin: 0 0 18px;
}

.denied-meta {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(190px, 1fr));
  gap: 10px;
  text-align: left;
  margin-bottom: 16px;
}

.denied-meta > div {
  border: 1px solid var(--border);
  border-radius: 8px;
  padding: 10px 12px;
  background: #fafbfc;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.denied-meta span {
  color: var(--muted);
  font-size: 12px;
}

.denied-meta strong {
  font-size: 13px;
  word-break: break-all;
}

.mono {
  font-family: ui-monospace, Consolas, monospace;
  font-size: 12px;
}

.denied-hint {
  text-align: left;
  font-size: 13px;
  color: var(--muted);
  background: var(--primary-light);
  border-radius: 8px;
  padding: 10px 14px;
  margin: 0 0 20px;
}
</style>
