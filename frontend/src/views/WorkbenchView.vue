<template>
  <div>
    <div class="welcome card">
      <div>
        <h2>你好，{{ userStore.displayName }}</h2>
        <p class="muted" style="margin: 6px 0 0">
          当前身份：{{ roleLabel }}。{{ greet }}
        </p>
      </div>
      <button v-if="userStore.isPatient" class="btn btn--primary" @click="$router.push('/chat')">立即提问</button>
      <button v-else-if="userStore.isDoctor" class="btn btn--primary" @click="$router.push('/documents/upload')">上传资料</button>
      <button v-else class="btn btn--primary" @click="$router.push('/stats')">查看统计</button>
    </div>

    <div
      v-if="!userStore.isPatient && pendingCount !== null"
      class="card pending-tip"
      @click="$router.push('/transfers')"
    >
      <div>
        <strong>转接待办 {{ pendingCount }} 条</strong>
        <p class="muted" style="margin: 4px 0 0; font-size: 13px">
          患者指定接诊、尚未作答的问答，点此进入作答
        </p>
      </div>
      <span class="btn btn--sm btn--primary">去处理 →</span>
    </div>

    <div v-if="stats" class="stat-cards" style="margin-top: 16px">
      <div class="stat-card">
        <div class="label">问答总量</div>
        <div class="value">{{ stats.totalTickets }}</div>
      </div>
      <div class="stat-card">
        <div class="label">命中率</div>
        <div class="value">{{ stats.hitRate }}%</div>
      </div>
      <div class="stat-card">
        <div class="label">拒答率</div>
        <div class="value">{{ stats.refuseRate }}%</div>
      </div>
      <div class="stat-card">
        <div class="label">已发布资料</div>
        <div class="value">{{ stats.publishedDocuments }}</div>
      </div>
    </div>

    <div class="grid-2" style="margin-top: 16px">
      <div class="card">
        <div class="row-between" style="margin-bottom: 12px">
          <h3>最近问答</h3>
          <router-link to="/tickets">全部 →</router-link>
        </div>
        <div v-if="tickets.length === 0" class="empty">暂无问答记录</div>
        <div v-for="t in tickets" :key="t.id" class="quick-item" @click="$router.push(`/tickets/${t.id}`)">
          <div class="quick-main">
            <div class="quick-title">{{ t.question }}</div>
            <div class="muted" style="font-size: 12px">
              {{ t.diseaseName }} · {{ t.createdAt }}
            </div>
          </div>
          <StatusTag :status="t.status" />
        </div>
      </div>

      <div class="card">
        <div class="row-between" style="margin-bottom: 12px">
          <h3>疾病分类</h3>
          <router-link to="/documents">资料库 →</router-link>
        </div>
        <div class="disease-grid">
          <div v-for="d in diseases" :key="d.id" class="disease-card">
            <div class="disease-name">{{ d.diseaseName }}</div>
            <div class="muted" style="font-size: 12px">{{ d.publishedCount }} 篇已发布资料</div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useUserStore } from '../store/user'
import { ticketApi, diseaseApi } from '../api'
import { statApi } from '../api'
import StatusTag from '../components/StatusTag.vue'

const userStore = useUserStore()
const tickets = ref([])
const diseases = ref([])
const stats = ref(null)
const pendingCount = ref(null)

const roleLabel = computed(() => {
  const map = { ADMIN: '管理员', DOCTOR: '医护', PATIENT: '患者' }
  return map[userStore.roleCode] || '访客'
})

const greet = computed(() => {
  if (userStore.isPatient) return '可以随时向知识库提问，答案会标注资料出处。'
  if (userStore.isDoctor) return '可以上传慢性病科普资料，提交后由管理员审核发布。'
  return '可以审核资料、管理分类并查看命中率与拒答率。'
})

onMounted(async () => {
  try {
    const [page, dList] = await Promise.all([
      ticketApi.page({ pageNum: 1, pageSize: 5 }),
      diseaseApi.list()
    ])
    tickets.value = page.records || []
    diseases.value = (dList || []).slice(0, 8)
    if (!userStore.isPatient) {
      stats.value = await statApi.overview()
      const pending = await ticketApi.transfers({ pageNum: 1, pageSize: 1 })
      pendingCount.value = pending.total || 0
    }
  } catch (e) {
    // 拦截器已提示
  }
})
</script>

<style scoped>
.welcome {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.pending-tip {
  margin-top: 16px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  border-left: 3px solid var(--primary);
  cursor: pointer;
}

.quick-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 0;
  border-bottom: 1px solid var(--border);
  cursor: pointer;
}

.quick-item:last-child {
  border-bottom: none;
}

.quick-item:hover .quick-title {
  color: var(--primary);
}

.quick-main {
  min-width: 0;
}

.quick-title {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  max-width: 420px;
}

.disease-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(150px, 1fr));
  gap: 10px;
}

.disease-card {
  border: 1px solid var(--border);
  border-radius: 8px;
  padding: 12px;
  background: #fcfdfd;
}

.disease-name {
  font-weight: 500;
  margin-bottom: 4px;
}
</style>