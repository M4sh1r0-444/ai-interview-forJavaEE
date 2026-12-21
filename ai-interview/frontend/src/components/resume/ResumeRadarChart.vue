<script setup lang="ts">
import { computed, watch } from 'vue'

import { useEchart } from '@/composables/useEchart'
import type { ResumeDimension } from '@/types/resume'
import { buildResumeRadarOption, resumeDimensionEntries } from '@/utils/resume'

/**
 * 简历六维雷达（计划 §4.2.3/§5.6）：
 * 只绘制后端实际返回的维度，缺失维度不补 0；不足 3 个维度时以文案代替图表。
 */
const props = withDefaults(
  defineProps<{
    scores?: Partial<Record<ResumeDimension, number>> | null
  }>(),
  {
    scores: null,
  },
)

const entries = computed(() => resumeDimensionEntries(props.scores))
const hasEnoughDimensions = computed(() => entries.value.length >= 3)

const { el, failed, setOption } = useEchart()

watch(
  entries,
  (value) => {
    if (value.length < 3) return
    setOption(buildResumeRadarOption(props.scores))
  },
  { flush: 'post', immediate: true },
)
</script>

<template>
  <div class="resume-radar" data-testid="resume-radar">
    <p v-if="hasEnoughDimensions && failed" role="status">图表暂时无法显示，请刷新页面重试。</p>
    <div v-show="hasEnoughDimensions && !failed" ref="el" class="resume-radar__canvas" />

    <p v-if="!hasEnoughDimensions" class="resume-radar__empty">
      有效维度不足 3 个，暂不渲染雷达图；维度条仍会展示已有分数。
    </p>
    <p v-else class="resume-radar__note">雷达图只展示有得分的维度，缺失维度不补 0 分。</p>
  </div>
</template>

<style scoped>
.resume-radar {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
}

.resume-radar__canvas {
  width: 100%;
  border-radius: var(--radius-lg);
  overflow: hidden;
  height: 320px;
}

.resume-radar__note,
.resume-radar__empty {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  line-height: 1.6;
}

.resume-radar__empty {
  padding: var(--space-6) var(--space-4);
  border: 1px dashed var(--color-border);
  border-radius: var(--radius-md);
  text-align: center;
}

@media (max-width: 640px) {
  .resume-radar__canvas {
    height: 280px;
  }
}
</style>
