<template>
  <div>
    <PageHeader title="医生作答" subtitle="左侧为该患者在本会话中的完整问答上下文，右侧撰写答复并发回患者">
      <button class="btn" @click="$router.push('/transfers')">返回待办</button>
    </PageHeader>

    <AccessDenied v-if="error && error.code === 2003" :error="error" @retry="load" />
    <div v-else-if="error" class="card empty">
      加载失败：{{ error.message }}
      <div style="margin-top: 10px"><button class="btn btn--sm" @click="load">重试</button></div>
    </div>
    <div v-else-if="!ticket" class="card empty">加载中...</div>

    <div v-else class="grid-2">
      <div class="card">
        <div class="row-between" style="margin-bottom: 12px">
          <h3>会话上下文</h3>
          <div class="row" style="gap: 6px">
            <StatusTag :status="ticket.status" />
            <span class="tag tag--gray">{{ ticket.diseaseName }}</span>
          </div>
        </div>
        <div class="muted" style="font-size: 12px; margin-bottom: 12px">
          患者 {{ ticket.patientName }} · 单据号 {{ ticket.ticketNo }} · {{ ticket.createdAt }}
        </div>

        <div v-if="contextMessages.length === 0" class="empty">该单据没有关联会话上下文</div>
        <div v-else class="context-list">
          <div
            v-for="(m, i) in contextMessages"
            :key="m.id || i"
            :class="['ctx-msg', m.role === 'USER' ? 'ctx-msg--user' : 'ctx-msg--ai']"
          >
            <div class="ctx-role">{{ m.role === 'USER' ? '患者' : '系统/AI' }}</div>
            <div class="ctx-bubble">{{ m.content }}</div>
          </div>
        </div>

        <div v-if="ticket.evidenceFlag === 'NONE'" class="muted" style="font-size: 12px; margin-top: 12px">
          该问题在知识库中未检索到依据，因此转人工，请依据专业知识作答。
        </div>
      </div>

      <div>
        <div class="card">
          <div class="row-between" style="margin-bottom: 12px">
            <h3>待作答问题</h3>
            <span v-if="ticket.doctorDepartment" class="tag tag--gray">{{ ticket.doctorDepartment }}</span>
          </div>
          <div class="question">{{ ticket.question }}</div>

          <div v-if="ticket.answer" style="margin-top: 16px">
            <h4 style="margin-bottom: 8px">{{ isManualAnswered ? '当前答复' : '系统原回复（无依据，已转人工）' }}</h4>
            <div class="answer-box">{{ ticket.answer }}</div>
            <div v-if="isManualAnswered" class="muted" style="font-size: 12px; margin-top: 6px">
              由 {{ ticket.handlerName || ticket.doctorName }} 作答于 {{ ticket.answeredAt }}
            </div>
          </div>

          <div v-if="canAnswer" style="margin-top: 18px">
            <label class="field-label">答复患者</label>
            <textarea
              v-model.trim="form.answer"
              class="textarea"
              rows="7"
              maxlength="2000"
              placeholder="请填写给患者的答复，提交后会同步到患者的会话与单据详情中"
            ></textarea>
            <input v-model.trim="form.remark" class="input" style="margin-top: 10px" placeholder="处理备注（可选，仅记录在留痕中）" />
            <div class="row-between" style="margin-top: 12px">
              <span class="muted" style="font-size: 12px">{{ form.answer.length }} / 2000</span>
              <button class="btn btn--primary" :disabled="submitting || !form.answer" @click="submit">
                {{ submitting ? '提交中...' : '提交答复并回发患者' }}
              </button>
            </div>
          </div>
          <div v-else-if="canAnswerByAssignee === false" class="empty" style="margin-top: 16px">
            该问题已指派给 {{ ticket.doctorName || '其他医生' }}，仅指定接诊医生可作答。
          </div>
          <div v-else class="empty" style="margin-top: 16px">
            当前状态（{{ ticket.status }}）不支持作答，仅「未检索到依据」或「已转人工」的单据可作答。
          </div>
        </div>

        <div class="card" style="margin-top: 16px">
          <h3 style="margin-bottom: 12px">状态时间线</h3>
          <div v-if="ticket.statusLogs && ticket.statusLogs.length" class="timeline">
            <div v-for="log in ticket.statusLogs" :key="log.id" class="timeline-item">
              <div class="row" style="gap: 8px">
                <StatusTag v-if="log.fromStatus" :status="log.fromStatus" />
                <span v-if="log.fromStatus" class="muted">→</span>
                <StatusTag :status="log.toStatus" />
                <span class="muted" style="font-size: 12px">{{ log.handlerName }} · {{ log.createdAt }}</span>
              </div>
              <div v-if="log.remark" class="muted" style="font-size: 13px; margin-top: 2px">{{ log.remark }}</div>
            </div>
          </div>
          <div v-else class="empty">暂无记录</div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ticketApi } from '../api'
import { ElMessage } from '../api/toast'
import { useUserStore } from '../store/user'
import PageHeader from '../components/PageHeader.vue'
import StatusTag from '../components/StatusTag.vue'
import AccessDenied from '../components/AccessDenied.vue'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const ticket = ref(null)
const error = ref(null)
const submitting = ref(false)
const form = reactive({ answer: '', remark: '' })

const contextMessages = computed(() => (ticket.value && ticket.value.contextMessages) || [])
// 仅指定接诊医生（管理员可兜底）可作答；未指派时允许接诊
const canAnswerByAssignee = computed(() => {
  const t = ticket.value
  if (!t) return null
  if (userStore.isAdmin) return true
  if (!userStore.isDoctor) return false
  return !t.doctorId || t.doctorId === userStore.userId
})
const canAnswer = computed(
  () => !!ticket.value
    && canAnswerByAssignee.value === true
    && ['NO_EVIDENCE', 'TRANSFER'].includes(ticket.value.status)
)
// 只有医生已作答过才把答复回填到输入框；系统拒答的占位文本不回填
const isManualAnswered = computed(() => !!ticket.value && ticket.value.answerSource === 'MANUAL')

async function load() {
  error.value = null
  ticket.value = null
  try {
    ticket.value = await ticketApi.detail(route.params.id)
    if (ticket.value.answerSource === 'MANUAL' && ticket.value.answer) {
      form.answer = ticket.value.answer
    }
  } catch (e) {
    error.value = e
  }
}

async function submit() {
  if (!form.answer) {
    ElMessage.error('请填写答复内容')
    return
  }
  submitting.value = true
  try {
    await ticketApi.answer(ticket.value.id, { answer: form.answer, remark: form.remark })
    ElMessage.success('已提交，答复已回发患者')
    router.push('/transfers')
  } catch (e) {
    if (e && e.code === 2003) {
      error.value = e
    }
    // 其他错误拦截器已提示
  } finally {
    submitting.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.question {
  font-size: 16px;
  font-weight: 500;
  line-height: 1.7;
}

.context-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
  max-height: 520px;
  overflow-y: auto;
  padding-right: 4px;
}

.ctx-msg {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.ctx-msg--user {
  align-items: flex-end;
}

.ctx-role {
  font-size: 11px;
  color: var(--muted);
}

.ctx-bubble {
  max-width: 88%;
  padding: 9px 12px;
  border-radius: 10px;
  line-height: 1.75;
  font-size: 14px;
  background: #f2f5f6;
  white-space: pre-wrap;
  word-break: break-word;
}

.ctx-msg--user .ctx-bubble {
  background: var(--primary-light);
}
</style>
