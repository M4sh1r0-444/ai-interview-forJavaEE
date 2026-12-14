<script setup lang="ts">
import { computed } from 'vue'

import GlassPanel from '@/components/common/GlassPanel.vue'
import ScoreRing from '@/components/report/ScoreRing.vue'
import type { ResumeAnalysisVO } from '@/types/resume'
import { formatDateTime } from '@/utils/format'
import { resumeDimensionRows, resumeProviderLabel } from '@/utils/resume'
import { scoreTone } from '@/utils/score'

/**
 * 总分与六维维度条（计划 §4.2.3/§5.6）：
 * 总分、Provider（仅来源说明）、总评与六维维度条；缺失维度显示“—”，不补 0 分。
 */
const props = defineProps<{
  analysis: ResumeAnalysisVO
}>()

const rows = computed(() => resumeDimensionRows(props.analysis.dimensionScores))
const provider = computed(() => resumeProviderLabel(props.analysis.provider))
const summary = computed(() => props.analysis.summary?.trim() || '暂无总评。')
const score = computed(() => props.analysis.overallScore)

function rowTone(value: number | null): string {
  return value == null ? 'empty' : scoreTone(value)
}
</script>

<template>
  <GlassPanel tone="strong" class="score-panel" :padded="false" data-testid="resume-score-panel">
    <div class="score-panel__hero">
      <div class="score-panel__copy">
        <h2>总分与总评</h2>
        <div class="score-panel__provider">
          <el-tag
            size="small"
            effect="plain"
            round
            data-testid="resume-provider"
            title="mock = 本地规则引擎；qwen = 真实大模型；仅表示结果来源"
          >
            分析来源：{{ provider }}
          </el-tag>
          <span v-if="analysis.createdAt" class="score-panel__time">
            生成于 {{ formatDateTime(analysis.createdAt) }}
          </span>
        </div>
        <p class="score-panel__summary">{{ summary }}</p>
      </div>

      <div class="score-panel__ring">
        <ScoreRing :score="score" :size="164" label="总分" :precision="0" />
        <span class="score-panel__ring-hint">满分 100</span>
      </div>
    </div>

    <div class="score-panel__dimensions">
      <div class="score-panel__dimensions-head">
        <h3>六维得分</h3>
        <span>缺失维度显示“—”，不补 0 分</span>
      </div>

      <div class="dimension-list">
        <div
          v-for="row in rows"
          :key="row.key"
          class="dimension-row"
          :class="`dimension-row--${rowTone(row.value)}`"
          :data-testid="`resume-dimension-${row.key}`"
        >
          <span class="dimension-row__label">{{ row.label }}</span>
          <span class="dimension-row__track" aria-hidden="true">
            <span
              v-if="row.value != null"
              class="dimension-row__fill"
              :style="{ width: `${row.value}%` }"
            />
          </span>
          <strong class="dimension-row__value">
            {{ row.value == null ? '—' : Math.round(row.value) }}
          </strong>
        </div>
      </div>
    </div>
  </GlassPanel>
</template>

<style scoped>
.score-panel {
  display: flex;
  flex-direction: column;
}

.score-panel__hero {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-4);
  padding: var(--space-5);
}

.score-panel__copy {
  min-width: 0;
}

.score-panel__provider {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--space-2);
  margin-top: var(--space-2);
}

.score-panel__time {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.score-panel__summary {
  margin-top: var(--space-3);
  padding: var(--space-3);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-cream);
  color: var(--color-text-secondary);
  font-size: var(--font-size-base);
  line-height: 1.75;
  overflow-wrap: anywhere;
  white-space: pre-wrap;
}

.score-panel__ring {
  display: flex;
  flex: none;
  flex-direction: column;
  align-items: center;
  gap: 2px;
}

.score-panel__ring-hint {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  font-variant-numeric: tabular-nums;
}

.score-panel__dimensions {
  padding: var(--space-4) var(--space-5) var(--space-5);
  border-top: 1px solid var(--color-border);
}

.score-panel__dimensions-head {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--space-2);
  margin-bottom: var(--space-3);
}

.score-panel__copy h2,
.score-panel__dimensions-head h3 {
  font-family: var(--font-serif);
  font-size: var(--font-size-section);
  font-weight: 500;
}

.score-panel__dimensions-head span {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.dimension-list {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
}

.dimension-row {
  --bar-color: var(--score-danger);
  display: grid;
  grid-template-columns: 86px minmax(0, 1fr) 48px;
  align-items: center;
  gap: var(--space-3);
}

.dimension-row--warning {
  --bar-color: var(--score-warning);
}

.dimension-row--primary {
  --bar-color: var(--score-primary);
}

.dimension-row--success {
  --bar-color: var(--score-success);
}

.dimension-row--empty {
  --bar-color: var(--color-text-tertiary);
}

.dimension-row__label {
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
}

.dimension-row__track {
  display: block;
  overflow: hidden;
  height: 9px;
  border-radius: var(--radius-pill);
  background: var(--color-linen);
}

.dimension-row__fill {
  display: block;
  height: 100%;
  border-radius: inherit;
  background-color: var(--bar-color);
}

.dimension-row__value {
  color: var(--bar-color);
  font-size: var(--font-size-base);
  font-variant-numeric: tabular-nums;
  text-align: right;
}

.dimension-row--empty .dimension-row__value {
  color: var(--color-text-tertiary);
}

@media (max-width: 1024px) {
  .score-panel__hero {
    gap: var(--space-3);
    padding: var(--space-4);
  }
}

@media (max-width: 640px) {
  .score-panel__hero {
    flex-direction: column-reverse;
    align-items: stretch;
  }

  .score-panel__ring {
    align-self: center;
  }

  .score-panel__dimensions {
    padding: var(--space-3) var(--space-4) var(--space-4);
  }

  .dimension-row {
    grid-template-columns: 76px minmax(0, 1fr) 42px;
    gap: var(--space-2);
  }
}

/* 报告总分环在 NG5 统一迁移。在此只处理简历中的实例。 */
.score-panel__ring :deep(.score-ring) {
  --color-primary: var(--score-primary);
  --color-warning: var(--score-warning);
  --color-success: var(--score-success);
  --color-danger: var(--score-danger);
}
.score-panel__ring :deep(.score-ring__track) {
  stroke: var(--color-linen);
}
.score-panel__ring :deep(.score-ring__value) {
  filter: none;
  transition: none;
}
.score-panel__ring :deep(.score-ring__label),
.score-panel__ring :deep(.score-ring__level) {
  font-size: var(--font-size-xs);
}
</style>
