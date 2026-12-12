<script setup lang="ts">
// 保留原面板接口，slot 负责内容，tone 选择不透明纸面。
withDefaults(
  defineProps<{
    tone?: 'default' | 'strong' | 'subtle' | 'brand'
    hoverable?: boolean
    padded?: boolean
  }>(),
  {
    tone: 'default',
    hoverable: false,
    padded: true,
  },
)
</script>

<template>
  <div
    class="glass-panel"
    :class="[
      `glass-panel--${tone}`,
      { 'glass-panel--hoverable': hoverable, 'glass-panel--padded': padded },
    ]"
  >
    <slot />
  </div>
</template>

<style scoped>
.glass-panel {
  --glass-panel-bg: var(--glass-bg);
  --panel-hover: var(--color-card-hover);
  position: relative;
  isolation: isolate;
  min-width: 0;
  overflow: hidden;
  border: 1px solid var(--glass-border);
  border-radius: var(--glass-radius);
  background: var(--glass-panel-bg, var(--glass-bg-fallback));
  box-shadow: var(--shadow-card);
}

.glass-panel--padded {
  padding: var(--space-5);
}

.glass-panel--strong {
  --glass-panel-bg: var(--glass-bg-strong);
  --panel-hover: var(--color-cream);
  border-color: var(--glass-border-strong);
}

.glass-panel--subtle {
  --glass-panel-bg: var(--glass-bg-subtle);
  --panel-hover: var(--color-primary-light);
  box-shadow: none;
}

.glass-panel--brand {
  --glass-panel-bg: var(--glass-bg-brand);
  --panel-hover: var(--color-primary-hover);
  --color-text: var(--color-cream);
  --color-text-secondary: var(--color-linen);
  --color-text-tertiary: var(--color-linen);
  --color-focus: var(--color-cream);
  --panel-link: var(--color-cream);
  border-color: var(--glass-border-brand);
  color: var(--color-text);
}

.glass-panel--hoverable {
  transition: background-color var(--transition-base);
}

.glass-panel--hoverable:hover {
  background-color: var(--panel-hover);
}

@media (max-width: 768px) {
  .glass-panel--padded {
    padding: var(--space-4);
  }
}
</style>
