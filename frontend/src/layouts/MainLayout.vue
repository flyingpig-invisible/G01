<template>
  <div class="layout">
    <aside class="sidebar" :class="{ 'sidebar--open': open }">
      <div class="brand">
        <div class="brand-logo">慢</div>
        <div>
          <div class="brand-title">慢性病知识问答</div>
          <div class="brand-sub">智能知识库平台</div>
        </div>
      </div>
      <nav class="nav">
        <router-link
          v-for="item in menus"
          :key="item.path"
          :to="item.path"
          class="nav-item"
          active-class="nav-item--active"
          @click="open = false"
        >
          <span class="nav-icon">{{ item.icon }}</span>
          <span>{{ item.label }}</span>
        </router-link>
      </nav>
      <div class="sidebar-footer muted">G01 课程设计</div>
    </aside>

    <div class="main">
      <header class="topbar">
        <button class="btn btn--sm menu-btn" @click="open = !open">菜单</button>
        <div class="crumb">{{ currentTitle }}</div>
        <div class="row">
          <span class="tag tag--green">{{ roleLabel }}</span>
          <span class="hide-sm">{{ userStore.displayName }}</span>
          <button class="btn btn--sm" @click="handleLogout">退出</button>
        </div>
      </header>
      <main class="content">
        <router-view />
      </main>
    </div>
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '../store/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const open = ref(false)

// 所有角色展示相同菜单：前端不再隐藏入口，越权访问由后端校验并报 2003
const menus = [
  { path: '/chat', label: '智能问答', icon: '✦' },
  { path: '/workbench', label: '工作台', icon: '◆' },
  { path: '/tickets', label: '问答记录', icon: '☰' },
  { path: '/transfers', label: '转接待办', icon: '✚' },
  { path: '/documents', label: '知识资料', icon: '▤' },
  { path: '/documents/upload', label: '上传资料', icon: '＋' },
  { path: '/diseases', label: '疾病分类', icon: '◈' },
  { path: '/stats', label: '数据分析', icon: '▦' },
  { path: '/users', label: '用户管理', icon: '☺' }
]

const roleLabel = computed(() => {
  const map = { ADMIN: '管理员', DOCTOR: '医护', PATIENT: '患者' }
  return map[userStore.roleCode] || '访客'
})

const currentTitle = computed(() => route.meta.title || '工作台')

function handleLogout() {
  userStore.logout()
  router.push('/login')
}
</script>

<style scoped>
.layout {
  display: flex;
  min-height: 100vh;
}

.sidebar {
  width: 232px;
  flex: 0 0 232px;
  background: #14332f;
  color: #d7e6e2;
  display: flex;
  flex-direction: column;
  padding: 18px 14px;
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 6px 6px 18px;
}

.brand-logo {
  width: 36px;
  height: 36px;
  border-radius: 9px;
  background: #1f7a6d;
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 700;
  color: #fff;
}

.brand-title {
  font-weight: 600;
  color: #fff;
  font-size: 14px;
}

.brand-sub {
  font-size: 12px;
  color: #8fa8a3;
}

.nav {
  display: flex;
  flex-direction: column;
  gap: 2px;
  flex: 1;
}

.nav-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 9px 12px;
  border-radius: 8px;
  color: #c6d8d4;
  font-size: 14px;
}

.nav-item:hover {
  background: rgba(255, 255, 255, 0.06);
  color: #fff;
}

.nav-item--active {
  background: #1f7a6d;
  color: #fff;
}

.nav-icon {
  width: 16px;
  text-align: center;
  opacity: 0.9;
}

.sidebar-footer {
  font-size: 12px;
  padding: 12px 6px 0;
  color: #6f8c87;
}

.main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}

.topbar {
  height: 58px;
  background: #fff;
  border-bottom: 1px solid var(--border);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 22px;
  gap: 12px;
}

.crumb {
  font-weight: 500;
  flex: 1;
}

.menu-btn {
  display: none;
}

.content {
  padding: 22px;
  flex: 1;
}

@media (max-width: 900px) {
  .sidebar {
    position: fixed;
    z-index: 20;
    height: 100vh;
    transform: translateX(-100%);
    transition: transform 0.2s ease;
  }

  .sidebar--open {
    transform: translateX(0);
  }

  .menu-btn {
    display: inline-flex;
  }
}
</style>