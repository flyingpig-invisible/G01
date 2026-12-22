<template>
  <div class="row-between" style="margin-bottom: 16px">
    <div>
      <h2 class="page-title" style="margin-bottom: 2px">{{ title }}</h2>
      <div v-if="subtitle" class="muted" style="font-size: 13px">{{ subtitle }}</div>
    </div>
    <div class="row">
      <slot />
    </div>
  </div>
</template>

<script setup>
defineProps({
  title: { type: String, required: true },
  subtitle: { type: String, default: '' }
})
</script>