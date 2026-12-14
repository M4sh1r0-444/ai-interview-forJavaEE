<script setup lang="ts">
import { Close } from '@element-plus/icons-vue'

withDefaults(
  defineProps<{
    type: 'warning' | 'success' | 'error'
    title: string
    description?: string
    closable?: boolean
  }>(),
  { closable: true },
)
defineEmits<{ close: [] }>()
</script>

<template>
  <el-alert :type="type" show-icon :closable="false" class="resume-notice">
    <template #title>
      <span class="notice-title">
        <span>{{ title }}</span>
        <button v-if="closable" type="button" aria-label="关闭提示" @click="$emit('close')">
          <el-icon><Close /></el-icon>
        </button>
      </span>
    </template>
    <slot>{{ description }}</slot>
  </el-alert>
</template>

<style scoped>
.resume-notice {
  --el-alert-padding: var(--space-3) var(--space-4);
  --el-alert-description-font-size: var(--font-size-sm);
  --el-alert-border-radius-base: var(--radius-lg);
  overflow-wrap: anywhere;
}
.resume-notice :deep(.el-alert__content) {
  flex: 1;
  min-width: 0;
}
.notice-title {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: var(--space-2);
  font-size: var(--font-size-base);
  font-weight: 600;
}
.notice-title button {
  display: grid;
  place-items: center;
  flex: none;
  width: 32px;
  height: 32px;
  margin-block: -4px;
  border: 0;
  border-radius: var(--radius-pill);
  background: transparent;
  color: var(--color-text);
  font-size: var(--font-size-md);
  cursor: pointer;
}
.notice-title button:hover {
  background: var(--color-cream);
}
</style>
