<template>
  <span :class="['tag', toneClass]">{{ label }}</span>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  status: { type: String, default: '' }
})

const MAP = {
  DRAFT: { label: '草稿', tone: 'gray' },
  PENDING: { label: '待审核', tone: 'orange' },
  PUBLISHED: { label: '已发布', tone: 'green' },
  REJECTED: { label: '已驳回', tone: 'red' },
  OFFLINE: { label: '已下线', tone: 'gray' },
  ASKED: { label: '已提问', tone: 'blue' },
  ANSWERED: { label: '已作答', tone: 'green' },
  NO_EVIDENCE: { label: '无依据拒答', tone: 'orange' },
  TRANSFER: { label: '已转人工', tone: 'purple' },
  FEEDBACK: { label: '已反馈', tone: 'blue' },
  CLOSED: { label: '已关闭', tone: 'gray' }
}

const label = computed(() => (MAP[props.status] ? MAP[props.status].label : props.status))
const toneClass = computed(() => 'tag--' + (MAP[props.status] ? MAP[props.status].tone : 'gray'))
</script>