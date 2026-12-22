<template>
  <div>
    <PageHeader title="资料详情" subtitle="正文由本地文件抽取，发布后会被切分并用于 AI 检索">
      <button class="btn" @click="$router.push('/documents')">返回列表</button>
    </PageHeader>
    <div v-if="doc" class="card" style="max-width: 920px">
      <div class="row-between" style="margin-bottom: 8px">
        <h2 style="font-size: 20px">{{ doc.title }}</h2>
        <StatusTag :status="doc.status" />
      </div>
      <div class="muted" style="font-size: 13px; margin-bottom: 12px">
        {{ doc.diseaseName }} · 来源：{{ doc.source || '-' }} · 上传人：{{ doc.uploaderName }} · {{ doc.publishedAt || doc.createdAt }}
      </div>

      <div class="file-bar">
        <span class="file-badge">{{ ext }}</span>
        <div class="file-meta">
          <div class="file-name">{{ doc.fileName }}</div>
          <div class="muted" style="font-size: 12px">{{ formatSize(doc.fileSize) }} · {{ doc.contentType || '未知类型' }}</div>
        </div>
        <span class="tag tag--gray">{{ doc.chunkCount || 0 }} 个检索片段</span>
      </div>

      <div v-if="doc.rejectReason" class="reject-note">驳回原因：{{ doc.rejectReason }}</div>

      <h4 style="margin: 18px 0 8px">抽取正文</h4>
      <div class="content">{{ doc.content || '暂无内容' }}</div>
    </div>
    <div v-else class="card empty">加载中...</div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { documentApi } from '../api'
import PageHeader from '../components/PageHeader.vue'
import StatusTag from '../components/StatusTag.vue'

const route = useRoute()
const doc = ref(null)

const ext = computed(() => {
  if (!doc.value || !doc.value.fileName) return 'FILE'
  return doc.value.fileName.split('.').pop().toLowerCase()
})

function formatSize(bytes) {
  if (!bytes) return '0 B'
  if (bytes < 1024) return bytes + ' B'
  if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(1) + ' KB'
  return (bytes / 1024 / 1024).toFixed(2) + ' MB'
}

onMounted(async () => {
  doc.value = await documentApi.detail(route.params.id)
})
</script>

<style scoped>
.content {
  white-space: pre-wrap;
  line-height: 1.9;
  font-size: 15px;
  background: #fbfcfd;
  border: 1px solid var(--border);
  border-radius: 8px;
  padding: 16px 18px;
}

.reject-note {
  background: #fdecea;
  border: 1px solid #f5c6c0;
  color: #a93226;
  border-radius: 8px;
  padding: 10px 14px;
  margin: 12px 0;
}

.file-bar {
  display: flex;
  align-items: center;
  gap: 12px;
  border: 1px solid var(--border);
  border-radius: 8px;
  padding: 10px 14px;
  background: #fcfdfd;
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

.file-meta {
  flex: 1;
  min-width: 0;
}

.file-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>