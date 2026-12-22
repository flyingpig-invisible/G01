<template>
  <div v-if="modelValue" class="modal-mask" @click.self="close">
    <div class="modal">
      <div class="row-between" style="margin-bottom: 4px">
        <h3>{{ title }}</h3>
        <button class="icon-btn" title="关闭" @click="close">✕</button>
      </div>
      <p class="muted" style="font-size: 13px; margin: 0 0 14px">{{ subtitle }}</p>

      <div v-if="departments.length" class="dept-chips">
        <button :class="['dept-chip', { 'dept-chip--on': !department }]" @click="pickDepartment('')">全部科室</button>
        <button
          v-for="d in departments"
          :key="d"
          :class="['dept-chip', { 'dept-chip--on': department === d }]"
          @click="pickDepartment(d)"
        >{{ d }}</button>
      </div>

      <div v-if="loading" class="empty">加载医生列表...</div>
      <div v-else-if="doctors.length === 0" class="empty">该科室暂无可接诊医生</div>
      <div v-else class="doctor-list">
        <button
          v-for="doc in doctors"
          :key="doc.id"
          :class="['doctor-row', { 'doctor-row--on': selected && selected.id === doc.id }]"
          @click="selected = doc"
        >
          <span class="doctor-avatar">{{ (doc.realName || doc.username || '医').slice(0, 1) }}</span>
          <span class="doctor-main">
            <span class="doctor-name">{{ doc.realName || doc.username }}</span>
            <span class="muted doctor-meta">
              {{ doc.department || '未填科室' }}<template v-if="doc.phone"> · {{ doc.phone }}</template>
            </span>
          </span>
          <span v-if="selected && selected.id === doc.id" class="doctor-check">✓</span>
        </button>
      </div>

      <div class="modal-actions">
        <button class="btn" @click="close">取消</button>
        <button class="btn btn--primary" :disabled="!selected || submitting" @click="confirm">
          {{ submitting ? '提交中...' : '确定转给该医生' }}
        </button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, watch } from 'vue'
import { doctorApi } from '../api'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  title: { type: String, default: '选择接诊医生' },
  subtitle: { type: String, default: '选择后，该医生可在「转接待办」中查看本次会话上下文并作答。' },
  submitting: { type: Boolean, default: false }
})

const emit = defineEmits(['update:modelValue', 'select'])

const departments = ref([])
const department = ref('')
const doctors = ref([])
const loading = ref(false)
const selected = ref(null)

async function loadDoctors() {
  loading.value = true
  try {
    doctors.value = await doctorApi.list(department.value)
    if (selected.value && !doctors.value.some((d) => d.id === selected.value.id)) {
      selected.value = null
    }
  } catch (e) {
    doctors.value = []
  } finally {
    loading.value = false
  }
}

async function pickDepartment(d) {
  department.value = d
  await loadDoctors()
}

function close() {
  emit('update:modelValue', false)
}

function confirm() {
  if (!selected.value) return
  emit('select', selected.value)
}

watch(
  () => props.modelValue,
  async (open) => {
    if (!open) return
    selected.value = null
    department.value = ''
    if (!departments.value.length) {
      try {
        departments.value = await doctorApi.departments()
      } catch (e) {
        departments.value = []
      }
    }
    await loadDoctors()
  }
)
</script>

<style scoped>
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
  width: 520px;
  max-width: calc(100vw - 40px);
  max-height: calc(100vh - 80px);
  display: flex;
  flex-direction: column;
  background: #fff;
  border-radius: 12px;
  padding: 22px;
}

.dept-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 12px;
}

.dept-chip {
  padding: 5px 12px;
  border-radius: 999px;
  border: 1px solid var(--border);
  background: #fafbfc;
  color: var(--muted);
  font-size: 12px;
  cursor: pointer;
}

.dept-chip--on {
  border-color: var(--primary);
  background: var(--primary-light);
  color: var(--primary);
}

.doctor-list {
  overflow-y: auto;
  max-height: 320px;
  border: 1px solid var(--border);
  border-radius: 10px;
}

.doctor-row {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 12px;
  background: #fff;
  border: none;
  border-bottom: 1px solid var(--border);
  text-align: left;
  cursor: pointer;
}

.doctor-row:last-child {
  border-bottom: none;
}

.doctor-row:hover {
  background: #f7fafa;
}

.doctor-row--on {
  background: var(--primary-light);
}

.doctor-avatar {
  width: 34px;
  height: 34px;
  flex: 0 0 34px;
  border-radius: 50%;
  background: var(--primary-light);
  color: var(--primary);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-weight: 600;
}

.doctor-main {
  display: flex;
  flex-direction: column;
  gap: 2px;
  flex: 1;
  min-width: 0;
}

.doctor-name {
  font-weight: 500;
}

.doctor-meta {
  font-size: 12px;
}

.doctor-check {
  color: var(--primary);
  font-weight: 700;
}

.modal-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 16px;
}
</style>
