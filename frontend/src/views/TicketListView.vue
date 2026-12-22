<template>
  <div>
    <PageHeader title="问答记录" :subtitle="userStore.isPatient ? '这里只显示你自己提交的问答' : '所有提问都会生成单据，并按是否检索到依据标记'" />

    <div class="card">
      <div class="filter-bar">
        <select v-model="query.status" class="select" style="max-width: 160px" @change="load(1)">
          <option value="">全部状态</option>
          <option v-for="s in statusOptions" :key="s.value" :value="s.value">{{ s.label }}</option>
        </select>
        <select v-model="query.diseaseId" class="select" style="max-width: 180px" @change="load(1)">
          <option :value="null">全部疾病</option>
          <option v-for="d in diseases" :key="d.id" :value="d.id">{{ d.diseaseName }}</option>
        </select>
        <input v-model.trim="query.keyword" class="input" style="max-width: 240px" placeholder="搜索问题关键字" @keyup.enter="load(1)" />
        <button class="btn" @click="load(1)">查询</button>
        <button class="btn" @click="reset">重置</button>
      </div>

      <table class="table" style="margin-top: 14px">
        <thead>
          <tr>
            <th>单据号</th>
            <th class="hide-sm">提问人</th>
            <th>疾病</th>
            <th>问题</th>
            <th>依据</th>
            <th>状态</th>
            <th class="hide-sm">提交时间</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="t in records" :key="t.id">
            <td class="mono">{{ t.ticketNo }}</td>
            <td class="hide-sm">{{ t.patientName }}</td>
            <td>{{ t.diseaseName }}</td>
            <td class="question-cell">{{ t.question }}</td>
            <td><EvidenceFlag :flag="t.evidenceFlag" :source="t.answerSource" /></td>
            <td><StatusTag :status="t.status" /></td>
            <td class="hide-sm muted">{{ t.createdAt }}</td>
            <td><router-link :to="`/tickets/${t.id}`">详情</router-link></td>
          </tr>
        </tbody>
      </table>

      <div v-if="records.length === 0" class="empty">没有符合条件的问答</div>

      <div class="pager">
        <span>共 {{ total }} 条</span>
        <button class="btn btn--sm" :disabled="pageNum <= 1" @click="load(pageNum - 1)">上一页</button>
        <span>{{ pageNum }} / {{ totalPages }}</span>
        <button class="btn btn--sm" :disabled="pageNum >= totalPages" @click="load(pageNum + 1)">下一页</button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { diseaseApi, ticketApi } from '../api'
import { useUserStore } from '../store/user'
import PageHeader from '../components/PageHeader.vue'
import StatusTag from '../components/StatusTag.vue'
import EvidenceFlag from '../components/EvidenceFlag.vue'

const userStore = useUserStore()
const records = ref([])
const diseases = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = 10
const query = reactive({ status: '', diseaseId: null, keyword: '' })

const statusOptions = [
  { value: 'ASKED', label: '已提问' },
  { value: 'ANSWERED', label: '已作答' },
  { value: 'NO_EVIDENCE', label: '无依据拒答' },
  { value: 'TRANSFER', label: '已转人工' },
  { value: 'FEEDBACK', label: '已反馈' },
  { value: 'CLOSED', label: '已关闭' }
]

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / pageSize)))

async function load(page) {
  pageNum.value = page
  const data = await ticketApi.page({
    status: query.status || undefined,
    diseaseId: query.diseaseId || undefined,
    keyword: query.keyword || undefined,
    pageNum: pageNum.value,
    pageSize
  })
  records.value = data.records || []
  total.value = data.total || 0
}

function reset() {
  query.status = ''
  query.diseaseId = null
  query.keyword = ''
  load(1)
}

onMounted(async () => {
  diseases.value = await diseaseApi.list()
  await load(1)
})
</script>

<style scoped>
.filter-bar {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
}

.mono {
  font-family: ui-monospace, SFMono-Regular, Consolas, monospace;
  font-size: 12px;
  color: var(--muted);
}

.question-cell {
  max-width: 300px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>