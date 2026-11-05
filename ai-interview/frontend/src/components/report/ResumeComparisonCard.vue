<script setup lang="ts">
import { computed } from 'vue'
import { CircleCheck, WarningFilled } from '@element-plus/icons-vue'

import GlassPanel from '@/components/common/GlassPanel.vue'
import { splitResumeComparisons } from '@/utils/resume'

/**
 * 报告"简历自述 vs 本场实测"对比卡（简历前端计划 §4.5 / RF4-5）。
 *
 * 数据全部来自后端报告：strengths/weaknesses 中按固定前缀识别出的条目，
 * 前端只负责拆分与分列展示，不重新拼接分数、不推断结论。
 * 普通面试（personalized=false）不渲染任何内容，保证基线报告零差量。
 */
const props = withDefaults(
  defineProps<{
    personalized?: boolean
    resumeFileName?: string | null
    /** 报告原始亮点数组（含"简历中的 ..."对比条目） */
    strengths?: string[] | null
    /** 报告原始不足数组（含"简历中自述掌握 ..."对比条目） */
    weaknesses?: string[] | null
  }>(),
  {
    personalized: false,
    resumeFileName: '',
    strengths: () => [],
    weaknesses: () => [],
  },
)

const split = computed(() => splitResumeComparisons(props.strengths, props.weaknesses))
const hasComparison = computed(
  () => split.value.resumeStrengths.length > 0 || split.value.resumeWeaknesses.length > 0,
)

/** 来源简历删除后后端省略 resumeFileName：降级为可读说明，不报错。 */
const sourceLabel = computed(() => {
  const name = (props.resumeFileName ?? '').trim()
  return name ? `来源：${name}` : '来源简历已删除或不可用'
})
</script>

<template>
  <GlassPanel
    v-if="personalized"
    class="resume-comparison"
    :padded="false"
    data-testid="resume-comparison-card"
  >
    <header class="resume-comparison__head">
      <div>
        <p class="resume-comparison__eyebrow">RESUME vs INTERVIEW</p>
        <h2 class="resume-comparison__title">简历自述 vs 本场实测</h2>
        <p class="resume-comparison__desc">
          对比条目由后端按固定前缀写入报告；原文展示，不重新拼接分数。
        </p>
      </div>
      <span class="resume-comparison__source" data-testid="resume-comparison-source">
        {{ sourceLabel }}
      </span>
    </header>

    <div
      v-if="!hasComparison"
      class="resume-comparison__empty"
      data-testid="resume-comparison-empty"
    >
      <el-icon :size="20"><WarningFilled /></el-icon>
      <p>本场未考察到可与简历技能对比的题目</p>
    </div>

    <div v-else class="resume-comparison__grid">
      <section
        class="resume-comparison__column resume-comparison__column--success"
        data-testid="resume-comparison-strength"
      >
        <header class="resume-comparison__column-head">
          <span class="resume-comparison__icon" aria-hidden="true">
            <el-icon :size="18"><CircleCheck /></el-icon>
          </span>
          <div>
            <h3>经受住追问验证</h3>
            <p>{{ split.resumeStrengths.length }} 条</p>
          </div>
        </header>
        <ul v-if="split.resumeStrengths.length > 0" class="resume-comparison__list">
          <li v-for="item in split.resumeStrengths" :key="item">{{ item }}</li>
        </ul>
        <p v-else class="resume-comparison__none">本场暂无验证通过的简历技能。</p>
      </section>

      <section
        class="resume-comparison__column resume-comparison__column--danger"
        data-testid="resume-comparison-weakness"
      >
        <header class="resume-comparison__column-head">
          <span class="resume-comparison__icon" aria-hidden="true">
            <el-icon :size="18"><WarningFilled /></el-icon>
          </span>
          <div>
            <h3>表现偏弱 / 建议巩固</h3>
            <p>{{ split.resumeWeaknesses.length }} 条</p>
          </div>
        </header>
        <ul v-if="split.resumeWeaknesses.length > 0" class="resume-comparison__list">
          <li v-for="item in split.resumeWeaknesses" :key="item">{{ item }}</li>
        </ul>
        <p v-else class="resume-comparison__none">本场暂无需要巩固的简历技能。</p>
      </section>
    </div>
  </GlassPanel>
</template>

<style scoped>
.resume-comparison {
  display: flex;
  flex-direction: column;
}

.resume-comparison__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-3);
  padding: var(--space-4) var(--space-5) var(--space-3);
  border-bottom: 1px solid rgba(255, 255, 255, 0.46);
}

.resume-comparison__eyebrow {
  color: var(--color-primary);
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.18em;
}

.resume-comparison__title {
  margin-top: 2px;
  font-size: var(--font-size-md);
  font-weight: 700;
}

.resume-comparison__desc {
  margin-top: 2px;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  line-height: 1.55;
}

.resume-comparison__source {
  flex: none;
  max-width: 46%;
  overflow-wrap: anywhere;
  padding: 4px 10px;
  border: 1px solid rgba(255, 255, 255, 0.6);
  border-radius: var(--radius-pill);
  background: rgba(255, 255, 255, 0.38);
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
  text-align: right;
}

.resume-comparison__grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--space-4);
  padding: var(--space-4) var(--space-5) var(--space-5);
}

.resume-comparison__column {
  display: flex;
  flex-direction: column;
  min-width: 0;
  gap: var(--space-3);
  padding: var(--space-4);
  border: 1px solid var(--glass-border);
  border-radius: var(--radius-md);
  background: rgba(255, 255, 255, 0.36);
}

.resume-comparison__column--success {
  border-color: rgba(22, 163, 74, 0.24);
  background: rgba(240, 253, 244, 0.5);
}

.resume-comparison__column--danger {
  border-color: rgba(220, 38, 38, 0.22);
  background: rgba(254, 242, 242, 0.5);
}

.resume-comparison__column-head {
  display: flex;
  align-items: center;
  gap: var(--space-2);
}

.resume-comparison__icon {
  display: grid;
  flex: none;
  place-items: center;
  width: 32px;
  height: 32px;
  border-radius: 10px;
  background: rgba(22, 163, 74, 0.12);
  color: var(--color-success);
}

.resume-comparison__column--danger .resume-comparison__icon {
  background: rgba(220, 38, 38, 0.1);
  color: var(--color-danger);
}

.resume-comparison__column-head h3 {
  font-size: var(--font-size-sm);
  font-weight: 700;
}

.resume-comparison__column-head p {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.resume-comparison__list {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  margin: 0;
  padding-left: 18px;
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
  line-height: 1.65;
  overflow-wrap: anywhere;
}

.resume-comparison__none {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  line-height: 1.6;
}

.resume-comparison__empty {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  margin: var(--space-4) var(--space-5) var(--space-5);
  padding: var(--space-4);
  border: 1px dashed var(--glass-border-strong);
  border-radius: var(--radius-md);
  background: rgba(255, 255, 255, 0.28);
  color: var(--color-text-tertiary);
  font-size: var(--font-size-sm);
}

@media (max-width: 720px) {
  .resume-comparison__head {
    flex-direction: column;
  }

  .resume-comparison__source {
    max-width: 100%;
    text-align: left;
  }

  .resume-comparison__grid {
    grid-template-columns: 1fr;
  }
}
</style>
