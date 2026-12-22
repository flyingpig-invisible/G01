<template>
  <div>
    <PageHeader title="问答详情" subtitle="包含答案、引用依据、处理记录与状态时间线">
      <button class="btn" @click="$router.push('/tickets')">返回列表</button>
    </PageHeader>

    <div v-if="ticket" class="grid-2">
      <div>
        <div class="card">
          <div class="row-between" style="margin-bottom: 12px">
            <h3>问题</h3>
            <div class="row" style="gap: 6px">
              <EvidenceFlag :flag="ticket.evidenceFlag" :source="ticket.answerSource" />
              <StatusTag :status="ticket.status" />
            </div>
          </div>
          <div class="q-meta muted">
            单据号 {{ ticket.ticketNo }} · {{ ticket.diseaseName }} · {{ ticket.patientName }} · {{ ticket.createdAt }}
          </div>
          <div v-if="ticket.doctorName" class="muted" style="font-size: 12px; margin-bottom: 10px">
            接诊医生：{{ ticket.doctorName }}<template v-if="ticket.doctorDepartment">（{{ ticket.doctorDepartment }}）</template>
          </div>
          <div class="question">{{ ticket.question }}</div>

          <h4 style="margin: 20px 0 10px">回答</h4>
          <div v-if="ticket.answer" class="answer-box">{{ ticket.answer }}</div>
          <div v-else class="empty">暂未作答</div>

          <div v-if="references.length" style="margin-top: 18px">
            <h4 style="margin-bottom: 10px">引用依据</h4>
            <div v-for="(ref, i) in references" :key="i" class="ref-item">
              <div class="row-between">
                <strong>{{ i + 1 }}. {{ ref.documentTitle }}</strong>
                <span class="muted" style="font-size: 12px">相似度 {{ Number(ref.score).toFixed(3) }}</span>
              </div>
              <div class="muted" style="font-size: 13px; margin-top: 4px">{{ ref.content }}</div>
            </div>
          </div>

          <div class="actions" v-if="actions.length">
            <button v-for="a in actions" :key="a.key" :class="['btn', a.primary ? 'btn--primary' : '']" @click="a.handler">
              {{ a.label }}
            </button>
          </div>
        </div>
      </div>

      <div>
        <div v-if="canFeedback && !hasFeedback" class="card" style="margin-bottom: 16px">
          <h3 style="margin-bottom: 12px">评价这次回答</h3>
          <div class="field">
            <label class="field-label">满意度</label>
            <div class="stars">
              <button v-for="n in 5" :key="n" :class="['star', { 'star--on': feedbackForm.satisfaction >= n }]" @click="feedbackForm.satisfaction = n">★</button>
            </div>
          </div>
          <div class="field">
            <label class="field-label">是否解决了你的问题</label>
            <div class="row">
              <label><input v-model="feedbackForm.useful" type="radio" :value="1" /> 已解决</label>
              <label><input v-model="feedbackForm.useful" type="radio" :value="0" /> 未解决</label>
            </div>
          </div>
          <div class="field">
            <label class="field-label">补充说明</label>
            <textarea v-model.trim="feedbackForm.comment" class="textarea" maxlength="255" placeholder="可选"></textarea>
          </div>
          <button class="btn btn--primary" :disabled="submitting" @click="submitFeedback">提交评价</button>
        </div>

        <div v-if="canAnswerTicket" class="card" style="margin-bottom: 16px">
          <h3 style="margin-bottom: 12px">人工作答</h3>
          <div v-if="ticket.doctorName" class="muted" style="font-size: 12px; margin-bottom: 10px">
            接诊医生：{{ ticket.doctorName }}<template v-if="ticket.doctorDepartment">（{{ ticket.doctorDepartment }}）</template>
          </div>
          <textarea v-model.trim="answerForm.answer" class="textarea" placeholder="请填写给患者的回答（仅无依据或已转人工的单据可作答）"></textarea>
          <input v-model.trim="answerForm.remark" class="input" style="margin-top: 10px" placeholder="备注（可选）" />
          <button class="btn btn--primary" style="margin-top: 10px" :disabled="submitting" @click="submitAnswer">提交回答</button>
        </div>
        <div v-else-if="isDoctor && answerBlockedByAssignee" class="card" style="margin-bottom: 16px">
          <h3 style="margin-bottom: 8px">人工作答</h3>
          <div class="muted" style="font-size: 13px">
            该问题已指派给 {{ ticket.doctorName || '其他医生' }}，仅指定接诊医生可作答。
          </div>
        </div>

        <div class="card" style="margin-bottom: 16px">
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

        <div class="card">
          <h3 style="margin-bottom: 12px">处理记录</h3>
          <div v-if="ticket.handleRecords && ticket.handleRecords.length">
            <div v-for="r in ticket.handleRecords" :key="r.id" class="handle-row">
              <div class="tag tag--gray">{{ actionLabel(r.action) }}</div>
              <div class="handle-content">
                <div>{{ r.handlerName }} · <span class="muted">{{ r.createdAt }}</span></div>
                <div v-if="r.remark" class="muted" style="font-size: 13px">{{ r.remark }}</div>
              </div>
            </div>
          </div>
          <div v-else class="empty">暂无记录</div>
        </div>
      </div>
    </div>
    <div v-else class="card empty">加载中...</div>

    <DoctorPickerModal
      v-model="transferVisible"
      title="申请转人工：选择医生"
      subtitle="医生可在「转接待办」看到本次会话的完整上下文，作答后会回发给你。"
      :submitting="transferring"
      @select="confirmTransfer"
    />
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
import EvidenceFlag from '../components/EvidenceFlag.vue'
import DoctorPickerModal from '../components/DoctorPickerModal.vue'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const ticket = ref(null)
const hasFeedback = ref(false)
const submitting = ref(false)
const transferVisible = ref(false)
const transferring = ref(false)
const feedbackForm = reactive({ satisfaction: 5, useful: 1, comment: '' })
const answerForm = reactive({ answer: '', remark: '' })

const isDoctor = computed(() => userStore.isDoctor || userStore.isAdmin)

// 仅状态允许且（管理员 / 指定接诊医生 / 未指派时接诊医生）可作答
const canAnswerTicket = computed(() => {
  if (!ticket.value) return false
  if (!['NO_EVIDENCE', 'TRANSFER'].includes(ticket.value.status)) return false
  if (userStore.isAdmin) return true
  if (!userStore.isDoctor) return false
  const assigned = ticket.value.doctorId
  return !assigned || assigned === userStore.userId
})

const answerBlockedByAssignee = computed(
  () => !!ticket.value
    && ['NO_EVIDENCE', 'TRANSFER'].includes(ticket.value.status)
    && !!ticket.value.doctorId
    && ticket.value.doctorId !== userStore.userId
)

const references = computed(() => {
  if (!ticket.value || !ticket.value.evidence) return []
  try {
    const arr = JSON.parse(ticket.value.evidence)
    return Array.isArray(arr) ? arr : []
  } catch (e) {
    return []
  }
})

const canFeedback = computed(() => {
  if (!ticket.value) return false
  return userStore.isPatient && ['ANSWERED', 'NO_EVIDENCE'].includes(ticket.value.status)
})

const actions = computed(() => {
  if (!ticket.value) return []
  const list = []
  const status = ticket.value.status
  const isOwner = userStore.isPatient
  if (isOwner && ['ANSWERED', 'NO_EVIDENCE'].includes(status)) {
    list.push({ key: 'transfer', label: '申请转人工', primary: false, handler: transfer })
  }
  if ((isOwner || userStore.isAdmin) && ['FEEDBACK', 'ANSWERED'].includes(status)) {
    list.push({ key: 'close', label: '关闭工单', primary: true, handler: closeTicket })
  }
  if (canAnswerTicket.value) {
    list.push({ key: 'answer', label: '去作答', primary: true, handler: goAnswer })
  }
  return list
})

function actionLabel(action) {
  const map = {
    CREATE: '创建',
    AI_ANSWER: 'AI 作答',
    MANUAL_ANSWER: '人工作答',
    TRANSFER: '转人工',
    NO_EVIDENCE: '自动拒答',
    FEEDBACK: '反馈',
    CLOSE: '关闭',
    PUBLISHED: '发布',
    PENDING: '提交审核'
  }
  return map[action] || action
}

async function refresh() {
  ticket.value = await ticketApi.detail(route.params.id)
}

async function transfer() {
  transferVisible.value = true
}

async function confirmTransfer(doctor) {
  transferring.value = true
  try {
    await ticketApi.transfer(ticket.value.id, {
      doctorId: doctor.id,
      remark: `患者指定 ${doctor.realName || doctor.username}（${doctor.department || '未填科室'}）`
    })
    transferVisible.value = false
    ElMessage.success(`已转给 ${doctor.realName || doctor.username}`)
    await refresh()
  } catch (e) {
    // 拦截器已提示
  } finally {
    transferring.value = false
  }
}

async function closeTicket() {
  try {
    await ticketApi.close(ticket.value.id)
    ElMessage.success('已关闭')
    await refresh()
  } catch (e) {
    // 拦截器已提示
  }
}

function goAnswer() {
  router.push(`/transfers/${ticket.value.id}`)
}

async function submitFeedback() {
  submitting.value = true
  try {
    await ticketApi.feedback(ticket.value.id, feedbackForm)
    ElMessage.success('感谢你的评价')
    hasFeedback.value = true
    await refresh()
  } catch (e) {
    // 拦截器已提示
  } finally {
    submitting.value = false
  }
}

async function submitAnswer() {
  if (!answerForm.answer) {
    ElMessage.error('请填写回答内容')
    return
  }
  submitting.value = true
  try {
    await ticketApi.answer(ticket.value.id, answerForm)
    ElMessage.success('已提交回答')
    answerForm.answer = ''
    answerForm.remark = ''
    await refresh()
  } catch (e) {
    // 拦截器已提示
  } finally {
    submitting.value = false
  }
}

onMounted(refresh)
</script>

<style scoped>
.q-meta {
  font-size: 12px;
  margin-bottom: 10px;
}

.question {
  font-size: 16px;
  font-weight: 500;
  line-height: 1.7;
}

.actions {
  display: flex;
  gap: 10px;
  margin-top: 20px;
  padding-top: 16px;
  border-top: 1px dashed var(--border);
}

.stars {
  display: flex;
  gap: 4px;
}

.star {
  border: none;
  background: none;
  font-size: 24px;
  color: #dfe5ea;
  cursor: pointer;
  padding: 0;
  line-height: 1;
}

.star--on {
  color: #e0a526;
}

.handle-row {
  display: flex;
  gap: 12px;
  padding: 8px 0;
  border-bottom: 1px solid var(--border);
}

.handle-row:last-child {
  border-bottom: none;
}

.handle-content {
  flex: 1;
  font-size: 13px;
}
</style>