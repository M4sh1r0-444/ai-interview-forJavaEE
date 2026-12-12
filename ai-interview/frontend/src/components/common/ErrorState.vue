<script setup lang="ts">
import TraceIdText from '@/components/common/TraceIdText.vue'

withDefaults(
  defineProps<{
    title?: string
    message: string
    traceId?: string
    code?: number | string
    retryText?: string
    showRetry?: boolean
  }>(),
  {
    title: '加载失败',
    retryText: '重试',
    showRetry: true,
  },
)

defineEmits<{
  retry: []
}>()
</script>

<template>
  <div class="error-state glass-surface" role="alert">
    <div class="error-state__icon" aria-hidden="true">!</div>
    <h3 class="error-state__title">{{ title }}</h3>
    <p class="error-state__message">{{ message }}</p>
    <p v-if="code !== undefined && code !== ''" class="error-state__code">错误码：{{ code }}</p>
    <TraceIdText v-if="traceId" :trace-id="traceId" class="error-state__trace" />
    <div v-if="showRetry || $slots.actions" class="error-state__actions">
      <el-button v-if="showRetry" type="primary" @click="$emit('retry')">
        {{ retryText }}
      </el-button>
      <slot name="actions" />
    </div>
  </div>
</template>

<style scoped>
.error-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: var(--space-2);
  padding: var(--space-6) var(--space-4);
  text-align: center;
  overflow-wrap: anywhere;
}

.error-state__icon {
  display: grid;
  place-items: center;
  width: 46px;
  height: 46px;
  margin-bottom: var(--space-1);
  border: 1px solid var(--color-danger);
  border-radius: 50%;
  background: var(--color-danger-light);
  color: var(--color-danger);
  font-size: var(--font-size-xl);
  font-weight: 700;
}

.error-state__title {
  font-family: var(--font-serif);
  font-size: var(--font-size-section);
  font-weight: 500;
}

.error-state__message {
  max-width: 560px;
}

.error-state__code {
  color: var(--color-text-secondary);
  font-variant-numeric: tabular-nums;
  font-size: var(--font-size-sm);
}

.error-state__trace {
  margin-top: var(--space-1);
}

.error-state__actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: var(--space-3);
  margin-top: var(--space-3);
}
</style>
