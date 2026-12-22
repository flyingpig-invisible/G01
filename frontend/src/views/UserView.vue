<template>
  <div>
    <PageHeader title="用户管理" subtitle="管理员可查询用户并启用或禁用账号">
      <button class="btn" @click="load(1)">刷新</button>
    </PageHeader>

    <AccessDenied v-if="error && error.code === 2003" :error="error" @retry="load(1)" />
    <div v-else-if="error" class="card empty">
      加载失败：{{ error.message }}
      <div style="margin-top: 10px"><button class="btn btn--sm" @click="load(1)">重试</button></div>
    </div>

    <div v-else class="card">
      <div class="filter-bar">
        <input v-model.trim="query.keyword" class="input" style="max-width: 240px" placeholder="用户名或姓名" @keyup.enter="load(1)" />
        <select v-model="query.roleCode" class="select" style="max-width: 160px" @change="load(1)">
          <option value="">全部角色</option>
          <option value="PATIENT">患者</option>
          <option value="DOCTOR">医护</option>
          <option value="ADMIN">管理员</option>
        </select>
        <button class="btn" @click="load(1)">查询</button>
      </div>

      <table class="table" style="margin-top: 14px">
        <thead>
          <tr>
            <th>ID</th>
            <th>用户名</th>
            <th>姓名</th>
            <th>角色</th>
            <th class="hide-sm">手机号</th>
            <th>状态</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="u in records" :key="u.id">
            <td>{{ u.id }}</td>
            <td>{{ u.username }}</td>
            <td>{{ u.realName }}</td>
            <td><span class="tag tag--blue">{{ roleLabel(u.roleCode) }}</span></td>
            <td class="hide-sm muted">{{ u.phone || '-' }}</td>
            <td>
              <span :class="['tag', u.status === 1 ? 'tag--green' : 'tag--red']">{{ u.status === 1 ? '启用' : '禁用' }}</span>
            </td>
            <td>
              <button class="btn btn--sm" :disabled="u.roleCode === 'ADMIN'" @click="toggle(u)">
                {{ u.status === 1 ? '禁用' : '启用' }}
              </button>
            </td>
          </tr>
        </tbody>
      </table>

      <div v-if="records.length === 0" class="empty">没有符合条件的用户</div>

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
import { userApi } from '../api'
import { ElMessage } from '../api/toast'
import PageHeader from '../components/PageHeader.vue'
import AccessDenied from '../components/AccessDenied.vue'

const records = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = 10
const error = ref(null)
const query = reactive({ keyword: '', roleCode: '' })

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / pageSize)))

function roleLabel(code) {
  const map = { ADMIN: '管理员', DOCTOR: '医护', PATIENT: '患者' }
  return map[code] || code
}

async function load(page) {
  pageNum.value = page
  error.value = null
  try {
    const data = await userApi.page({
      keyword: query.keyword || undefined,
      roleCode: query.roleCode || undefined,
      pageNum: pageNum.value,
      pageSize
    })
    records.value = data.records || []
    total.value = data.total || 0
  } catch (e) {
    records.value = []
    total.value = 0
    error.value = e
  }
}

async function toggle(u) {
  try {
    await userApi.changeStatus(u.id, u.status === 1 ? 0 : 1)
    ElMessage.success('操作成功')
    await load(pageNum.value)
  } catch (e) {
    // 拦截器已提示
  }
}

onMounted(() => load(1))
</script>

<style scoped>
.filter-bar {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
}
</style>