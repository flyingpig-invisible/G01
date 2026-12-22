<template>
  <div>
    <PageHeader title="数据分析" subtitle="命中率 = 检索到依据的单据占比，拒答率 = 未检索到依据的占比；支持按病种下钻">
      <button class="btn" @click="load">刷新</button>
    </PageHeader>

    <AccessDenied v-if="error && error.code === 2003" :error="error" @retry="load" />
    <div v-else-if="error" class="card empty">
      加载失败：{{ error.message }}
      <div style="margin-top: 10px"><button class="btn btn--sm" @click="load">重试</button></div>
    </div>

    <template v-else-if="stats">
      <div class="stat-cards">
        <div class="stat-card">
          <div class="label">问答总量</div>
          <div class="value">{{ stats.totalTickets }}</div>
        </div>
        <div class="stat-card">
          <div class="label">有效作答</div>
          <div class="value">{{ stats.answeredTickets }}</div>
        </div>
        <div class="stat-card">
          <div class="label">检索到依据</div>
          <div class="value">{{ stats.kbEvidenceTickets }}</div>
        </div>
        <div class="stat-card">
          <div class="label">未检索到依据</div>
          <div class="value">{{ stats.refusedTickets }}</div>
        </div>
        <div class="stat-card">
          <div class="label">命中率 / 拒答率</div>
          <div class="value" style="font-size: 22px">{{ stats.hitRate }}% / {{ stats.refuseRate }}%</div>
        </div>
        <div class="stat-card">
          <div class="label">结合用户数据作答</div>
          <div class="value">{{ stats.userDataTickets }}</div>
        </div>
      </div>

      <div class="grid-2">
        <div class="card">
          <h3 style="margin-bottom: 14px">病种统计下钻（按疾病分类分组）</h3>
          <table class="table">
            <thead>
              <tr>
                <th>疾病</th>
                <th>提问</th>
                <th>检索到</th>
                <th>未检索到</th>
                <th>命中率</th>
                <th>拒答率</th>
                <th class="hide-sm">已发布资料</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="item in diseases" :key="item.diseaseId">
                <td>{{ item.diseaseName }}</td>
                <td>{{ item.total }}</td>
                <td>{{ item.found }}</td>
                <td>{{ item.none }}</td>
                <td>{{ item.hitRate }}%</td>
                <td>{{ item.refuseRate }}%</td>
                <td class="hide-sm">{{ item.publishedDocuments }}</td>
              </tr>
            </tbody>
          </table>
          <div v-if="diseases.length === 0" class="empty">暂无数据</div>
        </div>

        <div class="card">
          <h3 style="margin-bottom: 14px">命中率分布（有提问的病种）</h3>
          <div v-for="item in activeDiseases" :key="item.diseaseId" class="bar-row">
            <div class="bar-label">{{ item.diseaseName }}</div>
            <div class="bar-track">
              <div class="bar-fill" :style="{ width: item.hitRate + '%' }"></div>
            </div>
            <div class="bar-value">{{ item.hitRate }}%</div>
          </div>
          <div v-if="activeDiseases.length === 0" class="empty">暂无数据</div>
          <div class="muted" style="font-size: 12px; margin-top: 14px">
            已发布资料共 {{ stats.publishedDocuments }} 篇，仅已发布资料参与检索。
          </div>
        </div>
      </div>
    </template>
    <div v-else class="card empty">加载中...</div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { statApi } from '../api'
import PageHeader from '../components/PageHeader.vue'
import AccessDenied from '../components/AccessDenied.vue'

const stats = ref(null)
const diseases = ref([])
const error = ref(null)

const activeDiseases = computed(() => diseases.value.filter((d) => (d.total || 0) > 0))

async function load() {
  error.value = null
  stats.value = null
  try {
    const [overview, drill] = await Promise.all([statApi.overview(), statApi.diseases()])
    stats.value = overview
    diseases.value = drill || []
  } catch (e) {
    error.value = e
  }
}

onMounted(load)
</script>

<style scoped>
.bar-row {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 12px;
}

.bar-label {
  width: 96px;
  flex: 0 0 96px;
  font-size: 13px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.bar-track {
  flex: 1;
  height: 8px;
  background: #eef1f4;
  border-radius: 999px;
  overflow: hidden;
}

.bar-fill {
  height: 100%;
  background: var(--primary);
  border-radius: 999px;
  transition: width 0.4s ease;
}

.bar-value {
  width: 52px;
  text-align: right;
  font-size: 12px;
  color: var(--muted);
}
</style>
