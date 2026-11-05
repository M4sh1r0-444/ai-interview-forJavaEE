<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowRight, Refresh } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'

import { errorMessage, isBizError } from '@/api/http'
import {
  deleteResume,
  getResume,
  getResumeAnalysis,
  reanalyzeResume,
  setActiveResume,
} from '@/api/resume'
import AppPageHeader from '@/components/common/AppPageHeader.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import ErrorState from '@/components/common/ErrorState.vue'
import GlassPanel from '@/components/common/GlassPanel.vue'
import LoadingSkeleton from '@/components/common/LoadingSkeleton.vue'
import ResumeAnalysisProgress from '@/components/resume/ResumeAnalysisProgress.vue'
import ResumeRadarChart from '@/components/resume/ResumeRadarChart.vue'
import ResumeScorePanel from '@/components/resume/ResumeScorePanel.vue'
import ResumeStatusTag from '@/components/resume/ResumeStatusTag.vue'
import ResumeSuggestionGroup from '@/components/resume/ResumeSuggestionGroup.vue'
import { useResumePolling } from '@/composables/useResumePolling'
import { BUSINESS_CODE } from '@/types/api'
import type { ResumeDigestExperienceVO, ResumeDetailVO } from '@/types/resume'
import { formatDateTime } from '@/utils/format'
import {
  canReanalyzeResume,
  canSetActiveResume,
  formatFileSize,
  isResumeProcessing,
  resumeFailureKind,
  stripResumeFailPrefix,
} from '@/utils/resume'

/**
 * 简历分析详情（简历前端计划 §4.2 / RF3-1~RF3-4）：
 * - 以 R-03 为唯一事实源，进入页面立即请求后按 2s 串行轮询，ANALYZED/FAILED 停止；
 * - ANALYZED 但 analysis 缺席时补调一次 R-04，返回 10006 则继续轮询；
 * - FAILED 按 `[PARSE]`/`[AI]` 前缀决定主按钮（重传/重分析）；
 * - 重分析 R-05 后清空旧结果并重新轮询，10006 视为“正在分析”；
 * - 40401 显示空态，网络错误保留已有内容并就地提示。
 * 所有后端文本使用文本插值，不使用 v-html，不展示联系方式。
 */

type ActionKey = 'active' | 'reanalyze' | 'delete'

const route = useRoute()
const router = useRouter()

const resumeId = computed(() => {
  const parsed = Number(route.params.id)
  return Number.isInteger(parsed) && parsed > 0 ? parsed : 0
})

const detail = ref<ResumeDetailVO | null>(null)
const loading = ref(true)
const loadError = ref<unknown>(null)
const syncError = ref('')
const pollTimeout = ref(false)
const actionError = ref('')
const actionErrorTrace = ref('')
const analysisWarning = ref('')
const analysisLoading = ref(false)
const busyAction = ref<ActionKey | null>(null)
const refreshing = ref(false)
const digestOpen = ref<string[]>([])

let manualController: AbortController | null = null
let manualSeq = 0
let analysisController: AbortController | null = null
/** 每个 ANALYZED 周期最多补拉一次 R-04（计划 §4.2.1）。 */
let analysisAttempted = false
/** R-04 已成功或明确失败：结束“缺 analysis”的继续轮询。 */
let analysisSettled = false

const status = computed(() => detail.value?.status ?? null)
const analysis = computed(() => detail.value?.analysis ?? null)
const isProcessing = computed(() => isResumeProcessing(status.value))
const isAnalyzed = computed(() => status.value === 'ANALYZED')
const isFailed = computed(() => status.value === 'FAILED')
const failureKind = computed(() => resumeFailureKind(detail.value?.failReason))
const failureText = computed(() => {
  const reason = stripResumeFailPrefix(detail.value?.failReason)
  if (reason) return reason
  if (failureKind.value === 'PARSE') {
    return '文件已收到，但未能抽取到有效文本；请确认是文本型 PDF/DOCX/MD/TXT 后重新上传。'
  }
  if (failureKind.value === 'AI') {
    return '文本解析成功，但 AI 分析未能完成，可重新发起分析。'
  }
  return '简历处理失败，可重新上传或重新分析。'
})
const failureTagType = computed<'danger' | 'warning'>(() =>
  failureKind.value === 'PARSE' ? 'danger' : 'warning',
)
const failureTagText = computed(() => {
  if (failureKind.value === 'PARSE') return '[PARSE]'
  if (failureKind.value === 'AI') return '[AI]'
  // 历史数据可能没有前缀：不猜测失败类型，也不伪装成 [AI]。
  return '未知原因'
})
const failureTitle = computed(() => {
  if (failureKind.value === 'PARSE') return '解析失败'
  if (failureKind.value === 'AI') return '分析失败'
  return '处理失败'
})
const failureHint = computed(() => {
  if (failureKind.value === 'PARSE') {
    return '解析类失败通常与文件本身有关：优先重新上传文本型文件；仍要重试时可发起重新分析。'
  }
  if (failureKind.value === 'AI') {
    return '分析类失败可先重新分析；若仍失败，再考虑更换或重新上传简历文件。'
  }
  return '未能识别失败类型，可先重新分析；若仍失败，再重新上传简历文件。'
})
const primaryIsReanalyze = computed(() => failureKind.value !== 'PARSE')

const notFound = computed(
  () => isBizError(loadError.value) && loadError.value.code === BUSINESS_CODE.NOT_FOUND,
)
const errorText = computed(() => errorMessage(loadError.value, '简历加载失败，请稍后重试'))
const errorCode = computed(() => (isBizError(loadError.value) ? loadError.value.code : undefined))
const errorTrace = computed(() =>
  isBizError(loadError.value) ? (loadError.value.traceId ?? '') : '',
)
const analysisFallbackText = computed(() => {
  if (analysisWarning.value) return analysisWarning.value
  if (pollTimeout.value) {
    return '已等待超过 60 秒仍未返回分析结果，可稍后刷新或重新分析。'
  }
  return '简历状态为已分析，但分析结果尚未返回；页面会自动重试，也可手动刷新。'
})

const positionText = computed(
  () =>
    detail.value?.positionName ||
    (detail.value?.positionId != null ? `岗位 #${detail.value.positionId}` : '通用分析'),
)
const fileSizeText = computed(() => formatFileSize(detail.value?.fileSize))
const canActivate = computed(
  () => canSetActiveResume(status.value) && detail.value?.isActive !== true,
)
const canReanalyze = computed(() => canReanalyzeResume(status.value) && busyAction.value == null)

const strengths = computed(() => analysis.value?.strengths ?? [])
const digest = computed(() => detail.value?.digest ?? null)
const digestSkills = computed(() => digest.value?.skills ?? [])
const digestProjects = computed(() => digest.value?.projects ?? [])
const digestExperiences = computed(() => digest.value?.experiences ?? [])
const digestEducation = computed(() => digest.value?.education ?? null)
const educationText = computed(() => {
  const education = digestEducation.value
  if (!education) return ''
  return (
    [education.degree, education.major]
      .filter((item): item is string => Boolean(item))
      .join(' · ') || '未识别到教育信息'
  )
})
const hasDigest = computed(
  () =>
    digestSkills.value.length > 0 ||
    digestProjects.value.length > 0 ||
    digestExperiences.value.length > 0 ||
    Boolean(digestEducation.value),
)

const pageDescription = computed(() => {
  if (isProcessing.value) return '简历正在分析，页面每 2 秒自动刷新状态，最长等待 60 秒。'
  if (isFailed.value) return '查看失败原因，并按失败类型重新上传或重新发起分析。'
  if (isAnalyzed.value) return '查看脱敏解析、六维评分与按风险分级的改进建议。'
  return '查看简历的脱敏解析、六维评分与分级改进建议。'
})

const {
  isPolling,
  elapsedMs,
  start: startPolling,
  stop: stopPolling,
  refreshNow,
} = useResumePolling<ResumeDetailVO>({
  fetcher: (signal) => getResume(resumeId.value, signal),
  shouldContinue: (value) =>
    isResumeProcessing(value.status) ||
    (value.status === 'ANALYZED' && !value.analysis && !analysisSettled),
  onData: (value) => {
    loading.value = false
    loadError.value = null
    syncError.value = ''
    applyDetail(value)
  },
  onError: (cause, info) => {
    loading.value = false
    if (info.fatal) {
      handleFatalError(cause)
      return
    }
    if (!detail.value) {
      loadError.value = cause
      return
    }
    syncError.value = errorMessage(cause, '同步失败，正在重试')
  },
  onTimeout: () => {
    pollTimeout.value = true
  },
  intervalMs: 2000,
  maxDurationMs: 60_000,
  maxConsecutiveErrors: 3,
})

function cancelAnalysis(): void {
  analysisController?.abort()
  analysisController = null
  analysisLoading.value = false
}

function resetAnalysisState(): void {
  cancelAnalysis()
  analysisAttempted = false
  analysisSettled = false
  analysisWarning.value = ''
}

function handleFatalError(cause: unknown): void {
  stopPolling()
  cancelAnalysis()
  detail.value = null
  loadError.value = cause
}

function applyDetail(value: ResumeDetailVO): void {
  detail.value = value

  if (value.status === 'ANALYZED') {
    pollTimeout.value = false
    if (value.analysis) {
      analysisSettled = true
      analysisWarning.value = ''
      cancelAnalysis()
      stopPolling()
      return
    }
    if (!analysisSettled) void ensureAnalysis(value.id)
    return
  }

  if (isResumeProcessing(value.status)) {
    resetAnalysisState()
    if (!isPolling.value) startPolling()
    return
  }

  // FAILED：停止轮询，交给失败态展示
  resetAnalysisState()
  pollTimeout.value = false
  stopPolling()
}

/**
 * ANALYZED 但 analysis 缺席时补调一次 R-04：
 * 成功则合并结果并停止轮询；10006 保持轮询；其余错误给出页面内 warning。
 */
async function ensureAnalysis(id: number): Promise<void> {
  if (analysisAttempted) return
  analysisAttempted = true
  analysisLoading.value = true
  analysisWarning.value = ''
  analysisController?.abort()
  const controller = new AbortController()
  analysisController = controller

  try {
    const value = await getResumeAnalysis(id, controller.signal)
    if (controller.signal.aborted || resumeId.value !== id) return
    if (detail.value?.status !== 'ANALYZED') return
    detail.value = { ...detail.value, analysis: value }
    analysisSettled = true
    analysisWarning.value = ''
    pollTimeout.value = false
    stopPolling()
  } catch (cause) {
    if (controller.signal.aborted || resumeId.value !== id) return
    if (isBizError(cause) && cause.code === BUSINESS_CODE.RESUME_NOT_READY) {
      // 结果仍在写入：继续保持 2s 轮询（最多一次补拉）
      if (!isPolling.value) startPolling()
      return
    }
    analysisSettled = true
    analysisWarning.value = errorMessage(cause, '分析结果暂时不可用，可稍后刷新或重新分析')
    stopPolling()
  } finally {
    if (resumeId.value === id) analysisLoading.value = false
  }
}

async function reload(options: { silent?: boolean } = {}): Promise<void> {
  if (!resumeId.value) return
  if (!options.silent) {
    refreshing.value = true
    pollTimeout.value = false
    syncError.value = ''
    actionError.value = ''
    actionErrorTrace.value = ''
  }

  if (isPolling.value) {
    try {
      await refreshNow()
    } finally {
      refreshing.value = false
    }
    return
  }

  const id = resumeId.value
  const seq = ++manualSeq
  manualController?.abort()
  const controller = new AbortController()
  manualController = controller

  try {
    const value = await getResume(id, controller.signal)
    if (seq !== manualSeq || controller.signal.aborted || resumeId.value !== id) return
    loadError.value = null
    syncError.value = ''
    applyDetail(value)
  } catch (cause) {
    if (seq !== manualSeq || controller.signal.aborted || resumeId.value !== id) return
    if (isBizError(cause) && cause.code === BUSINESS_CODE.NOT_FOUND) {
      detail.value = null
      stopPolling()
      cancelAnalysis()
      loadError.value = cause
      return
    }
    if (detail.value) syncError.value = errorMessage(cause, '同步失败，请稍后重试')
    else loadError.value = cause
  } finally {
    if (seq === manualSeq) refreshing.value = false
  }
}

async function handleSetActive(): Promise<void> {
  if (!detail.value || busyAction.value || !canActivate.value) return
  busyAction.value = 'active'
  actionError.value = ''
  actionErrorTrace.value = ''
  try {
    await setActiveResume(resumeId.value)
    ElMessage.success('已设为默认简历')
    await reload({ silent: true })
  } catch (cause) {
    actionError.value = errorMessage(cause, '设为默认失败，请稍后重试')
    actionErrorTrace.value = isBizError(cause) ? (cause.traceId ?? '') : ''
    if (
      isBizError(cause) &&
      (cause.code === BUSINESS_CODE.VALIDATION_FAILED || cause.code === BUSINESS_CODE.NOT_FOUND)
    ) {
      await reload({ silent: true })
    }
  } finally {
    busyAction.value = null
  }
}

async function handleReanalyze(): Promise<void> {
  if (!detail.value || busyAction.value || !canReanalyzeResume(status.value)) return
  try {
    await ElMessageBox.confirm(
      `重新分析会覆盖「${detail.value.fileName}」当前的分析结果，确认继续？`,
      '重新分析简历',
      {
        type: 'warning',
        confirmButtonText: '重新分析',
        cancelButtonText: '取消',
      },
    )
  } catch {
    return
  }

  busyAction.value = 'reanalyze'
  actionError.value = ''
  actionErrorTrace.value = ''
  pollTimeout.value = false
  syncError.value = ''
  try {
    const result = await reanalyzeResume(resumeId.value)
    resetAnalysisState()
    detail.value = {
      ...detail.value,
      status: result.status ?? 'ANALYZING',
      failReason: null,
      analysis: null,
      profile: null,
      digest: null,
    }
    ElMessage.success('已重新发起分析')
    stopPolling()
    startPolling()
  } catch (cause) {
    if (isBizError(cause) && cause.code === BUSINESS_CODE.RESUME_NOT_READY) {
      ElMessage.info('该简历正在分析中，已开始刷新状态')
      resetAnalysisState()
      detail.value = {
        ...detail.value,
        status: 'ANALYZING',
        failReason: null,
        analysis: null,
      }
      stopPolling()
      startPolling()
    } else if (isBizError(cause) && cause.code === BUSINESS_CODE.NOT_FOUND) {
      handleFatalError(cause)
    } else {
      actionError.value = errorMessage(cause, '重新分析失败，请稍后重试')
      actionErrorTrace.value = isBizError(cause) ? (cause.traceId ?? '') : ''
    }
  } finally {
    busyAction.value = null
  }
}

async function handleDelete(): Promise<void> {
  if (!detail.value || busyAction.value) return
  try {
    await ElMessageBox.confirm(
      `确认删除简历「${detail.value.fileName}」？删除后历史面试报告仍保留，但简历列表和新面试不可再引用该简历。`,
      '删除简历',
      {
        type: 'warning',
        confirmButtonText: '删除',
        cancelButtonText: '取消',
        confirmButtonClass: 'el-button--danger',
      },
    )
  } catch {
    return
  }

  busyAction.value = 'delete'
  actionError.value = ''
  actionErrorTrace.value = ''
  try {
    await deleteResume(resumeId.value)
    ElMessage.success('简历已删除')
    stopPolling()
    cancelAnalysis()
    await router.replace({ name: 'resumes' })
  } catch (cause) {
    actionError.value = errorMessage(cause, '删除简历失败，请稍后重试')
    actionErrorTrace.value = isBizError(cause) ? (cause.traceId ?? '') : ''
    if (isBizError(cause) && cause.code === BUSINESS_CODE.NOT_FOUND) {
      handleFatalError(cause)
    }
  } finally {
    busyAction.value = null
  }
}

function handleReupload(): void {
  void router.push({ name: 'resumes', query: { focus: 'upload' } })
}

function goList(): void {
  void router.push({ name: 'resumes' })
}

function goSetup(): void {
  const positionId = detail.value?.positionId
  void router.push({
    name: 'interview-setup',
    query: positionId != null ? { positionId: String(positionId) } : undefined,
  })
}

function experienceText(experience: ResumeDigestExperienceVO): string {
  const parts: string[] = []
  if (experience.org) parts.push(experience.org)
  if (experience.role) parts.push(experience.role)
  if (experience.months != null) parts.push(`约 ${experience.months} 个月`)
  return parts.join(' · ') || '未命名经历'
}

function resetForId(id: number): void {
  stopPolling()
  manualSeq += 1
  manualController?.abort()
  manualController = null
  resetAnalysisState()
  detail.value = null
  loadError.value = null
  syncError.value = ''
  pollTimeout.value = false
  actionError.value = ''
  actionErrorTrace.value = ''
  busyAction.value = null
  digestOpen.value = []
  loading.value = id > 0
}

watch(
  resumeId,
  (id) => {
    resetForId(id)
    if (id > 0) startPolling()
    else loading.value = false
  },
  { immediate: true },
)

onBeforeUnmount(() => {
  stopPolling()
  manualSeq += 1
  manualController?.abort()
  cancelAnalysis()
})
</script>

<template>
  <div class="resume-detail-page" data-testid="resume-detail">
    <AppPageHeader title="简历分析" :description="pageDescription" show-back back-to="/resumes">
      <template #actions>
        <el-button
          v-if="detail"
          :icon="Refresh"
          :loading="refreshing"
          data-testid="resume-detail-refresh"
          @click="reload()"
        >
          刷新
        </el-button>
      </template>
    </AppPageHeader>

    <div v-if="!resumeId" class="resume-detail__state">
      <ErrorState
        title="简历编号无效"
        message="当前地址中的简历编号无法识别，请从简历管理页重新进入。"
        :show-retry="false"
      >
        <template #actions>
          <el-button type="primary" @click="goList">返回简历列表</el-button>
        </template>
      </ErrorState>
    </div>

    <div v-else-if="loading && !detail" class="resume-detail__state">
      <LoadingSkeleton type="card" :rows="3" />
      <LoadingSkeleton type="chart" />
    </div>

    <div v-else-if="notFound" class="resume-detail__state" data-testid="resume-not-found">
      <GlassPanel :padded="false">
        <EmptyState
          title="简历不存在或已删除"
          description="该简历可能已被删除，或不属于当前账号；请返回简历管理页查看其他简历。"
          action-text="返回简历列表"
          @action="goList"
        />
      </GlassPanel>
    </div>

    <div v-else-if="loadError && !detail" class="resume-detail__state">
      <ErrorState
        title="简历加载失败"
        :message="errorText"
        :code="errorCode"
        :trace-id="errorTrace"
        @retry="reload()"
      >
        <template #actions>
          <el-button @click="goList">返回简历列表</el-button>
        </template>
      </ErrorState>
    </div>

    <template v-else-if="detail">
      <div v-if="syncError || actionError" class="resume-detail__notices">
        <el-alert v-if="syncError" type="error" title="同步失败" show-icon :closable="false">
          <div class="resume-detail__notice-line">
            <span>{{ syncError }}</span>
            <el-button link type="primary" size="small" :loading="refreshing" @click="reload()">
              立即重试
            </el-button>
          </div>
        </el-alert>
        <el-alert
          v-if="actionError"
          type="error"
          :title="actionError"
          :description="actionErrorTrace ? `traceId：${actionErrorTrace}` : ''"
          show-icon
          closable
          @close="actionError = ''"
        />
      </div>

      <GlassPanel
        tone="strong"
        class="resume-hero"
        :padded="false"
        data-testid="resume-detail-overview"
      >
        <div class="resume-hero__main">
          <div class="resume-hero__meta">
            <p class="resume-hero__eyebrow">RESUME ANALYSIS</p>
            <h2 class="resume-hero__title" :title="detail.fileName">{{ detail.fileName }}</h2>
            <div class="resume-hero__tags">
              <span data-testid="resume-detail-status">
                <ResumeStatusTag :status="detail.status" size="small" />
              </span>
              <el-tag v-if="detail.isActive" type="primary" effect="plain" round size="small">
                默认简历
              </el-tag>
              <el-tag size="small" effect="plain" round>{{ positionText }}</el-tag>
              <el-tag size="small" effect="plain" round>{{ detail.fileType }}</el-tag>
            </div>
            <div class="resume-hero__facts">
              <span>{{ fileSizeText }}</span>
              <span v-if="detail.charCount != null">已解析 {{ detail.charCount }} 字</span>
              <span>上传于 {{ formatDateTime(detail.createdAt) }}</span>
              <span v-if="detail.updatedAt">更新于 {{ formatDateTime(detail.updatedAt) }}</span>
            </div>
          </div>

          <div class="resume-hero__actions">
            <template v-if="isAnalyzed">
              <el-button
                :loading="busyAction === 'active'"
                :disabled="!canActivate"
                data-testid="resume-active"
                @click="handleSetActive"
              >
                {{ detail.isActive ? '当前默认' : '设为默认' }}
              </el-button>
              <el-button
                :loading="busyAction === 'reanalyze'"
                :disabled="!canReanalyze"
                data-testid="resume-reanalyze"
                @click="handleReanalyze"
              >
                重新分析
              </el-button>
              <el-button
                type="danger"
                plain
                :loading="busyAction === 'delete'"
                data-testid="resume-delete"
                @click="handleDelete"
              >
                删除
              </el-button>
            </template>
            <template v-else-if="isFailed">
              <el-button
                type="danger"
                plain
                :loading="busyAction === 'delete'"
                data-testid="resume-delete"
                @click="handleDelete"
              >
                删除
              </el-button>
            </template>
            <template v-else>
              <el-button :icon="Refresh" :loading="refreshing" @click="reload()">刷新</el-button>
            </template>
          </div>
        </div>
      </GlassPanel>

      <template v-if="isProcessing">
        <ResumeAnalysisProgress
          :status="status"
          :elapsed-ms="elapsedMs"
          :timeout="pollTimeout"
          :refreshing="refreshing"
          @refresh="reload()"
          @back="goList"
        />
      </template>

      <template v-else-if="isFailed">
        <GlassPanel class="resume-failure" :padded="false" data-testid="resume-failure">
          <header class="panel-head">
            <div>
              <h2>{{ failureTitle }}</h2>
              <p>{{ failureHint }}</p>
            </div>
            <el-tag :type="failureTagType" effect="light" round size="small">
              {{ failureTagText }}
            </el-tag>
          </header>
          <div class="resume-failure__body">
            <p class="resume-failure__reason" data-testid="resume-fail-reason">
              {{ failureText }}
            </p>
            <div class="resume-failure__actions">
              <template v-if="primaryIsReanalyze">
                <el-button
                  type="primary"
                  :loading="busyAction === 'reanalyze'"
                  :disabled="!canReanalyze"
                  data-testid="resume-reanalyze"
                  @click="handleReanalyze"
                >
                  重新分析
                </el-button>
                <el-button data-testid="resume-reupload" @click="handleReupload">
                  重新上传简历
                </el-button>
              </template>
              <template v-else>
                <el-button type="primary" data-testid="resume-reupload" @click="handleReupload">
                  重新上传文本型文件
                </el-button>
                <el-button
                  :loading="busyAction === 'reanalyze'"
                  :disabled="!canReanalyze"
                  data-testid="resume-reanalyze"
                  @click="handleReanalyze"
                >
                  仍要重新分析
                </el-button>
              </template>
              <el-button text @click="goList">返回简历列表</el-button>
            </div>
          </div>
        </GlassPanel>
      </template>

      <template v-else-if="isAnalyzed && analysis">
        <div class="resume-analysis-grid">
          <GlassPanel
            class="resume-analysis-panel"
            :padded="false"
            data-testid="resume-radar-panel"
          >
            <header class="panel-head">
              <div>
                <h2>六维雷达</h2>
                <p>基础信息、教育背景、技能匹配、项目经历、实践经验、表达排版。</p>
              </div>
            </header>
            <div class="panel-body">
              <ResumeRadarChart :scores="analysis.dimensionScores" />
            </div>
          </GlassPanel>

          <ResumeScorePanel :analysis="analysis" />
        </div>

        <GlassPanel class="resume-analysis-panel" :padded="false" data-testid="resume-strengths">
          <header class="panel-head">
            <div>
              <h2>亮点</h2>
              <p>简历中值得保留并放大的内容。</p>
            </div>
            <span class="panel-count">{{ strengths.length }}</span>
          </header>
          <div class="panel-body">
            <ul v-if="strengths.length > 0" class="resume-strengths">
              <li v-for="(item, index) in strengths" :key="`${index}-${item}`">
                {{ item }}
              </li>
            </ul>
            <p v-else class="panel-empty">暂无亮点记录。</p>
          </div>
        </GlassPanel>

        <ResumeSuggestionGroup :suggestions="analysis.suggestions" />

        <GlassPanel class="resume-analysis-panel" :padded="false" data-testid="resume-digest">
          <header class="panel-head">
            <div>
              <h2>解析摘要</h2>
              <p>只展示脱敏后的技能、项目、教育与经历，不包含任何联系方式。</p>
            </div>
            <span class="panel-count">{{ digestSkills.length }} 项技能</span>
          </header>
          <div class="panel-body">
            <p v-if="!hasDigest" class="panel-empty">摘要暂不可用。</p>
            <el-collapse v-else v-model="digestOpen" class="digest__collapse">
              <el-collapse-item name="digest">
                <template #title>
                  <span class="digest__toggle">查看解析摘要（技能 / 项目 / 教育 / 经历）</span>
                </template>
                <div class="digest">
                  <section v-if="digestSkills.length > 0" class="digest__section">
                    <h3>技能</h3>
                    <div class="digest__chips">
                      <el-tag
                        v-for="skill in digestSkills"
                        :key="skill.name"
                        size="small"
                        effect="plain"
                        round
                      >
                        {{ skill.name }}{{ skill.level ? ` · ${skill.level}` : '' }}
                      </el-tag>
                    </div>
                  </section>

                  <section v-if="digestProjects.length > 0" class="digest__section">
                    <h3>项目</h3>
                    <article
                      v-for="(project, index) in digestProjects"
                      :key="`${project.name ?? 'project'}-${index}`"
                      class="digest__project"
                    >
                      <h4>{{ project.name || '未命名项目' }}</h4>
                      <div v-if="project.techStack?.length" class="digest__chips">
                        <el-tag
                          v-for="tech in project.techStack"
                          :key="tech"
                          size="small"
                          effect="plain"
                          round
                        >
                          {{ tech }}
                        </el-tag>
                      </div>
                      <ul v-if="project.highlights?.length" class="digest__highlights">
                        <li
                          v-for="(highlight, highlightIndex) in project.highlights"
                          :key="highlightIndex"
                        >
                          {{ highlight }}
                        </li>
                      </ul>
                    </article>
                  </section>

                  <section v-if="digestEducation" class="digest__section">
                    <h3>教育</h3>
                    <p class="digest__text">{{ educationText }}</p>
                  </section>

                  <section v-if="digestExperiences.length > 0" class="digest__section">
                    <h3>经历</h3>
                    <ul class="digest__list">
                      <li
                        v-for="(experience, index) in digestExperiences"
                        :key="`${experience.org ?? 'experience'}-${index}`"
                      >
                        {{ experienceText(experience) }}
                      </li>
                    </ul>
                  </section>
                </div>
              </el-collapse-item>
            </el-collapse>
          </div>
        </GlassPanel>

        <GlassPanel class="resume-next-step" data-testid="resume-next-step">
          <div class="resume-next-step__copy">
            <h2>建议按本简历准备个性化面试</h2>
            <p>
              在面试设置页开启“基于简历个性化出题”后，系统会优先考察本简历中的技能与项目；
              这里不会自动创建面试，避免缺少岗位上下文。
            </p>
          </div>
          <div class="resume-next-step__actions">
            <el-button type="primary" :icon="ArrowRight" @click="goSetup">去面试设置</el-button>
          </div>
        </GlassPanel>
      </template>

      <template v-else-if="isAnalyzed">
        <GlassPanel :padded="false" data-testid="resume-analysis-pending">
          <div class="analysis-fallback">
            <template v-if="analysisLoading">
              <p class="analysis-fallback__eyebrow">ANALYSIS RESULT</p>
              <h2>正在获取分析结果</h2>
              <p class="analysis-fallback__desc">
                简历已分析完成，正在读取六维评分、亮点与改进建议。
              </p>
              <LoadingSkeleton type="card" :rows="2" />
            </template>
            <template v-else>
              <p class="analysis-fallback__eyebrow">ANALYSIS RESULT</p>
              <h2>{{ analysisWarning ? '分析结果暂不可用' : '分析结果尚未就绪' }}</h2>
              <p class="analysis-fallback__desc">{{ analysisFallbackText }}</p>
              <div class="analysis-fallback__actions">
                <el-button
                  type="primary"
                  :loading="busyAction === 'reanalyze'"
                  :disabled="!canReanalyze"
                  @click="handleReanalyze"
                >
                  重新分析
                </el-button>
                <el-button :loading="refreshing" @click="reload()">刷新</el-button>
                <el-button text @click="goList">返回简历列表</el-button>
              </div>
            </template>
          </div>
        </GlassPanel>
      </template>
    </template>
  </div>
</template>

<style scoped>
.resume-detail-page {
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
  padding-bottom: var(--space-6);
}

.resume-detail__state {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
}

.resume-detail__notices {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
}

.resume-detail__notice-line {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--space-2);
}

.resume-hero {
  min-width: 0;
}

.resume-hero__main {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-4);
  padding: var(--space-5);
}

.resume-hero__meta {
  min-width: 0;
}

.resume-hero__eyebrow {
  color: var(--color-primary);
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.18em;
}

.resume-hero__title {
  margin-top: 2px;
  color: var(--color-text);
  font-size: var(--font-size-2xl);
  font-weight: 800;
  line-height: 1.3;
  overflow-wrap: anywhere;
}

.resume-hero__tags {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--space-2);
  margin-top: var(--space-3);
}

.resume-hero__facts {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-1) var(--space-3);
  margin-top: var(--space-2);
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  line-height: 1.6;
  font-variant-numeric: tabular-nums;
}

.resume-hero__actions {
  display: flex;
  flex: none;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: var(--space-2);
}

.resume-analysis-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.05fr) minmax(0, 0.95fr);
  align-items: start;
  gap: var(--space-4);
}

.resume-analysis-panel {
  min-width: 0;
}

.panel-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-3);
  padding: var(--space-4) var(--space-5) var(--space-3);
  border-bottom: 1px solid rgba(255, 255, 255, 0.46);
}

.panel-head h2 {
  font-size: var(--font-size-md);
  font-weight: 700;
}

.panel-head p {
  margin-top: 2px;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  line-height: 1.55;
}

.panel-count {
  flex: none;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  font-variant-numeric: tabular-nums;
}

.panel-body {
  padding: var(--space-4) var(--space-5) var(--space-5);
}

.panel-empty {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-sm);
  line-height: 1.65;
}

.resume-strengths {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  margin: 0;
  padding-left: 22px;
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
  line-height: 1.7;
}

.resume-strengths li::marker {
  color: var(--color-success);
  font-weight: 700;
}

.resume-failure__body {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
  padding: var(--space-4) var(--space-5) var(--space-5);
}

.resume-failure__reason {
  padding: var(--space-3);
  border-left: 3px solid var(--color-danger);
  border-radius: var(--radius-sm);
  background: var(--color-danger-light);
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
  line-height: 1.75;
  overflow-wrap: anywhere;
  white-space: pre-wrap;
}

.resume-failure__actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--space-2);
}

.digest__collapse {
  --el-collapse-border-color: rgba(148, 163, 184, 0.22);
  --el-collapse-header-bg-color: transparent;
  --el-collapse-content-bg-color: transparent;
  border: none;
}

.digest__collapse :deep(.el-collapse-item) {
  border: 1px solid rgba(148, 163, 184, 0.22);
  border-radius: var(--radius-md);
  background: rgba(255, 255, 255, 0.3);
}

.digest__collapse :deep(.el-collapse-item__header) {
  height: auto;
  min-height: 48px;
  padding: 10px var(--space-4);
  border-bottom: none;
  background: transparent;
}

.digest__collapse :deep(.el-collapse-item__wrap) {
  border-bottom: none;
  background: transparent;
}

.digest__collapse :deep(.el-collapse-item__content) {
  padding: 0 var(--space-4) var(--space-4);
}

.digest__toggle {
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
  font-weight: 600;
}

.digest {
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
}

.digest__section h3 {
  margin-bottom: var(--space-2);
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  font-weight: 700;
  letter-spacing: 0.06em;
}

.digest__chips {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
}

.digest__project {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  padding: var(--space-3);
  border: 1px solid rgba(148, 163, 184, 0.18);
  border-radius: var(--radius-md);
  background: rgba(255, 255, 255, 0.3);
}

.digest__project + .digest__project {
  margin-top: var(--space-2);
}

.digest__project h4 {
  color: var(--color-text);
  font-size: var(--font-size-sm);
  font-weight: 700;
  overflow-wrap: anywhere;
}

.digest__highlights,
.digest__list {
  display: flex;
  flex-direction: column;
  gap: 4px;
  margin: 0;
  padding-left: 20px;
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
  line-height: 1.7;
  overflow-wrap: anywhere;
}

.digest__text {
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
  line-height: 1.7;
}

.resume-next-step {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-4);
}

.resume-next-step__copy h2 {
  font-size: var(--font-size-md);
  font-weight: 700;
}

.resume-next-step__copy p {
  max-width: 720px;
  margin-top: 2px;
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
  line-height: 1.65;
}

.resume-next-step__actions {
  flex: none;
}

.analysis-fallback {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  padding: var(--space-5);
}

.analysis-fallback__eyebrow {
  color: var(--color-primary);
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.18em;
}

.analysis-fallback h2 {
  font-size: var(--font-size-lg);
  font-weight: 700;
}

.analysis-fallback__desc {
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
  line-height: 1.7;
}

.analysis-fallback__actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--space-2);
  margin-top: var(--space-2);
}

@media (max-width: 1024px) {
  .resume-analysis-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}

@media (max-width: 768px) {
  .resume-hero__main {
    flex-direction: column;
    padding: var(--space-4);
  }

  .resume-hero__actions {
    justify-content: flex-start;
  }

  .resume-hero__title {
    font-size: var(--font-size-xl);
  }

  .panel-head {
    padding: var(--space-3) var(--space-4) var(--space-2);
  }

  .panel-body {
    padding: var(--space-3) var(--space-4) var(--space-4);
  }

  .resume-failure__body {
    padding: var(--space-3) var(--space-4) var(--space-4);
  }

  .resume-next-step {
    flex-direction: column;
    align-items: flex-start;
  }

  .analysis-fallback {
    padding: var(--space-4);
  }
}
</style>
