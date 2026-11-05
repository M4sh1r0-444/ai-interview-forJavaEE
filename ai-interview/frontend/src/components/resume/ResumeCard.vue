<script setup lang="ts">
import { computed } from 'vue'

import ResumeStatusTag from '@/components/resume/ResumeStatusTag.vue'
import type { ResumeItemVO } from '@/types/resume'
import { formatDateTime } from '@/utils/format'
import { canSetActiveResume, isResumeProcessing } from '@/utils/resume'
import { scoreTone } from '@/utils/score'

const props = withDefaults(
  defineProps<{
    resume: ResumeItemVO
    pendingAction?: 'active' | 'delete' | 'reanalyze' | null
    disabled?: boolean
  }>(),
  {
    pendingAction: null,
    disabled: false,
  },
)

defineEmits<{
  detail: []
  active: []
  reupload: []
  reanalyze: []
  delete: []
}>()

const processing = computed(() => isResumeProcessing(props.resume.status))
const canActivate = computed(() => canSetActiveResume(props.resume.status))
const canReanalyze = computed(
  () => props.resume.status === 'ANALYZED' || props.resume.status === 'FAILED',
)
const canReupload = computed(() => props.resume.status === 'FAILED')
const showScore = computed(
  () => props.resume.status === 'ANALYZED' && props.resume.overallScore != null,
)
const roundedScore = computed(() =>
  props.resume.overallScore == null ? '—' : String(Math.round(props.resume.overallScore)),
)
const toneClass = computed(() => `resume-card__score--${scoreTone(props.resume.overallScore)}`)
const actionsDisabled = computed(() => props.disabled || props.pendingAction != null)
const positionText = computed(
  () =>
    props.resume.positionName ||
    (props.resume.positionId != null ? `岗位 #${props.resume.positionId}` : '通用分析'),
)
const failureHint = computed(() => {
  if (props.resume.status !== 'FAILED') return ''
  return '解析或分析失败，可重新上传或重新分析'
})
</script>

<template>
  <article class="resume-card" data-testid="resume-card" :data-resume-id="resume.id">
    <div class="resume-card__main">
      <span class="resume-card__type" aria-hidden="true">{{ resume.fileType }}</span>

      <div class="resume-card__body">
        <div class="resume-card__title-row">
          <h3 class="resume-card__name" :title="resume.fileName">{{ resume.fileName }}</h3>
          <span class="resume-card__status" data-testid="resume-status">
            <ResumeStatusTag :status="resume.status" size="small" />
          </span>
          <el-tag
            v-if="resume.isActive"
            type="primary"
            effect="plain"
            round
            size="small"
            data-testid="resume-active"
          >
            默认
          </el-tag>
        </div>

        <p class="resume-card__meta">
          <span>{{ positionText }}</span>
          <span class="resume-card__dot" aria-hidden="true">·</span>
          <span>{{ formatDateTime(resume.createdAt) }}</span>
        </p>

        <p v-if="failureHint" class="resume-card__failure">{{ failureHint }}</p>

        <div v-if="processing" class="resume-card__analyzing" aria-live="polite">
          <span class="resume-card__progress" aria-hidden="true">
            <span class="resume-card__progress-bar" />
          </span>
          <span>正在分析，列表会自动刷新</span>
        </div>
      </div>

      <div
        v-if="showScore"
        class="resume-card__score"
        :class="toneClass"
        data-testid="resume-score"
        :aria-label="`总分 ${roundedScore} 分`"
      >
        <strong>{{ roundedScore }}</strong>
        <span>分</span>
      </div>
    </div>

    <div class="resume-card__actions">
      <el-button
        text
        type="primary"
        size="small"
        :disabled="actionsDisabled"
        data-testid="resume-action-detail"
        @click="$emit('detail')"
      >
        查看详情
      </el-button>
      <el-button
        v-if="canActivate"
        text
        type="primary"
        size="small"
        :loading="pendingAction === 'active'"
        :disabled="actionsDisabled || resume.isActive"
        data-testid="resume-action-active"
        @click="$emit('active')"
      >
        {{ resume.isActive ? '当前默认' : '设为默认' }}
      </el-button>
      <el-button
        v-if="canReupload"
        text
        type="primary"
        size="small"
        :disabled="actionsDisabled"
        data-testid="resume-action-reupload"
        @click="$emit('reupload')"
      >
        重新上传
      </el-button>
      <el-button
        v-if="canReanalyze"
        text
        type="warning"
        size="small"
        :loading="pendingAction === 'reanalyze'"
        :disabled="actionsDisabled"
        data-testid="resume-action-reanalyze"
        @click="$emit('reanalyze')"
      >
        重新分析
      </el-button>
      <el-button
        text
        type="danger"
        size="small"
        :loading="pendingAction === 'delete'"
        :disabled="actionsDisabled"
        data-testid="resume-action-delete"
        @click="$emit('delete')"
      >
        删除
      </el-button>
    </div>
  </article>
</template>

<style scoped>
.resume-card {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  padding: var(--space-4);
  border: 1px solid var(--glass-border);
  border-radius: var(--radius-lg);
  background: var(--glass-bg-subtle);
  box-shadow: 0 1px 0 rgba(255, 255, 255, 0.55) inset;
  transition:
    transform var(--transition-fast),
    box-shadow var(--transition-fast);
}

.resume-card:hover {
  transform: translateY(-2px);
  box-shadow: var(--shadow-card);
}

.resume-card__main {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  align-items: center;
  gap: var(--space-3);
  min-width: 0;
}

.resume-card__type {
  display: grid;
  flex: none;
  place-items: center;
  width: 46px;
  height: 46px;
  border-radius: var(--radius-md);
  background: var(--color-primary-light);
  color: var(--color-primary);
  font-size: 10px;
  font-weight: 800;
  letter-spacing: 0.04em;
}

.resume-card__body {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}

.resume-card__title-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--space-2);
  min-width: 0;
}

.resume-card__name {
  display: -webkit-box;
  min-width: 0;
  max-width: 100%;
  overflow: hidden;
  color: var(--color-text);
  font-size: var(--font-size-md);
  font-weight: 700;
  line-height: 1.4;
  overflow-wrap: anywhere;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  line-clamp: 2;
}

.resume-card__status {
  display: inline-flex;
  flex: none;
}

.resume-card__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.resume-card__dot {
  color: var(--color-border-strong);
}

.resume-card__failure {
  color: var(--color-danger);
  font-size: var(--font-size-xs);
  line-height: 1.6;
}

.resume-card__analyzing {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  color: var(--color-warning);
  font-size: var(--font-size-xs);
}

.resume-card__progress {
  position: relative;
  display: block;
  flex: none;
  overflow: hidden;
  width: 92px;
  height: 5px;
  border-radius: var(--radius-pill);
  background: rgba(217, 119, 6, 0.16);
}

.resume-card__progress-bar {
  position: absolute;
  top: 0;
  left: 0;
  width: 42%;
  height: 100%;
  border-radius: inherit;
  background: var(--color-warning);
  animation: resume-progress 1.4s ease-in-out infinite;
}

.resume-card__score {
  --score-color: var(--color-danger);
  display: flex;
  flex: none;
  align-items: baseline;
  gap: 2px;
  color: var(--score-color);
  font-variant-numeric: tabular-nums;
}

.resume-card__score--warning {
  --score-color: var(--color-warning);
}

.resume-card__score--primary {
  --score-color: var(--color-primary);
}

.resume-card__score--success {
  --score-color: var(--color-success);
}

.resume-card__score strong {
  font-size: 26px;
  font-weight: 800;
  letter-spacing: -0.02em;
}

.resume-card__score span {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.resume-card__actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: var(--space-1);
  padding-top: var(--space-2);
  border-top: 1px solid rgba(255, 255, 255, 0.5);
}

.resume-card__actions :deep(.el-button.is-disabled),
.resume-card__actions :deep(.el-button.is-disabled:hover) {
  color: var(--color-text-tertiary);
  opacity: 0.65;
}

@keyframes resume-progress {
  0% {
    transform: translateX(-60%);
  }
  100% {
    transform: translateX(240%);
  }
}

@media (max-width: 640px) {
  .resume-card__main {
    grid-template-columns: auto minmax(0, 1fr);
    align-items: start;
  }

  .resume-card__score {
    grid-column: 1 / -1;
    justify-content: flex-end;
  }

  .resume-card__actions {
    justify-content: flex-start;
  }
}

@media (prefers-reduced-motion: reduce) {
  .resume-card,
  .resume-card:hover {
    transform: none;
    transition: none;
  }

  .resume-card__progress-bar {
    animation: none;
    width: 100%;
    opacity: 0.6;
  }
}
</style>
