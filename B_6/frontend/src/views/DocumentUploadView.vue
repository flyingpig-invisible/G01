<template>
  <div>
    <PageHeader title="上传资料" subtitle="文件保存在服务器本地，数据库只记录标题、文件路径等元数据" />

    <AccessDenied v-if="error && error.code === 2003" :error="error" @retry="init" />
    <div v-else-if="error" class="card empty">
      加载失败：{{ error.message }}
      <div style="margin-top: 10px"><button class="btn btn--sm" @click="init">重试</button></div>
    </div>

    <div v-else class="card" style="max-width: 860px">
      <div class="field">
        <label class="field-label">疾病分类<span class="required">*</span></label>
        <select v-model="form.diseaseId" class="select">
          <option :value="null" disabled>请选择疾病分类</option>
          <option v-for="d in diseases" :key="d.id" :value="d.id">{{ d.diseaseName }}</option>
        </select>
      </div>

      <div class="field">
        <label class="field-label">资料文件<span class="required">*</span></label>
        <div class="drop-zone" :class="{ 'drop-zone--active': dragging }" @click="pickFile"
             @dragover.prevent="dragging = true" @dragleave.prevent="dragging = false" @drop.prevent="onDrop">
          <input ref="fileInput" type="file" accept=".md,.markdown,.txt,.pdf,.docx" style="display: none" @change="onPick" />
          <template v-if="!file">
            <div class="drop-icon">↑</div>
            <div>点击选择或拖拽文件到这里</div>
            <div class="muted" style="font-size: 12px; margin-top: 4px">支持 Markdown、TXT、PDF、DOCX，单个文件不超过 {{ maxMb }}MB</div>
          </template>
          <template v-else>
            <div class="file-info">
              <span class="file-badge">{{ ext }}</span>
              <div>
                <div>{{ file.name }}</div>
                <div class="muted" style="font-size: 12px">{{ formatSize(file.size) }} · {{ contentType }}</div>
              </div>
            </div>
          </template>
        </div>
      </div>

      <div class="field">
        <label class="field-label">标题<span class="required">*</span></label>
        <input v-model.trim="form.title" class="input" maxlength="128" placeholder="留空则使用文件名" />
      </div>

      <div class="field">
        <label class="field-label">来源</label>
        <input v-model.trim="form.source" class="input" maxlength="255" placeholder="如：中国高血压防治指南" />
      </div>

      <div class="hint">
        上传后为草稿状态。提交审核并由管理员发布时，系统会从文件抽取文本、切分并建立检索索引。
        Markdown 的标题、加粗等标记会在抽取时去掉，只保留可检索正文。
      </div>

      <div class="row" style="justify-content: flex-end; margin-top: 18px">
        <button class="btn" @click="$router.push('/documents')">取消</button>
        <button class="btn btn--primary" :disabled="submitting" @click="submit">
          {{ submitting ? '上传中...' : '上传保存为草稿' }}
        </button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { diseaseApi, documentApi } from '../api'
import { ElMessage } from '../api/toast'
import PageHeader from '../components/PageHeader.vue'
import AccessDenied from '../components/AccessDenied.vue'

const router = useRouter()
const diseases = ref([])
const options = ref(null)
const error = ref(null)
const submitting = ref(false)
const dragging = ref(false)
const fileInput = ref(null)
const file = ref(null)
const form = reactive({ diseaseId: null, title: '', source: '' })

const FALLBACK_ALLOWED = ['md', 'markdown', 'txt', 'pdf', 'docx']
const allowed = computed(() => (options.value && options.value.allowedExtensions) || FALLBACK_ALLOWED)
const maxMb = computed(() => (options.value && options.value.maxFileSizeMb) || 20)

const ext = computed(() => (file.value ? file.value.name.split('.').pop().toLowerCase() : ''))
const contentType = computed(() => {
  const map = { md: 'Markdown', markdown: 'Markdown', txt: '纯文本', pdf: 'PDF 文档', docx: 'Word 文档' }
  return map[ext.value] || '未知'
})

function formatSize(bytes) {
  if (bytes < 1024) return bytes + ' B'
  if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(1) + ' KB'
  return (bytes / 1024 / 1024).toFixed(2) + ' MB'
}

function pickFile() {
  fileInput.value && fileInput.value.click()
}

function onPick(event) {
  setFile(event.target.files[0])
}

function onDrop(event) {
  dragging.value = false
  setFile(event.dataTransfer.files[0])
}

function setFile(selected) {
  if (!selected) return
  const name = selected.name.toLowerCase()
  const suffix = name.split('.').pop()
  if (!allowed.value.includes(suffix)) {
    ElMessage.error('仅支持 md、markdown、txt、pdf、docx 格式')
    return
  }
  if (selected.size > maxMb.value * 1024 * 1024) {
    ElMessage.error(`文件不能超过 ${maxMb.value}MB`)
    return
  }
  file.value = selected
  if (!form.title) {
    form.title = selected.name.replace(/\.[^.]+$/, '')
  }
}

async function submit() {
  if (!form.diseaseId) {
    ElMessage.error('请选择疾病分类')
    return
  }
  if (!file.value) {
    ElMessage.error('请选择要上传的文件')
    return
  }
  if (!form.title) {
    ElMessage.error('请填写标题')
    return
  }
  submitting.value = true
  try {
    await documentApi.create({ diseaseId: form.diseaseId, title: form.title, source: form.source }, file.value)
    ElMessage.success('上传成功，已保存为草稿')
    router.push('/documents')
  } catch (e) {
    if (e && e.code === 2003) {
      error.value = e
    }
    // 其他错误拦截器已提示
  } finally {
    submitting.value = false
  }
}

async function init() {
  error.value = null
  try {
    // 上传配置为受保护接口：患者访问返回 2003，页面直接展示越权提示
    const [opts, list] = await Promise.all([documentApi.uploadOptions(), diseaseApi.list()])
    options.value = opts || {}
    diseases.value = list || []
    if (diseases.value.length) {
      form.diseaseId = diseases.value[0].id
    }
  } catch (e) {
    error.value = e
  }
}

onMounted(init)
</script>

<style scoped>
.drop-zone {
  border: 1.5px dashed #c8d3dc;
  border-radius: 10px;
  background: #fbfcfd;
  padding: 28px;
  text-align: center;
  cursor: pointer;
  transition: all 0.15s ease;
  color: var(--muted);
}

.drop-zone:hover,
.drop-zone--active {
  border-color: var(--primary);
  background: var(--primary-light);
}

.drop-icon {
  font-size: 22px;
  color: var(--primary);
  margin-bottom: 6px;
}

.file-info {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 12px;
  color: var(--text);
}

.file-badge {
  display: inline-block;
  padding: 4px 10px;
  border-radius: 6px;
  background: var(--primary);
  color: #fff;
  font-size: 12px;
  text-transform: uppercase;
}

.hint {
  background: #f7f9fb;
  border: 1px solid var(--border);
  border-radius: 8px;
  padding: 12px 14px;
  font-size: 13px;
  color: var(--muted);
  line-height: 1.8;
}
</style>