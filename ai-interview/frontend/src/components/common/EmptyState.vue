<script setup lang="ts">
withDefaults(
  defineProps<{
    title: string
    description?: string
    actionText?: string
    showAction?: boolean
  }>(),
  {
    showAction: true,
  },
)

defineEmits<{
  action: []
}>()
</script>

<template>
  <div class="empty-state">
    <svg
      class="empty-state__art"
      viewBox="0 0 120 90"
      fill="none"
      stroke="currentColor"
      stroke-linecap="round"
      stroke-linejoin="round"
      stroke-width="2.5"
      role="img"
      aria-label="暂无数据"
      xmlns="http://www.w3.org/2000/svg"
    >
      <path d="M20 69Q60 77 100 69" />
      <path d="M58 71Q60 54 54 36" />
      <path d="M55 48Q22 51 25 19Q55 16 55 48Z" fill="var(--color-sage)" />
      <path d="M59 60Q58 29 92 29Q94 57 59 60Z" fill="var(--color-lake)" />
      <path d="M39 32L55 48M59 60L77 43" />
      <path d="M76 12V22M71 17H81" stroke="var(--color-terracotta)" />
    </svg>
    <h3 class="empty-state__title">{{ title }}</h3>
    <p v-if="description" class="empty-state__description">{{ description }}</p>
    <el-button
      v-if="showAction && actionText"
      type="primary"
      class="empty-state__action"
      @click="$emit('action')"
    >
      {{ actionText }}
    </el-button>
    <slot name="actions" />
  </div>
</template>

<style scoped>
.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: var(--space-2);
  padding: var(--space-6) var(--space-4);
  overflow-wrap: anywhere;
  text-align: center;
}

.empty-state__art {
  color: var(--color-text);
  width: 120px;
  height: 90px;
  margin-bottom: var(--space-2);
}

.empty-state__title {
  font-family: var(--font-serif);
  font-size: var(--font-size-section);
  font-weight: 500;
  color: var(--color-text);
}

.empty-state__description {
  max-width: 520px;
  color: var(--color-text-secondary);
}

.empty-state__action {
  margin-top: var(--space-3);
}
</style>
