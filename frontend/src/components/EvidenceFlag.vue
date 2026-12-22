<template>
  <span :class="['tag', tone]">{{ label }}</span>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  flag: { type: String, default: '' },
  source: { type: String, default: '' }
})

const label = computed(() => {
  if (props.flag === 'NONE') return '未检索到依据'
  if (props.source === 'KB_AND_USER') return '知识库+用户数据'
  if (props.source === 'USER_DATA') return '用户数据'
  if (props.flag === 'FOUND') return '已检索到依据'
  return '未标记'
})

const tone = computed(() => (props.flag === 'NONE' ? 'tag--orange' : 'tag--green'))
</script>