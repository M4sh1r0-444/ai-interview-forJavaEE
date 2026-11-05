<script setup lang="ts">
import { computed } from 'vue'
import { Refresh } from '@element-plus/icons-vue'

import GlassPanel from '@/components/common/GlassPanel.vue'
import type { ResumeStatus } from '@/types/resume'
import { resumeStatusMeta } from '@/utils/resume'

/**
 * 分析中/排队中面板（简历前端计划 §4.2.2）：动画进度、已等待秒数、60s 超时提示。
 * 只负责展示与派发刷新/返回事件，轮询与请求由 ResumeDetailView 编排。
 */
const props = withDefaults(
  defineProps<{
    status?: ResumeStatus | null
    elapsedMs?: number
    timeout?: boolean
    refreshing?: boolean
  }>(),
  {
    status: null,
    elapsedMs: 0,
    timeout: false,
    refreshing: false,
  },
)

defineEmits<{
  refresh: []
  back: []
}>()

const elapsedSeconds = computed(() => Math.floor(Math.max(0, props.elapsedMs) / 1000))
const meta = computed(() => resumeStatusMeta(props.status))
const title = computed(() =>
  props.status === 'PENDING' ? '已排队，等待开始分析' : '正在解析并分析简历',
)
</script>

<template>
  <GlassPanel tone="strong" class="analysis-progress" data-testid="resume-analysis-progress">
    <div class="analysis-progress__head">
      <span class="analysis-progress__pulse" aria-hidden="true" />
      <div class="analysis-progress__copy">
        <p class="analysis-progress__eyebrow">RESUME ANALYSIS</p>
        <h2 class="analysis-progress__title">{{ title }}</h2>
        <p class="analysis-progress__desc">
          先做 PII 脱敏与结构化抽取，再进行六维评分与建议生成；mock 环境下通常几秒内完成。
        </p>
      </div>
      <el-tag type="warning" effect="light" round class="analysis-progress__tag">
        {{ meta.label }}
      </el-tag>
    </div>

    <div
      class="analysis-progress__bar"
      :class="{ 'analysis-progress__bar--timeout': timeout }"
      aria-hidden="true"
    >
      <span />
    </div>

    <div class="analysis-progress__meta" aria-live="polite">
      <span>
        已等待
        <strong>{{ elapsedSeconds }}</strong>
        秒
      </span>
      <span v-if="timeout">已超过 60 秒仍未完成，可稍后刷新查看结果。</span>
      <span v-else>页面每 2 秒自动刷新一次，最长等待 60 秒。</span>
    </div>

    <div class="analysis-progress__actions">
      <el-button :icon="Refresh" :loading="refreshing" @click="$emit('refresh')">
        立即刷新
      </el-button>
      <el-button text @click="$emit('back')">返回简历列表</el-button>
      <span class="analysis-progress__hint">分析进行中，暂不能重新分析。</span>
    </div>
  </GlassPanel>
</template>

<style scoped>
.analysis-progress {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
}

.analysis-progress__head {
  display: flex;
  align-items: flex-start;
  gap: var(--space-3);
}

.analysis-progress__pulse {
  position: relative;
  flex: none;
  width: 12px;
  height: 12px;
  margin-top: 6px;
  border-radius: 50%;
  background: var(--color-warning);
}

.analysis-progress__pulse::after {
  position: absolute;
  inset: -6px;
  border: 1px solid var(--color-warning);
  border-radius: 50%;
  content: '';
  animation: analysis-progress-pulse 1.6s ease-out infinite;
}

.analysis-progress__copy {
  min-width: 0;
}

.analysis-progress__eyebrow {
  color: var(--color-warning);
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.18em;
}

.analysis-progress__title {
  margin-top: 2px;
  font-size: var(--font-size-lg);
  font-weight: 700;
  line-height: 1.35;
}

.analysis-progress__desc {
  margin-top: 2px;
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
  line-height: 1.65;
}

.analysis-progress__tag {
  flex: none;
  margin-left: auto;
}

.analysis-progress__bar {
  position: relative;
  overflow: hidden;
  height: 8px;
  border-radius: var(--radius-pill);
  background: rgba(217, 119, 6, 0.14);
}

.analysis-progress__bar span {
  position: absolute;
  top: 0;
  left: 0;
  width: 36%;
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, rgba(217, 119, 6, 0.45), var(--color-warning));
  animation: analysis-progress-slide 1.5s ease-in-out infinite;
}

.analysis-progress__bar--timeout {
  background: rgba(100, 116, 139, 0.18);
}

.analysis-progress__bar--timeout span {
  width: 100%;
  background: var(--color-text-tertiary);
  opacity: 0.45;
  animation: none;
}

.analysis-progress__meta {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2) var(--space-4);
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  line-height: 1.6;
  font-variant-numeric: tabular-nums;
}

.analysis-progress__meta strong {
  color: var(--color-warning);
  font-weight: 700;
}

.analysis-progress__actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--space-2);
}

.analysis-progress__hint {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

@keyframes analysis-progress-slide {
  0% {
    transform: translateX(-110%);
  }

  100% {
    transform: translateX(320%);
  }
}

@keyframes analysis-progress-pulse {
  0% {
    opacity: 0.7;
    transform: scale(0.6);
  }

  100% {
    opacity: 0;
    transform: scale(1.25);
  }
}

@media (max-width: 640px) {
  .analysis-progress__head {
    flex-wrap: wrap;
  }

  .analysis-progress__tag {
    margin-left: 0;
  }
}

@media (prefers-reduced-motion: reduce) {
  .analysis-progress__bar span,
  .analysis-progress__pulse::after {
    animation: none;
  }

  .analysis-progress__bar span {
    width: 100%;
    opacity: 0.55;
  }
}
</style>
