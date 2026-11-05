<script setup lang="ts">
import { computed } from 'vue'

import type { ResumeStatus } from '@/types/resume'
import { resumeStatusMeta } from '@/utils/resume'

const props = withDefaults(
  defineProps<{
    status: ResumeStatus | string
    size?: 'small' | 'default' | 'large'
  }>(),
  { size: 'default' },
)

const meta = computed(() => resumeStatusMeta(props.status))
</script>

<template>
  <el-tag
    :type="meta.tagType"
    :size="size"
    effect="light"
    round
    class="resume-status-tag"
    :title="meta.hint"
    data-testid="resume-status-tag"
  >
    <span
      class="resume-status-tag__dot"
      :class="{ 'resume-status-tag__dot--pulse': status === 'PENDING' || status === 'ANALYZING' }"
      aria-hidden="true"
    />
    {{ meta.label }}
  </el-tag>
</template>

<style scoped>
.resume-status-tag {
  --el-tag-border-radius: var(--radius-pill);
  gap: 4px;
}

.resume-status-tag__dot {
  display: inline-block;
  width: 6px;
  height: 6px;
  margin-right: 4px;
  border-radius: 50%;
  background: currentColor;
  vertical-align: middle;
}

.resume-status-tag__dot--pulse {
  animation: resume-status-pulse 1.2s ease-in-out infinite;
}

@keyframes resume-status-pulse {
  0%,
  100% {
    opacity: 1;
    transform: scale(1);
  }
  50% {
    opacity: 0.45;
    transform: scale(0.8);
  }
}

@media (prefers-reduced-motion: reduce) {
  .resume-status-tag__dot--pulse {
    animation: none;
  }
}
</style>
