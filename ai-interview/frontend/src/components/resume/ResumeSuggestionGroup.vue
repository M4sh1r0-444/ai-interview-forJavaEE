<script setup lang="ts">
import { computed, ref, watch } from 'vue'

import GlassPanel from '@/components/common/GlassPanel.vue'
import type { ResumeRiskLevel, ResumeSuggestionVO } from '@/types/resume'
import { RESUME_DIMENSION_LABELS, RISK_LEVEL_META, groupResumeSuggestions } from '@/utils/resume'

/**
 * 改进建议分组（计划 §4.2.3/§5.6）：
 * HIGH→MEDIUM→LOW 分组、组内保持后端顺序；HIGH/MEDIUM 默认展开，LOW 默认折叠；
 * 全部字段文本插值，后端文本一律不经过 v-html。
 */
const props = withDefaults(
  defineProps<{
    suggestions?: ResumeSuggestionVO[] | null
  }>(),
  {
    suggestions: () => [],
  },
)

const groups = computed(() => groupResumeSuggestions(props.suggestions))
const total = computed(() => groups.value.reduce((count, group) => count + group.items.length, 0))
const openPanels = ref<string[]>([])

watch(
  groups,
  (value) => {
    const available = new Set(value.map((group) => group.riskLevel))
    const kept = openPanels.value.filter((name) => available.has(name as ResumeRiskLevel))
    openPanels.value =
      kept.length > 0
        ? kept
        : value.filter((group) => group.riskLevel !== 'LOW').map((group) => group.riskLevel)
  },
  { immediate: true },
)

function dimensionLabel(dimension: ResumeSuggestionVO['dimension']): string {
  return (RESUME_DIMENSION_LABELS as Record<string, string>)[dimension] ?? dimension
}
</script>

<template>
  <GlassPanel class="suggestions" :padded="false" data-testid="resume-suggestions">
    <header class="panel-head">
      <div>
        <h2>改进建议</h2>
        <p>按风险从高到低排列，默认展开高风险和中风险建议。</p>
      </div>
      <span class="panel-count">{{ total }} 条</span>
    </header>

    <div class="panel-body">
      <p
        v-if="groups.length === 0"
        class="suggestions__empty"
        data-testid="resume-suggestions-empty"
      >
        暂无改进建议。重新分析或补充项目细节后，这里会给出按风险分级的修改建议。
      </p>

      <el-collapse v-else v-model="openPanels" class="analysis-collapse">
        <el-collapse-item
          v-for="group in groups"
          :key="group.riskLevel"
          :name="group.riskLevel"
          :data-testid="`resume-risk-${group.riskLevel}`"
        >
          <template #title>
            <div class="risk-title">
              <el-tag
                :type="RISK_LEVEL_META[group.riskLevel].tagType"
                effect="light"
                round
                size="small"
              >
                {{ group.label }}
              </el-tag>
              <span class="risk-title__hint">{{ RISK_LEVEL_META[group.riskLevel].hint }}</span>
              <span class="risk-title__count">{{ group.items.length }} 条</span>
            </div>
          </template>

          <div class="suggestion-list">
            <article
              v-for="(item, index) in group.items"
              :key="`${group.riskLevel}-${index}`"
              class="suggestion"
              :data-testid="`resume-suggestion-${group.riskLevel}-${index}`"
            >
              <header class="suggestion__head">
                <h4 class="suggestion__title">{{ item.title }}</h4>
                <el-tag size="small" effect="plain" round>
                  {{ dimensionLabel(item.dimension) }}
                </el-tag>
              </header>

              <p class="suggestion__issue">{{ item.issue || '未提供问题描述' }}</p>

              <div class="suggestion__action">
                <span class="suggestion__label">改进建议</span>
                <p>{{ item.suggestion || '未提供具体建议' }}</p>
              </div>

              <p class="suggestion__evidence">
                <span class="suggestion__label">原文证据</span>
                <span :class="{ 'suggestion__evidence--empty': !item.evidence?.trim() }">
                  {{ item.evidence?.trim() || '未提供原文证据' }}
                </span>
              </p>
            </article>
          </div>
        </el-collapse-item>
      </el-collapse>
    </div>
  </GlassPanel>
</template>

<style scoped src="@/components/resume/analysis-section.css"></style>
<style scoped>
.suggestions {
  display: flex;
  flex-direction: column;
}

.suggestions__empty {
  padding: var(--space-5);
  border: 1px dashed var(--color-border);
  border-radius: var(--radius-md);
  color: var(--color-text-tertiary);
  font-size: var(--font-size-sm);
  line-height: 1.65;
  text-align: center;
}

.risk-title {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--space-2);
  padding-right: var(--space-2);
}

.risk-title__hint {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.risk-title__count {
  margin-left: auto;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  font-variant-numeric: tabular-nums;
}

.suggestion-list {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
}

.suggestion {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  padding: var(--space-3);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-paper);
}

.suggestion__head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-2);
}

.suggestion__title {
  color: var(--color-text);
  font-size: var(--font-size-md);
  font-weight: 700;
  line-height: 1.5;
  overflow-wrap: anywhere;
}

.suggestion__issue {
  color: var(--color-text-secondary);
  font-size: var(--font-size-base);
  white-space: pre-wrap;
  line-height: 1.7;
  overflow-wrap: anywhere;
}

.suggestion__action {
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: var(--space-2) var(--space-3);
  border-left: 3px solid var(--color-success);
  border-radius: var(--radius-sm);
  background: var(--color-success-light);
}

.suggestion__action p {
  color: var(--color-text-secondary);
  font-size: var(--font-size-base);
  white-space: pre-wrap;
  line-height: 1.7;
  overflow-wrap: anywhere;
}

.suggestion__label {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  font-weight: 700;
}

.suggestion__evidence {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
  color: var(--color-text-secondary);
  font-size: var(--font-size-base);
  white-space: pre-wrap;
  line-height: 1.7;
  overflow-wrap: anywhere;
}

.suggestion__evidence--empty {
  color: var(--color-text-tertiary);
}

@media (max-width: 640px) {
  .risk-title__count {
    margin-left: 0;
  }
}
</style>
