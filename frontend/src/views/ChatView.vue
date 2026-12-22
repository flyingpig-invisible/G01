<template>
  <div class="chat-page">
    <aside class="session-panel">
      <button class="new-chat" @click="newChat">＋ 新建对话</button>
      <div class="session-list">
        <div v-if="sessions.length === 0" class="muted session-empty">还没有对话，先问一个问题吧</div>
        <div
          v-for="s in sessions"
          :key="s.id"
          :class="['session-item', { 'session-item--active': s.id === chatStore.currentId }]"
          @click="open(s.id)"
        >
          <div class="session-main">
            <div class="session-title">{{ s.title }}</div>
            <div class="session-meta">{{ s.messageCount || 0 }} 条 · {{ formatTime(s.lastTime) }}</div>
          </div>
          <div class="session-ops" @click.stop>
            <button class="icon-btn" title="重命名" @click="rename(s)">✎</button>
            <button class="icon-btn icon-btn--danger" title="删除" @click="remove(s)">✕</button>
          </div>
        </div>
      </div>
    </aside>

    <section class="chat-main">
      <header class="chat-header">
        <div class="chat-title">{{ chatStore.currentSession ? chatStore.currentSession.title : '新对话' }}</div>
        <div class="chat-actions">
          <select v-model="chatStore.provider" class="select provider-select" title="回答方式">
            <option value="AI">AI 作答</option>
            <option value="MANUAL">转人工答</option>
          </select>
          <button class="btn btn--sm" @click="refresh">刷新</button>
        </div>
      </header>

      <div ref="scroller" class="message-area">
        <div v-if="messages.length === 0" class="welcome">
          <div class="welcome-logo">慢</div>
          <h2>有什么慢性病相关的问题想了解？</h2>
          <p class="muted">答案只基于已发布的知识资料，并会标注出处；没有依据时会转人工。</p>
          <div class="suggestions">
            <button v-for="s in suggestions" :key="s.q" class="suggestion" @click="pickSuggestion(s)">
              <span class="suggestion-tag">{{ s.tag }}</span>
              <span>{{ s.q }}</span>
            </button>
          </div>
        </div>

        <div v-for="(m, i) in messages" :key="m.id || i" :class="['msg', m.role === 'USER' ? 'msg--user' : 'msg--ai']">
          <div class="avatar">{{ m.role === 'USER' ? userInitial : '医' }}</div>
          <div class="bubble-wrap">
            <div :class="['bubble', m.role === 'USER' ? 'bubble--user' : 'bubble--ai', { 'bubble--refuse': m.extra === 'NO_EVIDENCE' }]">
              <div class="bubble-text">{{ m.content }}</div>
            </div>
            <div v-if="m.extra" class="flag">
              {{ m.extraText || flagText(m.extra) }}
              <button v-if="m.extra === 'NO_EVIDENCE' && m.ticketId" class="flag-link" @click="openTransfer(m)">
                点此转人工
              </button>
              <router-link
                v-else-if="m.extra === 'MANUAL_ANSWER' && m.ticketId"
                class="flag-link"
                :to="`/tickets/${m.ticketId}`"
              >查看医生答复 →</router-link>
            </div>
            <div v-if="m.references && m.references.length" class="refs">
              <button class="refs-toggle" @click="toggleRefs(m.id)">
                {{ expanded[m.id] ? '收起依据' : `查看 ${m.references.length} 条依据` }}
              </button>
              <div v-if="expanded[m.id]" class="refs-body">
                <div v-for="(r, idx) in m.references" :key="idx" class="ref-item">
                  <div class="row-between">
                    <strong>{{ idx + 1 }}. {{ r.documentTitle }}</strong>
                    <span class="muted" style="font-size: 12px">相似度 {{ Number(r.score).toFixed(3) }}</span>
                  </div>
                  <div class="muted ref-text">{{ r.content }}</div>
                </div>
              </div>
            </div>
            <div class="msg-foot">
              <span>{{ formatTime(m.createdAt) }}</span>
              <router-link v-if="m.ticketId" :to="`/tickets/${m.ticketId}`">单据详情 →</router-link>
            </div>
          </div>
        </div>

        <div v-if="chatStore.sending" class="msg msg--ai">
          <div class="avatar">医</div>
          <div class="bubble bubble--ai typing"><span></span><span></span><span></span></div>
        </div>
      </div>

      <div class="composer">
        <div class="composer-box">
          <textarea
            ref="inputRef"
            v-model.trim="draft"
            class="composer-input"
            rows="1"
            placeholder="输入问题，Enter 发送，Shift+Enter 换行"
            :disabled="chatStore.sending"
            @keydown.enter.exact.prevent="send"
            @input="autoGrow"
          ></textarea>
          <div class="composer-bottom">
            <select v-model="diseaseId" class="disease-select" :disabled="!!chatStore.currentId">
              <option :value="null" disabled>选择疾病分类</option>
              <option v-for="d in diseases" :key="d.id" :value="d.id">{{ d.diseaseName }}</option>
            </select>
            <span v-if="chatStore.currentId" class="muted" style="font-size: 12px">续聊中，分类沿用当前会话</span>
            <div style="flex: 1"></div>
            <button class="send-btn" :disabled="!draft || chatStore.sending" @click="send">发送</button>
          </div>
        </div>
        <div class="composer-hint muted">AI 回答基于已发布资料，仅供参考，不作为诊疗依据。</div>
      </div>
    </section>

    <DoctorPickerModal
      v-model="transferVisible"
      title="转人工：选择接诊医生"
      subtitle="医生可在「转接待办」看到本次会话的完整上下文，作答后会同步回这里。"
      :submitting="transferring"
      @select="confirmTransfer"
    />
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useChatStore } from '../store/chat'
import { useUserStore } from '../store/user'
import { diseaseApi, ticketApi } from '../api'
import { ElMessage } from '../api/toast'
import DoctorPickerModal from '../components/DoctorPickerModal.vue'

const router = useRouter()
const chatStore = useChatStore()
const userStore = useUserStore()

const draft = ref('')
const diseaseId = ref(null)
const diseases = ref([])
const expanded = reactive({})
const scroller = ref(null)
const inputRef = ref(null)

const transferVisible = ref(false)
const transferring = ref(false)
const transferMessage = ref(null)

const sessions = computed(() => chatStore.sessions)
const messages = computed(() => chatStore.currentMessages)
const userInitial = computed(() => (userStore.displayName ? userStore.displayName.slice(0, 1) : '我'))

const suggestions = [
  { tag: '高血压', q: '高血压为什么要少吃盐？' },
  { tag: '糖尿病', q: '糖尿病每餐主食吃多少？' },
  { tag: '慢阻肺', q: '慢阻肺患者一定要戒烟吗？' },
  { tag: '肾病', q: '慢性肾病患者能吃多少蛋白质？' }
]

function pickSuggestion(s) {
  const index = suggestions.findIndex((x) => x.q === s.q)
  const map = [1, 2, 3, 5]
  diseaseId.value = map[index] || diseaseId.value
  draft.value = s.q
  inputRef.value && inputRef.value.focus()
}

function formatTime(value) {
  if (!value) return ''
  const d = new Date(value)
  if (Number.isNaN(d.getTime())) return value
  const now = new Date()
  const sameDay = d.toDateString() === now.toDateString()
  const pad = (n) => String(n).padStart(2, '0')
  return sameDay ? `${pad(d.getHours())}:${pad(d.getMinutes())}`
    : `${d.getMonth() + 1}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}`
}

function toggleRefs(id) {
  expanded[id] = !expanded[id]
}

function flagText(extra) {
  const map = {
    NO_EVIDENCE: '未检索到依据，可转人工',
    TRANSFER: '已转人工，等待医生作答',
    MANUAL_ANSWER: '医生已作答'
  }
  return map[extra] || '已转人工'
}

function openTransfer(message) {
  if (!message.ticketId) return
  transferMessage.value = message
  transferVisible.value = true
}

async function confirmTransfer(doctor) {
  if (!transferMessage.value || !doctor) return
  transferring.value = true
  try {
    await ticketApi.transfer(transferMessage.value.ticketId, {
      doctorId: doctor.id,
      remark: `患者指定 ${doctor.realName || doctor.username}（${doctor.department || '未填科室'}）`
    })
    // 本地同步气泡标记，避免必须刷新才看到状态变化
    transferMessage.value.extra = 'TRANSFER'
    transferMessage.value.extraText = `已转给 ${doctor.realName || doctor.username}，等待医生作答`
    transferVisible.value = false
    ElMessage.success(`已转给 ${doctor.realName || doctor.username}，医生作答后会同步到这里`)
  } catch (e) {
    // 拦截器已提示
  } finally {
    transferring.value = false
  }
}

function autoGrow() {
  const el = inputRef.value
  if (!el) return
  el.style.height = 'auto'
  el.style.height = Math.min(el.scrollHeight, 160) + 'px'
}

async function scrollToBottom() {
  await nextTick()
  if (scroller.value) {
    scroller.value.scrollTop = scroller.value.scrollHeight
  }
}

async function send() {
  if (!draft.value || chatStore.sending) return
  if (!chatStore.currentId && !diseaseId.value) {
    ElMessage.error('请先选择疾病分类')
    return
  }
  const question = draft.value
  draft.value = ''
  autoGrow()
  try {
    const asking = chatStore.ask(question, diseaseId.value)
    // ask 同步阶段已把用户问题放入列表，先滚到底部让用户看到自己的提问和等待动画
    await scrollToBottom()
    await asking
    await scrollToBottom()
  } catch (e) {
    draft.value = question
  }
}

function newChat() {
  chatStore.newSession()
  draft.value = ''
  if (!diseaseId.value && diseases.value.length) {
    diseaseId.value = diseases.value[0].id
  }
  scrollToBottom()
}

async function open(id) {
  if (chatStore.currentId === id) return
  await chatStore.openSession(id)
  await scrollToBottom()
}

async function refresh() {
  await chatStore.loadSessions()
  await chatStore.refreshCurrent()
  await scrollToBottom()
}

async function rename(s) {
  const title = window.prompt('新的会话名称', s.title)
  if (!title || !title.trim()) return
  try {
    await chatStore.rename(s.id, title.trim())
    ElMessage.success('已重命名')
  } catch (e) {
    // 拦截器已提示
  }
}

async function remove(s) {
  if (!window.confirm(`删除对话“${s.title}”？`)) return
  try {
    await chatStore.remove(s.id)
    ElMessage.success('已删除')
  } catch (e) {
    // 拦截器已提示
  }
}

watch(
  () => chatStore.currentId,
  async (id) => {
    if (id) {
      await chatStore.openSession(id)
      await scrollToBottom()
    }
  },
  { immediate: true }
)

onMounted(async () => {
  diseases.value = await diseaseApi.list()
  if (diseases.value.length && !diseaseId.value) {
    diseaseId.value = diseases.value[0].id
  }
  await chatStore.loadSessions()
  if (!chatStore.currentId && chatStore.sessions.length) {
    await chatStore.openSession(chatStore.sessions[0].id)
  }
  await scrollToBottom()
})
</script>

<style scoped>
.chat-page {
  display: flex;
  gap: 16px;
  height: calc(100vh - 102px);
}

.session-panel {
  width: 244px;
  flex: 0 0 244px;
  background: #fff;
  border: 1px solid var(--border);
  border-radius: var(--radius);
  display: flex;
  flex-direction: column;
  padding: 12px;
  overflow: hidden;
}

.new-chat {
  width: 100%;
  padding: 10px;
  border-radius: 8px;
  border: 1px solid var(--primary);
  background: var(--primary-light);
  color: var(--primary);
  font-weight: 500;
  cursor: pointer;
  margin-bottom: 10px;
}

.new-chat:hover {
  background: var(--primary);
  color: #fff;
}

.session-list {
  flex: 1;
  overflow-y: auto;
}

.session-empty {
  font-size: 13px;
  padding: 12px 4px;
}

.session-item {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 9px 10px;
  border-radius: 8px;
  cursor: pointer;
  margin-bottom: 2px;
}

.session-item:hover {
  background: #f5f8f8;
}

.session-item--active {
  background: var(--primary-light);
}

.session-main {
  flex: 1;
  min-width: 0;
}

.session-title {
  font-size: 13px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.session-meta {
  font-size: 11px;
  color: var(--muted);
}

.session-ops {
  display: none;
  gap: 2px;
}

.session-item:hover .session-ops {
  display: flex;
}

.icon-btn {
  border: none;
  background: none;
  cursor: pointer;
  color: var(--muted);
  font-size: 12px;
  padding: 2px 4px;
  border-radius: 4px;
}

.icon-btn:hover {
  background: #eef1f4;
  color: var(--text);
}

.icon-btn--danger:hover {
  color: var(--danger);
}

.chat-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  background: #fff;
  border: 1px solid var(--border);
  border-radius: var(--radius);
  overflow: hidden;
}

.chat-header {
  height: 54px;
  border-bottom: 1px solid var(--border);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 18px;
  gap: 12px;
}

.chat-title {
  font-weight: 600;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.chat-actions {
  display: flex;
  gap: 8px;
  align-items: center;
}

.provider-select {
  width: auto;
  padding: 5px 10px;
  font-size: 13px;
}

.message-area {
  flex: 1;
  overflow-y: auto;
  padding: 22px 24px;
  background: #fbfcfd;
}

.welcome {
  max-width: 640px;
  margin: 40px auto 0;
  text-align: center;
}

.welcome-logo {
  width: 48px;
  height: 48px;
  margin: 0 auto 14px;
  border-radius: 12px;
  background: var(--primary);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 700;
  font-size: 20px;
}

.welcome h2 {
  font-size: 20px;
  margin-bottom: 8px;
}

.suggestions {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(240px, 1fr));
  gap: 10px;
  margin-top: 22px;
}

.suggestion {
  display: flex;
  align-items: center;
  gap: 8px;
  text-align: left;
  padding: 10px 12px;
  border: 1px solid var(--border);
  border-radius: 8px;
  background: #fff;
  cursor: pointer;
  font-size: 13px;
}

.suggestion:hover {
  border-color: var(--primary);
  color: var(--primary);
}

.suggestion-tag {
  font-size: 11px;
  color: var(--primary);
  background: var(--primary-light);
  padding: 1px 8px;
  border-radius: 999px;
  white-space: nowrap;
}

.msg {
  display: flex;
  gap: 10px;
  margin-bottom: 18px;
  max-width: 860px;
}

.msg--user {
  flex-direction: row-reverse;
  margin-left: auto;
}

.avatar {
  width: 32px;
  height: 32px;
  flex: 0 0 32px;
  border-radius: 8px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  background: var(--primary-light);
  color: var(--primary-dark);
}

.msg--user .avatar {
  background: #e8f0fb;
  color: #1d4e89;
}

.bubble-wrap {
  min-width: 0;
}

.bubble {
  padding: 10px 14px;
  border-radius: 12px;
  line-height: 1.8;
  font-size: 14px;
}

.bubble--ai {
  background: #fff;
  border: 1px solid var(--border);
  border-top-left-radius: 4px;
}

.bubble--user {
  background: var(--primary);
  color: #fff;
  border-top-right-radius: 4px;
  white-space: pre-wrap;
}

.bubble--refuse {
  background: #fdf6ea;
  border-color: #f0dcb4;
}

.bubble-text {
  white-space: pre-wrap;
  word-break: break-word;
}

.flag {
  margin-top: 6px;
  font-size: 12px;
  color: #9a6700;
  display: flex;
  align-items: center;
  gap: 8px;
}

.flag-link {
  border: none;
  background: none;
  padding: 0;
  font-size: 12px;
  color: var(--primary);
  text-decoration: underline;
  cursor: pointer;
}

.refs {
  margin-top: 8px;
}

.refs-toggle {
  border: none;
  background: none;
  color: var(--primary);
  font-size: 12px;
  cursor: pointer;
  padding: 0;
}

.refs-body {
  margin-top: 8px;
}

.ref-text {
  font-size: 12px;
  margin-top: 2px;
}

.msg-foot {
  display: flex;
  gap: 12px;
  font-size: 11px;
  color: var(--muted);
  margin-top: 5px;
}

.msg--user .msg-foot {
  justify-content: flex-end;
}

.typing {
  display: flex;
  gap: 4px;
  align-items: center;
  padding: 14px 16px;
}

.typing span {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #b9c4cc;
  animation: blink 1.2s infinite ease-in-out;
}

.typing span:nth-child(2) {
  animation-delay: 0.2s;
}

.typing span:nth-child(3) {
  animation-delay: 0.4s;
}

@keyframes blink {
  0%, 80%, 100% { opacity: 0.3; }
  40% { opacity: 1; }
}

.composer {
  border-top: 1px solid var(--border);
  padding: 14px 18px 12px;
  background: #fff;
}

.composer-box {
  border: 1px solid var(--border);
  border-radius: 12px;
  padding: 10px 12px;
  transition: border-color 0.15s ease;
}

.composer-box:focus-within {
  border-color: var(--primary);
  box-shadow: 0 0 0 3px rgba(31, 122, 109, 0.1);
}

.composer-input {
  width: 100%;
  border: none;
  outline: none;
  resize: none;
  font-family: inherit;
  font-size: 14px;
  line-height: 1.7;
  max-height: 160px;
  background: transparent;
}

.composer-bottom {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 6px;
}

.disease-select {
  width: auto;
  border: 1px solid var(--border);
  border-radius: 6px;
  padding: 3px 8px;
  font-size: 12px;
  color: var(--muted);
  background: #fafbfc;
}

.send-btn {
  padding: 7px 18px;
  border-radius: 8px;
  border: none;
  background: var(--primary);
  color: #fff;
  cursor: pointer;
}

.send-btn:disabled {
  background: #b8c8c5;
  cursor: not-allowed;
}

.composer-hint {
  text-align: center;
  font-size: 11px;
  margin-top: 8px;
}

@media (max-width: 1100px) {
  .session-panel {
    width: 200px;
    flex: 0 0 200px;
  }
}
</style>