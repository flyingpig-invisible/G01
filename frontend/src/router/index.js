import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  { path: '/login', component: () => import('../views/LoginView.vue'), meta: { guest: true } },
  {
    path: '/',
    component: () => import('../layouts/MainLayout.vue'),
    redirect: '/chat',
    children: [
      { path: 'workbench', component: () => import('../views/WorkbenchView.vue'), meta: { title: '工作台' } },
      { path: 'chat', component: () => import('../views/ChatView.vue'), meta: { title: '智能问答' } },
      { path: 'ask', redirect: '/chat' },
      { path: 'tickets', component: () => import('../views/TicketListView.vue'), meta: { title: '我的问答' } },
      { path: 'tickets/:id', component: () => import('../views/TicketDetailView.vue'), meta: { title: '问答详情' } },
      { path: 'transfers', component: () => import('../views/TransferListView.vue'), meta: { title: '转接待办' } },
      { path: 'transfers/:id(\\d+)', component: () => import('../views/TransferAnswerView.vue'), meta: { title: '医生作答' } },
      { path: 'documents', component: () => import('../views/DocumentListView.vue'), meta: { title: '知识资料' } },
      { path: 'documents/upload', component: () => import('../views/DocumentUploadView.vue'), meta: { title: '上传资料' } },
      { path: 'documents/:id(\\d+)', component: () => import('../views/DocumentDetailView.vue'), meta: { title: '资料详情' } },
      { path: 'diseases', component: () => import('../views/DiseaseView.vue'), meta: { title: '疾病分类' } },
      { path: 'stats', component: () => import('../views/StatView.vue'), meta: { title: '数据分析' } },
      { path: 'users', component: () => import('../views/UserView.vue'), meta: { title: '用户管理' } }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/' }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to) => {
  const token = localStorage.getItem('kb_token')
  if (to.meta.guest) {
    return true
  }
  if (!token) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  // 前端不再按角色拦截路由：所有角色可进入页面，越权请求由后端返回 2003 并在页面显式提示
  return true
})

export default router