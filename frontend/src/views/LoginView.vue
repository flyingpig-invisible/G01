<template>
  <div class="login-page">
    <div class="login-hero">
      <div class="hero-inner">
        <div class="hero-badge">G01 · 课程设计</div>
        <h1>智能知识库问答平台</h1>
        <p class="hero-desc">
          面向高血压、糖尿病等慢性病的内部知识库。医护上传科普资料，管理员审核发布，
          患者提问后由 AI 基于已发布资料检索作答，并提供来源追溯与人工兜底。
        </p>
        <ul class="hero-points">
          <li>文档审核发布全流程可追溯</li>
          <li>答案附带资料出处，可核对</li>
          <li>检索无依据时自动拒答并转人工</li>
          <li>命中率、拒答率按疾病分类统计</li>
        </ul>
      </div>
    </div>

    <div class="login-panel">
      <div class="login-card">
        <h2>{{ mode === 'login' ? '登录' : '注册' }}</h2>
        <p class="muted" style="margin: 4px 0 20px">
          {{ mode === 'login' ? '请输入账号密码进入平台' : '注册后即可使用问答功能' }}
        </p>

        <form v-if="mode === 'login'" @submit.prevent="handleLogin">
          <div class="field">
            <label class="field-label">用户名</label>
            <input v-model.trim="loginForm.username" class="input" placeholder="如 patient01" autocomplete="username" />
          </div>
          <div class="field">
            <label class="field-label">密码</label>
            <input v-model="loginForm.password" type="password" class="input" placeholder="请输入密码" autocomplete="current-password" />
          </div>
          <button class="btn btn--primary" style="width: 100%" type="submit" :disabled="loading">
            {{ loading ? '登录中...' : '登 录' }}
          </button>
        </form>

        <form v-else @submit.prevent="handleRegister">
          <div class="field">
            <label class="field-label">用户名<span class="required">*</span></label>
            <input v-model.trim="registerForm.username" class="input" placeholder="4-32 位字符" />
          </div>
          <div class="field">
            <label class="field-label">密码<span class="required">*</span></label>
            <input v-model="registerForm.password" type="password" class="input" placeholder="6-32 位字符" />
          </div>
          <div class="field">
            <label class="field-label">姓名<span class="required">*</span></label>
            <input v-model.trim="registerForm.realName" class="input" placeholder="真实姓名" />
          </div>
          <div class="field">
            <label class="field-label">手机号</label>
            <input v-model.trim="registerForm.phone" class="input" placeholder="可选" />
          </div>
          <div class="field">
            <label class="field-label">注册身份</label>
            <select v-model="registerForm.roleCode" class="select">
              <option value="PATIENT">患者</option>
              <option value="DOCTOR">医护</option>
            </select>
          </div>
          <div v-if="registerForm.roleCode === 'DOCTOR'" class="field">
            <label class="field-label">科室<span class="required">*</span></label>
            <input
              v-model.trim="registerForm.department"
              class="input"
              list="dept-options"
              placeholder="选择或填写科室，如 心血管内科"
            />
            <datalist id="dept-options">
              <option v-for="d in departments" :key="d" :value="d" />
            </datalist>
            <div class="muted" style="font-size: 12px; margin-top: 6px">
              患者转人工时按科室筛选医生，请如实填写
            </div>
          </div>
          <button class="btn btn--primary" style="width: 100%" type="submit" :disabled="loading">
            {{ loading ? '提交中...' : '注 册' }}
          </button>
        </form>

        <div style="text-align: center; margin-top: 14px">
          <button class="btn btn--link" @click="toggleMode">
            {{ mode === 'login' ? '没有账号？去注册' : '已有账号？去登录' }}
          </button>
        </div>

        <div v-if="mode === 'login'" class="demo-accounts">
          <div class="muted" style="font-size: 12px; margin-bottom: 6px">演示账号（密码均为 123456）</div>
          <div class="demo-list">
            <button class="demo-chip" @click="fill('admin')">admin / 管理员</button>
            <button class="demo-chip" @click="fill('doctor01')">doctor01 / 医护</button>
            <button class="demo-chip" @click="fill('patient01')">patient01 / 患者</button>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '../store/user'
import { authApi } from '../api'
import { ElMessage } from '../api/toast'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

const mode = ref('login')
const loading = ref(false)
const loginForm = reactive({ username: '', password: '' })
const registerForm = reactive({
  username: '',
  password: '',
  realName: '',
  phone: '',
  roleCode: 'PATIENT',
  department: ''
})

// 可选科室：内置常见慢病科室 + 库中已有科室（注册页不依赖后端，避免空库无法注册）
const baseDepartments = ['心血管内科', '内分泌科', '呼吸内科', '消化内科', '肾内科', '神经内科', '全科医学']
const departments = ref([...baseDepartments])

function toggleMode() {
  mode.value = mode.value === 'login' ? 'register' : 'login'
}

function fill(username) {
  loginForm.username = username
  loginForm.password = '123456'
}

async function handleLogin() {
  if (!loginForm.username || !loginForm.password) {
    ElMessage.error('请输入用户名和密码')
    return
  }
  loading.value = true
  try {
    await userStore.login({ username: loginForm.username, password: loginForm.password })
    ElMessage.success('登录成功')
    router.push(route.query.redirect || '/chat')
  } catch (e) {
    // 错误提示已由拦截器处理
  } finally {
    loading.value = false
  }
}

async function handleRegister() {
  if (!registerForm.username || !registerForm.password || !registerForm.realName) {
    ElMessage.error('请填写用户名、密码和姓名')
    return
  }
  if (registerForm.roleCode === 'DOCTOR' && !registerForm.department) {
    ElMessage.error('医生注册请先选择科室')
    return
  }
  loading.value = true
  try {
    const payload = { ...registerForm }
    if (payload.roleCode !== 'DOCTOR') {
      delete payload.department
    }
    await authApi.register(payload)
    ElMessage.success('注册成功，请登录')
    loginForm.username = registerForm.username
    loginForm.password = ''
    mode.value = 'login'
  } catch (e) {
    // 错误提示已由拦截器处理
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  display: grid;
  grid-template-columns: 1.1fr 1fr;
}

.login-hero {
  background: linear-gradient(150deg, #14332f 0%, #1f7a6d 60%, #2c9887 100%);
  color: #e8f4f1;
  display: flex;
  align-items: center;
  padding: 60px;
}

.hero-inner {
  max-width: 520px;
}

.hero-badge {
  display: inline-block;
  padding: 4px 12px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.14);
  font-size: 12px;
  margin-bottom: 20px;
}

.hero-inner h1 {
  font-size: 32px;
  line-height: 1.3;
  margin-bottom: 16px;
}

.hero-desc {
  color: #c4dbd6;
  line-height: 1.9;
  margin-bottom: 26px;
}

.hero-points {
  padding-left: 18px;
  color: #d8ebe7;
  line-height: 2.1;
  margin: 0;
}

.login-panel {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 40px 24px;
}

.login-card {
  width: 100%;
  max-width: 380px;
  background: #fff;
  border: 1px solid var(--border);
  border-radius: 14px;
  box-shadow: var(--shadow);
  padding: 32px;
}

.login-card h2 {
  font-size: 22px;
}

.demo-accounts {
  margin-top: 22px;
  padding-top: 18px;
  border-top: 1px dashed var(--border);
}

.demo-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.demo-chip {
  border: 1px solid var(--border);
  background: #fafbfc;
  border-radius: 999px;
  padding: 4px 12px;
  font-size: 12px;
  color: var(--muted);
  cursor: pointer;
}

.demo-chip:hover {
  border-color: var(--primary);
  color: var(--primary);
}

@media (max-width: 960px) {
  .login-page {
    grid-template-columns: 1fr;
  }

  .login-hero {
    display: none;
  }
}
</style>