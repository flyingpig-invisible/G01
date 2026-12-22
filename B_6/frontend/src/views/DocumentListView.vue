<template>
  <div>
    <PageHeader title="知识资料" :subtitle="subtitle">
      <button class="btn btn--primary" @click="$router.push('/documents/upload')">上传资料</button>
      <button v-if="userStore.isAdmin" class="btn" :disabled="reindexing" @click="reindex">
        {{ reindexing ? '重建中...' : '重建检索索引' }}
      </button>
    </PageHeader>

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
        <input v-model.trim="query.keyword" class="input" style="max-width: 240px" placeholder="搜索标题" @keyup.enter="load(1)" />
        <button class="btn" @click="load(1)">查询</button>
      </div>

      <table class="table" style="margin-top: 14px">
        <thead>
          <tr>
            <th>标题</th>
            <th>疾病分类</th>
            <th class="hide-sm">文件</th>
            <th class="hide-sm">上传人</th>
            <th>状态</th>
            <th class="hide-sm">更新时间</th>
            <th style="min-width: 210px">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="d in records" :key="d.id">
            <td><router-link :to="`/documents/${d.id}`">{{ d.title }}</router-link></td>
            <td>{{ d.diseaseName }}</td>
            <td class="hide-sm muted">{{ d.fileName }}</td>
            <td class="hide-sm">{{ d.uploaderName }}</td>
            <td>
              <StatusTag :status="d.status" />
              <div v-if="d.rejectReason" class="muted" style="font-size: 12px; margin-top: 2px">驳回：{{ d.rejectReason }}</div>
            </td>
            <td class="hide-sm muted">{{ d.publishedAt || d.createdAt }}</td>
            <td>
              <div class="op-group">
                <button v-for="op in operations(d)" :key="op.to" class="btn btn--sm" @click="changeStatus(d, op)">{{ op.label }}</button>
                <button v-if="canDelete(d)" class="btn btn--sm btn--danger" @click="removeDoc(d)">删除</button>
              </div>
            </td>
          </tr>
        </tbody>
      </table>

      <div v-if="records.length === 0" class="empty">没有符合条件的资料</div>

      <div class="pager">
        <span>共 {{ total }} 条</span>
        <button class="btn btn--sm" :disabled="pageNum <= 1" @click="load(pageNum - 1)">上一页</button>
        <span>{{ pageNum }} / {{ totalPages }}</span>
        <button class="btn btn--sm" :disabled="pageNum >= totalPages" @click="load(pageNum + 1)">下一页</button>
      </div>
    </div>

    <div v-if="pendingDoc" class="modal-mask" @click.self="pendingDoc = null">
      <div class="modal">
        <h3>审核动作</h3>
        <p class="muted" style="margin: 6px 0 14px">{{ pendingDoc.title }} → {{ pendingDoc.opLabel }}</p>
        <div class="field">
          <label class="field-label">
            {{ pendingDoc.op.to === 'REJECTED' ? '驳回原因' : '备注' }}
            <span v-if="pendingDoc.op.to === 'REJECTED'" class="required">*</span>
          </label>
          <textarea v-model.trim="pendingDoc.remark" class="textarea" :placeholder="pendingDoc.op.to === 'REJECTED' ? '请填写驳回原因' : '可选'"></textarea>
        </div>
        <div class="row" style="justify-content: flex-end">
          <button class="btn" @click="pendingDoc = null">取消</button>
          <button class="btn btn--primary" @click="confirmStatus">确定</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { diseaseApi, documentApi } from '../api'
import { ElMessage } from '../api/toast'
import { useUserStore } from '../store/user'
import PageHeader from '../components/PageHeader.vue'
import StatusTag from '../components/StatusTag.vue'

const userStore = useUserStore()
const records = ref([])
const diseases = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = 10
const reindexing = ref(false)
const pendingDoc = ref(null)
const query = reactive({ status: '', diseaseId: null, keyword: '' })

const statusOptions = [
  { value: 'DRAFT', label: '草稿' },
  { value: 'PENDING', label: '待审核' },
  { value: 'PUBLISHED', label: '已发布' },
  { value: 'REJECTED', label: '已驳回' },
  { value: 'OFFLINE', label: '已下线' }
]

const subtitle = computed(() => {
  if (userStore.isPatient) return '仅展示已发布的科普资料'
  if (userStore.isDoctor) return '展示你上传的资料，提交审核后由管理员发布'
  return '审核医护提交的资料，管理发布与下线'
})

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / pageSize)))

function operations(doc) {
  const status = doc.status
  const ops = []
  if (['DOCTOR', 'ADMIN'].includes(userStore.roleCode) && status === 'DRAFT') {
    ops.push({ to: 'PENDING', label: '提交审核' })
  }
  if (userStore.isAdmin && status === 'PENDING') {
    ops.push({ to: 'PUBLISHED', label: '通过' })
    ops.push({ to: 'REJECTED', label: '驳回' })
  }
  if (userStore.isAdmin && status === 'REJECTED') {
    ops.push({ to: 'DRAFT', label: '退回草稿' })
  }
  if (['DOCTOR', 'ADMIN'].includes(userStore.roleCode) && status === 'PUBLISHED') {
    ops.push({ to: 'OFFLINE', label: '下线' })
  }
  if (['DOCTOR', 'ADMIN'].includes(userStore.roleCode) && status === 'OFFLINE') {
    ops.push({ to: 'PENDING', label: '重新提交' })
  }
  return ops
}

function changeStatus(doc, op) {
  if (op.to === 'REJECTED' || op.to === 'OFFLINE') {
    pendingDoc.value = { id: doc.id, title: doc.title, op, opLabel: op.label, remark: '' }
    return
  }
  doChange(doc.id, op.to, op.label)
}

async function confirmStatus() {
  const p = pendingDoc.value
  if (p.op.to === 'REJECTED' && !p.remark) {
    ElMessage.error('驳回必须填写原因')
    return
  }
  await doChange(p.id, p.op.to, p.op.label, p.remark)
  pendingDoc.value = null
}

async function doChange(id, toStatus, label, remark) {
  try {
    await documentApi.changeStatus(id, { toStatus, remark })
    ElMessage.success(label + '成功')
    await load(pageNum.value)
  } catch (e) {
    // 拦截器已提示
  }
}

function canDelete(doc) {
  if (userStore.isPatient) return false
  if (doc.status === 'PUBLISHED') return false
  if (userStore.isDoctor && doc.uploaderId !== userStore.user.userId) return false
  return true
}

async function removeDoc(doc) {
  if (!window.confirm(`确定删除资料「${doc.title}」吗？删除后不可恢复。`)) {
    return
  }
  try {
    await documentApi.remove(doc.id)
    ElMessage.success('删除成功')
    const target = records.value.length === 1 && pageNum.value > 1 ? pageNum.value - 1 : pageNum.value
    await load(target)
  } catch (e) {
    // 拦截器已提示
  }
}
async function reindex() {
  reindexing.value = true
  try {
    await documentApi.reindex()
    ElMessage.success('检索索引已重建')
  } catch (e) {
    // 拦截器已提示
  } finally {
    reindexing.value = false
  }
}

async function load(page) {
  pageNum.value = page
  const data = await documentApi.page({
    status: query.status || undefined,
    diseaseId: query.diseaseId || undefined,
    keyword: query.keyword || undefined,
    pageNum: pageNum.value,
    pageSize
  })
  records.value = data.records || []
  total.value = data.total || 0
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

.op-group {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}

.btn--danger {
  color: #c0392b;
  border-color: #e8b4ac;
}

.modal-mask {
  position: fixed;
  inset: 0;
  background: rgba(15, 23, 32, 0.42);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 100;
}

.modal {
  width: 460px;
  max-width: calc(100vw - 40px);
  background: #fff;
  border-radius: 12px;
  padding: 22px;
  box-shadow: 0 20px 50px rgba(0, 0, 0, 0.2);
}
</style>