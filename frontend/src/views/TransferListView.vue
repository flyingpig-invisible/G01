<template>
  <div>
    <PageHeader title="转接待办" subtitle="患者指定你接诊的问答，点击进入可查看完整会话上下文并作答">
      <button class="btn" @click="load">刷新</button>
    </PageHeader>

    <AccessDenied v-if="error && error.code === 2003" :error="error" @retry="load" />
    <div v-else-if="error" class="card empty">
      加载失败：{{ error.message }}
      <div style="margin-top: 10px"><button class="btn btn--sm" @click="load">重试</button></div>
    </div>

    <div v-else-if="loading" class="card empty">加载中...</div>

    <div v-else-if="records.length === 0" class="card empty">
      暂无待办。患者从「智能问答」里点「点此转人工」并选择你之后，会出现在这里。
    </div>

    <div v-else class="list">
      <div v-for="t in records" :key="t.id" class="card transfer-card">
        <div class="row-between" style="margin-bottom: 8px">
          <div class="row" style="gap: 8px">
            <span class="tag tag--gray">{{ t.diseaseName }}</span>
            <span class="muted" style="font-size: 12px">{{ t.patientName }} · {{ t.createdAt }}</span>
          </div>
          <StatusTag :status="t.status" />
        </div>
        <div class="question">{{ t.question }}</div>
        <div class="row-between" style="margin-top: 12px">
          <span class="muted" style="font-size: 12px">
            单据号 {{ t.ticketNo }}<template v-if="t.doctorDepartment"> · {{ t.doctorDepartment }}</template>
          </span>
          <router-link class="btn btn--primary btn--sm" :to="`/transfers/${t.id}`">查看上下文并作答</router-link>
        </div>
      </div>

      <div class="pager">
        <button class="btn btn--sm" :disabled="pageNum <= 1" @click="go(pageNum - 1)">上一页</button>
        <span class="muted" style="font-size: 12px">第 {{ pageNum }} 页 · 共 {{ total }} 条</span>
        <button class="btn btn--sm" :disabled="pageNum * pageSize >= total" @click="go(pageNum + 1)">下一页</button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ticketApi } from '../api'
import PageHeader from '../components/PageHeader.vue'
import StatusTag from '../components/StatusTag.vue'
import AccessDenied from '../components/AccessDenied.vue'

const records = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const loading = ref(true)
const error = ref(null)

async function load() {
  loading.value = true
  error.value = null
  try {
    const page = await ticketApi.transfers({ pageNum: pageNum.value, pageSize: pageSize.value })
    records.value = page.records || []
    total.value = page.total || 0
  } catch (e) {
    records.value = []
    total.value = 0
    error.value = e
  } finally {
    loading.value = false
  }
}

function go(n) {
  pageNum.value = n
  load()
}

onMounted(load)
</script>

<style scoped>
.list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.transfer-card .question {
  font-size: 15px;
  font-weight: 500;
  line-height: 1.7;
}

.pager {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 12px;
  padding: 8px 0;
}
</style>
