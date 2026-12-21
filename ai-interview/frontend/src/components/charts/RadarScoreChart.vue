<script setup lang="ts">
import { computed, onMounted, onBeforeUnmount, watch } from 'vue'

import EmptyState from '@/components/common/EmptyState.vue'
import { useEchart } from '@/composables/useEchart'
import type { InterviewMode } from '@/types/interview'
import type { DimensionKey } from '@/types/report'
import { buildRadarOption, dimensionEntries, voiceDimensionNote } from '@/utils/report'

const props = withDefaults(
  defineProps<{
    scores?: Partial<Record<DimensionKey, number>> | null
    mode?: InterviewMode | null
  }>(),
  {
    scores: null,
    mode: null,
  },
)

const entries = computed(() => dimensionEntries(props.scores, props.mode))
const hasEnoughDimensions = computed(() => entries.value.length >= 3)
const note = computed(() => voiceDimensionNote(props.mode, props.scores))

const { el, chart, failed, setOption } = useEchart()

// 打印前按 A4 双栏内宽重绘，避免浏览器直接裁切桌面宽度的位图。
function beforePrint() {
  chart.value?.dispatchAction({ type: 'hideTip' })
  chart.value?.resize({ width: 300, height: 252, animation: { duration: 0 } })
  // Chrome 在下一帧绘制前即可抓取打印位图，必须同步提交本次布局。
  chart.value?.getZr().flush()
}
function afterPrint() {
  chart.value?.resize({ width: 'auto', height: 'auto' })
}
onMounted(() => {
  window.addEventListener('beforeprint', beforePrint)
  window.addEventListener('afterprint', afterPrint)
})
onBeforeUnmount(() => {
  window.removeEventListener('beforeprint', beforePrint)
  window.removeEventListener('afterprint', afterPrint)
})

watch(
  entries,
  (value) => {
    if (value.length < 3) return
    setOption(buildRadarOption(value))
  },
  { flush: 'post', immediate: true, deep: true },
)
</script>

<template>
  <div class="radar-chart" data-testid="radar-chart">
    <p v-if="hasEnoughDimensions && failed" role="status">图表暂时无法显示，请刷新页面重试。</p>
    <div v-show="hasEnoughDimensions && !failed" ref="el" class="radar-chart__canvas" />

    <EmptyState
      v-if="!hasEnoughDimensions"
      title="暂无可展示的维度"
      description="雷达图至少需要 3 个有效维度。已有分数可在维度得分中查看。"
      :show-action="false"
    />

    <p v-if="note" class="radar-chart__note">{{ note }}</p>
  </div>
</template>

<style scoped>
.radar-chart {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
}

.radar-chart__canvas {
  width: 100%;
  border-radius: var(--radius-lg);
  overflow: hidden;
  height: 320px;
}

.radar-chart__note {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  line-height: 1.6;
}

@media screen and (max-width: 640px) {
  .radar-chart__canvas {
    height: 280px;
  }
}
</style>
