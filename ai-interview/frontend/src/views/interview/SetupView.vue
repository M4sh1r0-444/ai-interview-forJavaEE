<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowRight,
  Headset,
  EditPen,
  InfoFilled,
  Microphone,
  Refresh,
  WarningFilled,
} from '@element-plus/icons-vue'

import { errorMessage, isBizError } from '@/api/http'
import { createInterview } from '@/api/interview'
import { getPosition, getPositionSkills, listPositions } from '@/api/position'
import { getFocusSkills, listResumes } from '@/api/resume'
import EmptyState from '@/components/common/EmptyState.vue'
import GlassPanel from '@/components/common/GlassPanel.vue'
import LoadingSkeleton from '@/components/common/LoadingSkeleton.vue'
import { useInterviewCapabilities } from '@/composables/useInterviewCapabilities'
import type { CreateInterviewPayload, InterviewMode } from '@/types/interview'
import type { PositionVO, SkillVO } from '@/types/position'
import type { FocusSkillsVO, ResumeItemVO } from '@/types/resume'
import { INTERVIEW_LIMITS, INTERVIEW_MODE_LABELS } from '@/utils/constants'
import { formatPercent } from '@/utils/format'

interface SetupForm {
  positionId: number | null
  mode: InterviewMode
  difficulty: number
  rounds: number
  durationMinutes: number
}

const route = useRoute()
const router = useRouter()
const capabilities = useInterviewCapabilities()

const positions = ref<PositionVO[]>([])
const position = ref<PositionVO | null>(null)
const skills = ref<SkillVO[]>([])
const loading = ref(true)
const positionLoading = ref(false)
const submitting = ref(false)
const loadError = ref('')
const positionError = ref('')
const formError = ref('')
const traceId = ref('')
const roundsAdjusted = ref(false)

/** 个性化面试（R-08/R-09）：开关关闭时不加载简历、不发送 resumeId。 */
const personalizedEnabled = ref(false)
const resumes = ref<ResumeItemVO[]>([])
const resumeLoading = ref(false)
const resumeError = ref('')
const selectedResumeId = ref<number | null>(null)
const focus = ref<FocusSkillsVO | null>(null)
const focusLoading = ref(false)
const focusError = ref('')

let resumeController: AbortController | null = null
let focusController: AbortController | null = null
let focusSeq = 0

const form = reactive<SetupForm>({
  positionId: null,
  mode: 'TEXT',
  difficulty: 3,
  rounds: 6,
  durationMinutes: 15,
})

const difficultyMarks = {
  1: '入门',
  2: '基础',
  3: '中等',
  4: '进阶',
  5: '挑战',
}

const difficultyLabels = ['入门', '基础', '中等', '进阶', '挑战']
const roundOptions = [5, 6, 7, 8]
const durationOptions = [15, 30, 45, 60]

const difficultyLabel = computed(
  () => difficultyLabels[Math.min(5, Math.max(1, form.difficulty)) - 1],
)
const modeLabel = computed(() => INTERVIEW_MODE_LABELS[form.mode])
const audioDisabled = computed(() => !capabilities.audioSupported)
const analyzedResumes = computed(() => resumes.value.filter((item) => item.status === 'ANALYZED'))
const otherResumeCount = computed(() => resumes.value.length - analyzedResumes.value.length)
const selectedResume = computed(
  () => analyzedResumes.value.find((item) => item.id === selectedResumeId.value) ?? null,
)
const personalizedReady = computed(
  () =>
    !personalizedEnabled.value ||
    (!resumeLoading.value && !resumeError.value && selectedResume.value != null),
)
const canStart = computed(
  () =>
    !loading.value &&
    !positionLoading.value &&
    !!position.value &&
    skills.value.length > 0 &&
    personalizedReady.value,
)
const defaultRoundsLabel = computed(() => position.value?.defaultRounds ?? 6)
const weightTotal = computed(() =>
  skills.value.reduce((sum, skill) => sum + (skill.weight || 0), 0),
)

const queryPositionId = computed(() => {
  const raw = route.query.positionId
  const parsed = typeof raw === 'string' ? Number(raw) : Number.NaN
  return Number.isInteger(parsed) && parsed > 0 ? parsed : null
})

/** 推荐页"按建议开始下一场"带过来的建议难度（1~5）；非法值忽略。 */
const queryDifficulty = computed(() => {
  const raw = route.query.difficulty
  const parsed = typeof raw === 'string' ? Number(raw) : Number.NaN
  return Number.isInteger(parsed) && parsed >= 1 && parsed <= 5 ? parsed : null
})

function clampRounds(value: number): number {
  const safe = Number.isFinite(value) ? Math.round(value) : INTERVIEW_LIMITS.minRounds
  return Math.min(INTERVIEW_LIMITS.maxRounds, Math.max(INTERVIEW_LIMITS.minRounds, safe))
}

const textMode = ref<HTMLButtonElement | null>(null)
const audioMode = ref<HTMLButtonElement | null>(null)

function moveMode(event: KeyboardEvent): void {
  if (!['ArrowUp', 'ArrowDown', 'ArrowLeft', 'ArrowRight'].includes(event.key)) return
  event.preventDefault()
  if (audioDisabled.value) return
  selectMode(form.mode === 'TEXT' ? 'AUDIO' : 'TEXT')
  const target = form.mode === 'TEXT' ? textMode : audioMode
  target.value?.focus()
}

function selectMode(mode: InterviewMode): void {
  if (mode === 'AUDIO' && audioDisabled.value) return
  form.mode = mode
  formError.value = ''
}

async function loadPosition(id: number, options: { syncRoute?: boolean } = {}): Promise<void> {
  positionLoading.value = true
  positionError.value = ''
  formError.value = ''
  try {
    const [nextPosition, nextSkills] = await Promise.all([getPosition(id), getPositionSkills(id)])
    position.value = nextPosition
    skills.value = nextSkills
    form.positionId = nextPosition.id

    const clamped = clampRounds(nextPosition.defaultRounds)
    form.rounds = clamped
    roundsAdjusted.value = clamped !== nextPosition.defaultRounds
    if (queryDifficulty.value != null) form.difficulty = queryDifficulty.value

    if (form.mode === 'AUDIO' && audioDisabled.value) {
      form.mode = 'TEXT'
    }
    if (skills.value.length === 0) {
      positionError.value = '该岗位能力模型尚未配置技能，暂时无法开始面试'
    }
    // 岗位变化会改变技能匹配范围：已开启个性化时重新拉取 R-08（失败不阻塞创建）。
    if (personalizedEnabled.value) void loadFocusPreview()
    if (options.syncRoute) {
      await router.replace({
        name: 'interview-setup',
        query: { positionId: String(nextPosition.id) },
      })
    }
  } catch (error) {
    position.value = null
    skills.value = []
    form.positionId = null
    positionError.value = errorMessage(error, '岗位信息加载失败')
    traceId.value = isBizError(error) ? (error.traceId ?? '') : ''
    clearFocusPreview()
  } finally {
    positionLoading.value = false
  }
}

async function handlePositionChange(value: number | null): Promise<void> {
  if (value == null || value === position.value?.id) return
  await loadPosition(value, { syncRoute: true })
}

function goResumeManagement(): void {
  void router.push({ name: 'resumes', query: { focus: 'upload' } })
}

function resumeOptionLabel(resume: ResumeItemVO): string {
  const score = resume.overallScore != null ? ` · ${resume.overallScore} 分` : ''
  return `${resume.fileName}${score}${resume.isActive ? ' · 默认' : ''}`
}

function abortFocusPreview(): void {
  focusController?.abort()
  focusController = null
  focusSeq += 1
}

function clearFocusPreview(): void {
  abortFocusPreview()
  focus.value = null
  focusError.value = ''
  focusLoading.value = false
}

/**
 * 加载可用的 ANALYZED 简历（R-02）：
 * 每用户最多保留 20 份，size=50 单页足够；仍按分页结构消费。
 * 默认选中 isActive，否则第一份；旧请求作废。
 */
async function loadResumeOptions(): Promise<void> {
  resumeController?.abort()
  const controller = new AbortController()
  resumeController = controller
  resumeLoading.value = true
  resumeError.value = ''
  try {
    const page = await listResumes({ page: 1, size: 50, signal: controller.signal })
    if (controller.signal.aborted) return
    resumes.value = page.records ?? []
    const analyzed = resumes.value.filter((item) => item.status === 'ANALYZED')
    const current = analyzed.find((item) => item.id === selectedResumeId.value)
    selectedResumeId.value =
      current?.id ?? analyzed.find((item) => item.isActive)?.id ?? analyzed[0]?.id ?? null
    void loadFocusPreview()
  } catch (error) {
    if (controller.signal.aborted) return
    resumes.value = []
    selectedResumeId.value = null
    resumeError.value = errorMessage(error, '简历列表加载失败')
    clearFocusPreview()
  } finally {
    if (!controller.signal.aborted) resumeLoading.value = false
  }
}

function handlePersonalizedToggle(value: string | number | boolean): void {
  const enabled = value === true
  personalizedEnabled.value = enabled
  formError.value = ''
  if (!enabled) {
    resumeController?.abort()
    resumeController = null
    resumeLoading.value = false
    resumeError.value = ''
    selectedResumeId.value = null
    clearFocusPreview()
    return
  }
  void loadResumeOptions()
}

function handleResumeChange(value: number | string | null | undefined): void {
  const parsed = typeof value === 'number' ? value : Number(value)
  selectedResumeId.value = Number.isInteger(parsed) && parsed > 0 ? parsed : null
  void loadFocusPreview()
}

/**
 * R-08 重点考察预览：只看命中/缺口/命中率，失败不阻塞创建。
 * 40401 视为简历失效：清空选择并刷新列表；其他错误只做内联提示。
 */
async function loadFocusPreview(): Promise<void> {
  const resumeId = selectedResumeId.value
  const positionId = form.positionId
  if (!personalizedEnabled.value || resumeId == null || positionId == null) {
    clearFocusPreview()
    return
  }

  abortFocusPreview()
  const controller = new AbortController()
  focusController = controller
  const seq = ++focusSeq
  focusLoading.value = true
  focusError.value = ''
  focus.value = null

  try {
    const data = await getFocusSkills(resumeId, positionId, controller.signal)
    if (seq !== focusSeq || controller.signal.aborted) return
    focus.value = data
  } catch (error) {
    if (seq !== focusSeq || controller.signal.aborted) return
    focus.value = null
    if (isBizError(error) && error.code === 40401) {
      focusError.value = '简历不存在或无权访问，请重新选择'
      selectedResumeId.value = null
      // 重新加载会按 isActive/第一份恢复选择，并再次触发预览。
      void loadResumeOptions()
    } else if (isBizError(error) && error.code === 40001) {
      focusError.value = '岗位或简历参数不匹配，请重新选择'
    } else {
      focusError.value = '预览暂不可用，不影响创建面试'
    }
  } finally {
    if (seq === focusSeq) focusLoading.value = false
  }
}

async function load(): Promise<void> {
  loading.value = true
  loadError.value = ''
  try {
    positions.value = await listPositions()
  } catch (error) {
    positions.value = []
    position.value = null
    skills.value = []
    loadError.value = errorMessage(error, '岗位列表加载失败')
    loading.value = false
    return
  }

  if (positions.value.length === 0) {
    position.value = null
    skills.value = []
    loading.value = false
    return
  }

  const requested = queryPositionId.value
  const selected =
    positions.value.find((item) => item.id === requested) ?? positions.value[0] ?? null
  if (!selected) {
    loading.value = false
    return
  }
  if (requested == null || requested !== selected.id) {
    await router.replace({
      name: 'interview-setup',
      query: { positionId: String(selected.id) },
    })
  }
  await loadPosition(selected.id)
  loading.value = false
}

function normalizeForm(): boolean {
  formError.value = ''
  if (form.positionId == null || !position.value) {
    formError.value = '请先选择面试岗位'
    return false
  }
  if (!Number.isInteger(form.difficulty) || form.difficulty < 1 || form.difficulty > 5) {
    formError.value = '难度必须在 1~5 之间'
    return false
  }
  const rounds = clampRounds(form.rounds)
  if (rounds !== form.rounds) {
    form.rounds = rounds
  }
  if (!durationOptions.includes(form.durationMinutes)) {
    formError.value = '面试时长必须为 15 / 30 / 45 / 60 分钟'
    return false
  }
  if (form.mode === 'AUDIO' && audioDisabled.value) {
    formError.value = capabilities.audioDisabledReason || '当前浏览器不支持语音面试'
    return false
  }
  if (skills.value.length === 0) {
    formError.value = '岗位能力模型为空，暂时无法开始面试'
    return false
  }
  if (personalizedEnabled.value) {
    if (resumeLoading.value) {
      formError.value = '正在加载简历列表，请稍候'
      return false
    }
    if (resumeError.value) {
      formError.value = '简历列表加载失败，请重试或关闭个性化面试'
      return false
    }
    if (selectedResume.value == null) {
      formError.value = '请选择一份已完成分析的简历，或关闭个性化面试'
      return false
    }
  }
  return true
}

async function handleSubmit(): Promise<void> {
  if (submitting.value || !normalizeForm()) return
  submitting.value = true
  formError.value = ''
  traceId.value = ''
  const payload: CreateInterviewPayload = {
    positionId: form.positionId as number,
    mode: form.mode,
    difficulty: form.difficulty,
    rounds: form.rounds,
    durationMinutes: form.durationMinutes,
  }
  // 关闭个性化时绝不出现 resumeId 键，保持普通面试 payload 逐字段一致。
  if (personalizedEnabled.value && selectedResumeId.value != null) {
    payload.resumeId = selectedResumeId.value
  }
  try {
    const detail = await createInterview(payload)
    await router.push({
      name: 'interview-room',
      params: { id: String(detail.id) },
      state: { autoStart: true },
    })
  } catch (error) {
    formError.value = errorMessage(error, '创建面试失败，请稍后重试')
    traceId.value = isBizError(error) ? (error.traceId ?? '') : ''
    if (isBizError(error) && error.code === 10009) {
      // 简历在选中后被重分析/回退：保留表单，刷新简历列表供重新选择。
      formError.value = '该简历尚未完成分析，请重新选择或关闭个性化面试'
      if (personalizedEnabled.value) void loadResumeOptions()
    } else if (isBizError(error) && error.code === 40401) {
      if (personalizedEnabled.value && selectedResumeId.value != null) {
        formError.value = '所选简历不存在或无权访问，请重新选择或关闭个性化面试'
        selectedResumeId.value = null
        clearFocusPreview()
        void loadResumeOptions()
      } else {
        positionError.value = '岗位不存在或已停用，请重新选择'
      }
    }
  } finally {
    submitting.value = false
  }
}

function retry(): void {
  if (position.value) {
    void loadPosition(position.value.id)
  } else {
    void load()
  }
}

onMounted(() => {
  void load()
})

onBeforeUnmount(() => {
  resumeController?.abort()
  resumeController = null
  abortFocusPreview()
})
</script>

<template>
  <div class="setup">
    <header class="setup__header">
      <div>
        <p class="setup__eyebrow">面试准备</p>
        <h1 class="setup__title">配置本场面试</h1>
        <p class="setup__subtitle">
          选择岗位和作答方式，确认难度、轮次与时长。进入房间后自动开始，刷新可恢复进度。
        </p>
      </div>
      <el-button :icon="Refresh" :loading="loading || positionLoading" @click="retry">
        刷新
      </el-button>
    </header>

    <LoadingSkeleton v-if="loading" type="card" :rows="4" />

    <GlassPanel v-else-if="loadError" :padded="false">
      <EmptyState
        title="岗位列表加载失败"
        :description="loadError"
        action-text="重试"
        @action="load"
      />
    </GlassPanel>

    <GlassPanel v-else-if="positions.length === 0" :padded="false">
      <EmptyState
        title="暂无可面试岗位"
        description="管理员启用岗位后即可开始配置面试。"
        action-text="返回首页"
        @action="router.push('/home')"
      />
    </GlassPanel>

    <div v-else class="setup__layout">
      <div class="setup__main">
        <GlassPanel class="section">
          <header class="section__header">
            <span class="section__index">01</span>
            <div>
              <h2 class="section__title">选择岗位</h2>
              <p class="section__subtitle">岗位决定能力模型、组卷范围与评分权重。</p>
            </div>
          </header>

          <div class="position-select">
            <el-select
              v-model="form.positionId"
              placeholder="请选择岗位"
              size="large"
              :loading="positionLoading"
              class="position-select__select"
              fit-input-width
              aria-label="面试岗位"
              data-testid="setup-position"
              @change="handlePositionChange"
            >
              <el-option
                v-for="item in positions"
                :key="item.id"
                :label="item.name"
                :value="item.id"
              />
            </el-select>
            <el-tag v-if="position" effect="plain" round>{{ position.code }}</el-tag>
          </div>

          <div v-if="positionLoading" class="section__loading">正在加载能力模型…</div>

          <div v-else-if="positionError" class="section__error" role="alert">
            <span>{{ positionError }}</span>
            <el-button text type="primary" @click="retry">重试</el-button>
          </div>

          <div v-else-if="position" class="position-meta">
            <p class="position-meta__desc">{{ position.description || '该岗位暂无描述。' }}</p>
            <div class="position-meta__chips">
              <span>默认 {{ defaultRoundsLabel }} 轮</span>
              <span>{{ skills.length }} 项技能</span>
              <span>权重合计 {{ formatPercent(weightTotal) }}</span>
            </div>
            <ul class="skill-chips" aria-label="岗位技能">
              <li v-for="skill in skills" :key="skill.skillCode">
                {{ skill.skillName }}
                <small>{{ formatPercent(skill.weight) }}</small>
              </li>
            </ul>
          </div>
        </GlassPanel>

        <GlassPanel class="section" data-testid="setup-personalized">
          <header class="section__header section__header--with-switch">
            <span class="section__index">02</span>
            <div class="section__heading">
              <h2 class="section__title">个性化面试（可选）</h2>
              <p class="section__subtitle">
                基于已分析简历优先覆盖相关技能，并在报告中给出“简历自述 vs 本场实测”对比。
              </p>
            </div>
            <el-switch
              v-model="personalizedEnabled"
              class="section__switch"
              active-text="开启"
              inactive-text="关闭"
              inline-prompt
              aria-label="个性化面试"
              data-testid="setup-personalized-switch"
              @change="handlePersonalizedToggle"
            />
          </header>

          <p v-if="!personalizedEnabled" class="personalized__off">
            关闭时按岗位能力模型出题，不使用简历。
          </p>

          <div v-else class="personalized">
            <p v-if="resumeLoading" class="personalized__hint">正在加载已分析的简历…</p>

            <div v-else-if="resumeError" class="personalized__error" role="alert">
              <span>{{ resumeError }}</span>
              <el-button text type="primary" size="small" @click="loadResumeOptions"
                >重试</el-button
              >
            </div>

            <div
              v-else-if="analyzedResumes.length === 0"
              class="personalized__empty"
              data-testid="setup-resume-empty"
            >
              <p class="personalized__empty-title">还没有可用的已分析简历</p>
              <p class="personalized__empty-hint">
                <template v-if="otherResumeCount > 0">
                  另有 {{ otherResumeCount }} 份简历正在分析或分析失败，可到简历管理页查看进度。
                </template>
                <template v-else>先上传一份简历并等待分析完成，即可用于个性化面试。</template>
              </p>
              <el-button type="primary" plain size="small" @click="goResumeManagement">
                去上传简历
              </el-button>
            </div>

            <template v-else>
              <div class="personalized__picker">
                <el-select
                  v-model="selectedResumeId"
                  placeholder="选择一份已分析简历"
                  size="large"
                  class="personalized__select"
                  fit-input-width
                  aria-label="已分析简历"
                  data-testid="setup-resume-select"
                  @change="handleResumeChange"
                >
                  <el-option
                    v-for="item in analyzedResumes"
                    :key="item.id"
                    :label="resumeOptionLabel(item)"
                    :value="item.id"
                  >
                    <span class="resume-option">
                      <span class="resume-option__name">{{ item.fileName }}</span>
                      <span class="resume-option__meta">
                        <el-tag v-if="item.isActive" size="small" effect="plain" round>默认</el-tag>
                        <span v-if="item.overallScore != null">{{ item.overallScore }} 分</span>
                      </span>
                    </span>
                  </el-option>
                </el-select>
                <el-button text type="primary" size="small" @click="loadResumeOptions">
                  刷新列表
                </el-button>
              </div>
              <p class="personalized__hint">
                简历绑定岗位可与当前面试岗位不同；命中按当前岗位技能计算。
                <el-button text type="primary" size="small" @click="goResumeManagement">
                  管理简历
                </el-button>
              </p>

              <div v-if="selectedResume" class="focus" data-testid="setup-focus-preview">
                <div class="focus__head">
                  <strong>重点考察预览</strong>
                  <span v-if="focus" class="focus__ratio">
                    命中率 {{ formatPercent(focus.hitRatio) }}
                  </span>
                </div>

                <p v-if="focusLoading" class="focus__hint">正在计算命中技能…</p>
                <p
                  v-else-if="focusError"
                  class="focus__notice focus__notice--warning"
                  role="status"
                >
                  {{ focusError }}
                </p>
                <template v-else-if="focus">
                  <p v-if="focus.matched.length === 0" class="focus__notice">
                    简历与岗位技能暂无交集，将按通用策略组卷。
                  </p>
                  <div v-if="focus.matched.length > 0" class="focus__group">
                    <span class="focus__label">命中技能</span>
                    <ul class="focus-chips">
                      <li
                        v-for="skill in focus.matched"
                        :key="skill.skillCode"
                        :title="(skill.matchedTerms ?? []).join('、') || skill.skillName"
                      >
                        {{ skill.skillName }}
                        <small v-if="skill.weight != null">
                          {{ formatPercent(skill.weight) }}
                        </small>
                      </li>
                    </ul>
                  </div>
                  <div v-if="focus.gaps.length > 0" class="focus__group">
                    <span class="focus__label">缺口技能</span>
                    <ul class="focus-chips focus-chips--gap">
                      <li v-for="skill in focus.gaps" :key="skill.skillCode">
                        {{ skill.skillName }}
                        <small>简历未体现</small>
                      </li>
                    </ul>
                  </div>
                  <p
                    v-if="focus.matched.length === 0 && focus.gaps.length === 0"
                    class="focus__hint"
                  >
                    暂无预览结果，仍可继续创建。
                  </p>
                </template>
                <p v-else class="focus__hint">选择简历后显示重点技能预览。</p>
              </div>
            </template>
          </div>
        </GlassPanel>

        <GlassPanel class="section">
          <header class="section__header">
            <span class="section__index">03</span>
            <div>
              <h2 class="section__title">作答方式</h2>
              <p class="section__subtitle">文字模式最稳定；语音模式在支持的浏览器上可用。</p>
            </div>
          </header>

          <div class="mode-grid" role="radiogroup" @keydown="moveMode" aria-label="作答方式">
            <button
              type="button"
              class="mode-card"
              :class="{ 'mode-card--active': form.mode === 'TEXT' }"
              role="radio"
              :aria-checked="form.mode === 'TEXT'"
              :tabindex="form.mode === 'TEXT' ? 0 : -1"
              ref="textMode"
              data-testid="mode-text"
              @click="selectMode('TEXT')"
            >
              <span class="mode-card__icon" aria-hidden="true"
                ><el-icon :size="20"><EditPen /></el-icon
              ></span>
              <span v-if="form.mode === 'TEXT'" class="mode-card__selected" aria-hidden="true"
                >✓ 已选</span
              >
              <strong>文字面试</strong>
              <span>键盘作答，稳定可复制，支持草稿与快捷键提交。</span>
              <em>推荐</em>
            </button>

            <button
              type="button"
              class="mode-card"
              :class="{
                'mode-card--active': form.mode === 'AUDIO',
                'mode-card--disabled': audioDisabled,
              }"
              role="radio"
              :aria-checked="form.mode === 'AUDIO'"
              :tabindex="form.mode === 'AUDIO' ? 0 : -1"
              :aria-disabled="audioDisabled"
              ref="audioMode"
              data-testid="mode-audio"
              @click="selectMode('AUDIO')"
            >
              <span class="mode-card__icon" aria-hidden="true"
                ><el-icon :size="20"><Microphone /></el-icon
              ></span>
              <span v-if="form.mode === 'AUDIO'" class="mode-card__selected" aria-hidden="true"
                >✓ 已选</span
              >
              <strong>语音面试</strong>
              <span>
                {{
                  audioDisabled
                    ? capabilities.audioDisabledReason
                    : '录音 + 浏览器转写，报告额外采集语音表现维度。'
                }}
              </span>
              <em v-if="audioDisabled">不可用</em>
              <em v-else-if="!capabilities.speechSupported">可录音 · 手工转写</em>
              <em v-else>可用</em>
            </button>
          </div>

          <p v-if="audioDisabled" class="capability-note capability-note--warning">
            <el-icon><WarningFilled /></el-icon>
            <span>{{ capabilities.audioDisabledReason }}；本场请选择文字面试。</span>
          </p>
          <p
            v-else-if="!capabilities.speechSupported"
            class="capability-note capability-note--info"
          >
            <el-icon><InfoFilled /></el-icon>
            <span>{{ capabilities.speechHint }}。</span>
          </p>
          <p v-else class="capability-note capability-note--success">
            <el-icon><Headset /></el-icon>
            <span>{{ capabilities.speechHint }}。</span>
          </p>
        </GlassPanel>

        <GlassPanel class="section">
          <header class="section__header">
            <span class="section__index">04</span>
            <div>
              <h2 class="section__title">难度与规模</h2>
              <p class="section__subtitle">主问题难度在组卷时锁定；追问会按回答质量自适应。</p>
            </div>
          </header>

          <div class="field">
            <div class="field__head">
              <label for="difficulty">难度档位</label>
              <strong>{{ form.difficulty }} · {{ difficultyLabel }}</strong>
            </div>
            <el-slider
              id="difficulty"
              v-model="form.difficulty"
              :min="1"
              :max="5"
              :step="1"
              show-stops
              :marks="difficultyMarks"
              aria-label="难度档位"
              data-testid="setup-difficulty"
            />
          </div>

          <div class="field-grid">
            <div class="field">
              <div class="field__head">
                <label>主问题轮次</label>
                <strong>{{ form.rounds }} 轮</strong>
              </div>
              <el-radio-group
                v-model="form.rounds"
                class="option-group"
                aria-label="主问题轮次"
                data-testid="setup-rounds"
              >
                <el-radio-button
                  v-for="round in roundOptions"
                  :key="round"
                  :value="round"
                  :label="String(round)"
                >
                  {{ round }}
                </el-radio-button>
              </el-radio-group>
              <p class="field__hint">
                固定 5~8 轮；当前岗位默认 {{ defaultRoundsLabel }} 轮<span v-if="roundsAdjusted">
                  ，已按约束调整</span
                >。
              </p>
            </div>

            <div class="field">
              <div class="field__head">
                <label>面试时长</label>
                <strong>{{ form.durationMinutes }} 分钟</strong>
              </div>
              <el-radio-group
                v-model="form.durationMinutes"
                class="option-group"
                aria-label="面试时长"
                data-testid="setup-duration"
              >
                <el-radio-button
                  v-for="duration in durationOptions"
                  :key="duration"
                  :value="duration"
                  :label="String(duration)"
                >
                  {{ duration }}
                </el-radio-button>
              </el-radio-group>
              <p class="field__hint">倒计时结束会自动收卷并生成报告。</p>
            </div>
          </div>
        </GlassPanel>
      </div>

      <aside class="setup__aside">
        <GlassPanel tone="strong" class="summary">
          <header class="summary__header">
            <span class="summary__eyebrow">本场概览</span>
            <h2>{{ position?.name || '未选择岗位' }}</h2>
            <p>{{ position?.code || '请选择岗位' }}</p>
          </header>

          <dl class="summary__list">
            <div>
              <dt>作答方式</dt>
              <dd>{{ modeLabel }}</dd>
            </div>
            <div>
              <dt>难度</dt>
              <dd>{{ form.difficulty }} · {{ difficultyLabel }}</dd>
            </div>
            <div>
              <dt>轮次</dt>
              <dd>{{ form.rounds }} 轮</dd>
            </div>
            <div>
              <dt>时长</dt>
              <dd>{{ form.durationMinutes }} 分钟</dd>
            </div>
            <div>
              <dt>个性化面试</dt>
              <dd>{{ personalizedEnabled ? '开启' : '关闭' }}</dd>
            </div>
            <div v-if="personalizedEnabled">
              <dt>来源简历</dt>
              <dd class="summary__resume">{{ selectedResume?.fileName || '未选择' }}</dd>
            </div>
            <div v-if="personalizedEnabled && focus">
              <dt>重点技能命中率</dt>
              <dd>{{ formatPercent(focus.hitRatio) }}</dd>
            </div>
            <div>
              <dt>技能覆盖</dt>
              <dd>{{ skills.length }} 项</dd>
            </div>
          </dl>

          <div v-if="formError" class="summary__error" role="alert">{{ formError }}</div>
          <p v-if="traceId" class="summary__trace">traceId：{{ traceId }}</p>

          <el-button
            type="primary"
            size="large"
            class="summary__submit"
            :loading="submitting"
            :disabled="!canStart || submitting"
            data-testid="setup-submit"
            @click="handleSubmit"
          >
            {{ submitting ? '正在创建…' : '创建并进入房间' }}
            <el-icon v-if="!submitting"><ArrowRight /></el-icon>
          </el-button>

          <p class="summary__note">
            创建后房间会自动开始并显示首题；如果开始失败，可在房间内重试或中止。
          </p>
        </GlassPanel>

        <GlassPanel class="aside-tip">
          <h3>作答建议</h3>
          <ul>
            <li>先给结论，再讲依据与取舍，方便评分引擎识别得分点。</li>
            <li>回答越具体，越容易命中岗位技能关键词与证据句。</li>
            <li>每轮最多 3 次追问，追问不增加主问题轮次。</li>
          </ul>
        </GlassPanel>
      </aside>
    </div>
  </div>
</template>

<style scoped>
.setup {
  display: flex;
  flex-direction: column;
  overflow-wrap: anywhere;
  gap: var(--space-5);
  padding-bottom: var(--space-6);
}

.setup__header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-4);
}

.setup__eyebrow {
  color: var(--color-success);
  font-size: var(--font-size-xs);
  font-weight: 700;
}

.setup__title {
  margin-top: var(--space-2);
  font: 500 var(--font-size-page)/1.3 var(--font-serif);
}

.setup__subtitle {
  max-width: 760px;
  margin-top: var(--space-2);
  color: var(--color-text-secondary);
}

.setup__layout {
  display: grid;
  grid-template-columns: minmax(0, 1.55fr) minmax(300px, 0.75fr);
  gap: var(--space-5);
  align-items: start;
}

.setup__main,
.setup__aside {
  min-width: 0;
}
.setup__main {
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
}

.section__header {
  display: flex;
  align-items: flex-start;
  gap: var(--space-3);
  margin-bottom: var(--space-4);
}

.section__index {
  display: grid;
  flex: none;
  place-items: center;
  width: 36px;
  height: 36px;
  border-radius: var(--radius-md);
  background: var(--color-success);
  color: var(--color-cream);
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}

.section__title {
  font: 500 var(--font-size-section)/1.4 var(--font-serif);
}

.section__subtitle {
  margin-top: 2px;
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
}

.section__loading {
  padding: var(--space-4);
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
}

.personalized__error,
.section__error {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-2);
  padding: var(--space-3);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-danger-light);
  color: var(--color-danger);
  font-size: var(--font-size-sm);
}

.section__header--with-switch {
  align-items: flex-start;
}

.section__heading {
  flex: 1;
  min-width: 0;
}

.section__switch {
  flex: none;
}

.personalized__off,
.personalized__hint {
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
  line-height: 1.65;
}

.personalized__off {
  padding: var(--space-3);
  border: 1px dashed var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-cream);
}

.personalized__picker {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--space-2);
}

.personalized__select {
  flex: 1 1 260px;
  min-width: 0;
}

.personalized__empty {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: var(--space-2);
  padding: var(--space-4);
  border: 1px dashed var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-cream);
}

.personalized__empty-title {
  font-size: var(--font-size-sm);
  font-weight: 700;
}

.personalized__empty-hint {
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
  line-height: 1.65;
}

.resume-option {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
}

.resume-option__name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.resume-option__meta {
  display: inline-flex;
  flex: none;
  align-items: center;
  gap: 6px;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.focus {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  margin-top: var(--space-4);
  padding: var(--space-4);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-cream);
}

.focus__head {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--space-2);
}

.focus__head strong {
  font-size: var(--font-size-base);
}

.focus__ratio {
  color: var(--color-success);
  font-size: var(--font-size-xs);
  font-variant-numeric: tabular-nums;
  font-weight: 700;
}

.focus__hint {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  line-height: 1.6;
}

.focus__notice {
  padding: var(--space-2) var(--space-3);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background: var(--color-cream);
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
  line-height: 1.6;
}

.focus__notice--warning {
  background: var(--color-warning-light);
  color: var(--color-warning);
}

.focus__group {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: var(--space-2);
}

.focus__label {
  flex: none;
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
  font-weight: 600;
}

.position-select {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--space-3);
}

.position-select__select {
  min-width: 0;
  flex: 1 1 230px;
}

.position-meta {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
  margin-top: var(--space-4);
}

.position-meta__desc {
  color: var(--color-text);
  line-height: 1.7;
}

.position-meta__chips {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
}

.position-meta__chips span {
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
  font-variant-numeric: tabular-nums;
}
.position-meta__chips span + span {
  border-left: 1px solid var(--color-border);
  padding-left: 8px;
}
.focus-chips,
.skill-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.focus-chips li,
.skill-chips li {
  max-width: 100%;
  flex-wrap: wrap;
  display: inline-flex;
  align-items: baseline;
  gap: 4px;
  padding: 4px 9px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-pill);
  background: var(--color-cream);
  color: var(--color-text);
  font-size: var(--font-size-xs);
}

.focus-chips li {
  color: var(--color-success);
  background: var(--color-success-light);
}
.focus-chips--gap li {
  color: var(--color-warning);
  background: var(--color-warning-light);
}
.skill-chips small,
.focus-chips small {
  font-size: inherit;
  font-variant-numeric: tabular-nums;
}
.skill-chips small {
  color: var(--color-text-secondary);
}
.mode-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--space-3);
}

.mode-card {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 6px;
  padding: var(--space-4);
  border: 1px solid var(--color-border-strong);
  border-radius: var(--radius-xl);
  background: var(--color-cream);
  color: var(--color-text);
  text-align: left;
  cursor: pointer;
  transition:
    background-color var(--transition-fast),
    border-color var(--transition-fast);
}
.mode-card:hover:not(.mode-card--disabled, .mode-card--active) {
  background: var(--color-paper);
  border-color: var(--color-focus);
}
.mode-card--active {
  border-color: var(--color-success);
  background: var(--color-success-light);
  box-shadow: inset 0 0 0 1px var(--color-success);
}
.mode-card--disabled {
  cursor: not-allowed;
  background: var(--color-disabled-bg);
}
.mode-card__icon {
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  border-radius: var(--radius-md);
  background: var(--color-linen);
}
.mode-card--active .mode-card__icon {
  background: var(--color-success);
  color: var(--color-cream);
}
.mode-card strong {
  font-size: var(--font-size-base);
}
.mode-card span:not([class]),
.mode-card em {
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
  line-height: 1.6;
}
.mode-card em {
  margin-top: auto;
  font-style: normal;
  font-weight: 600;
}
.mode-card--disabled em {
  color: var(--color-warning);
}
.mode-card__selected {
  position: absolute;
  right: 16px;
  top: 20px;
  color: var(--color-success);
  font-size: var(--font-size-sm);
  font-weight: 600;
}

.capability-note {
  display: flex;
  align-items: flex-start;
  gap: var(--space-2);
  margin-top: var(--space-3);
  padding: var(--space-3);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  font-size: var(--font-size-xs);
  line-height: 1.6;
}

.capability-note--warning {
  background: var(--color-warning-light);
  color: var(--color-warning);
}

.capability-note--info {
  background: var(--color-cream);
  color: var(--color-text-secondary);
}

.capability-note--success {
  background: var(--color-success-light);
  color: var(--color-success);
}

.field {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
}

.field :deep(.el-slider) {
  padding-inline: 18px;
  margin-bottom: 24px;
}
.field :deep(.el-slider__marks-text) {
  white-space: nowrap;
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
}

.field-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--space-4);
  margin-top: var(--space-5);
}

.field__head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--space-3);
}

.field__head label {
  color: var(--color-text);
  font-size: var(--font-size-sm);
  font-weight: 600;
}

.field__head strong {
  color: var(--color-primary);
  font-size: var(--font-size-sm);
}

.field__hint {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  line-height: 1.6;
}

.option-group {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
}
.option-group :deep(.el-radio-button__inner) {
  width: 100%;
  padding: 12px 0;
}
.option-group :deep(.el-radio-button.is-active .el-radio-button__inner) {
  background: var(--color-success-light);
  color: var(--color-success);
  font-weight: 700;
  border-color: var(--color-success);
  box-shadow: inset 0 0 0 1px var(--color-success);
}
.setup__aside {
  position: sticky;
  max-height: var(--content-viewport-height);
  overflow-y: auto;
  scroll-padding: 8px;
  /* 滚动发生在 AppShell 的 .content 内：top 相对内容盒顶部，0 即与内容区上留白对齐。 */
  top: 0;
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
}

.setup__aside > * {
  flex: none;
}
.summary__header h2 {
  margin-top: var(--space-1);
  font: 500 var(--font-size-section)/1.4 var(--font-serif);
}

.summary__header p {
  color: var(--color-text-tertiary);
  font-family: var(--font-mono);
  font-size: var(--font-size-xs);
}

.summary__eyebrow {
  color: var(--color-primary);
  font-size: var(--font-size-xs);
  font-weight: 700;
}

.summary__list {
  display: flex;
  flex-direction: column;
  gap: 0;
  margin: var(--space-4) 0;
}

.summary__list div {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--space-3);
  padding: 9px 0;
  border-bottom: 1px solid var(--color-border);
}

.summary__list dt {
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
}

.summary__list dd {
  margin: 0;
  font-size: var(--font-size-sm);
  font-weight: 700;
}

.summary__resume {
  max-width: 62%;
  overflow-wrap: anywhere;
  text-align: right;
}

.summary__error {
  padding: var(--space-3);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-danger-light);
  color: var(--color-danger);
  font-size: var(--font-size-xs);
  line-height: 1.6;
}

.summary__trace {
  margin-top: 6px;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  word-break: break-all;
}

.summary__submit {
  width: 100%;
  margin-top: var(--space-2);
}

.summary__note {
  margin-top: var(--space-3);
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  line-height: 1.6;
}

.aside-tip h3 {
  font-size: var(--font-size-sm);
  font-weight: 700;
}

.aside-tip ul {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin: var(--space-2) 0 0;
  padding-left: 18px;
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
  line-height: 1.65;
}

@media (max-width: 1080px) {
  .setup__layout {
    grid-template-columns: minmax(0, 1fr);
  }

  .setup__aside {
    position: static;
    max-height: none;
    overflow: visible;
  }
}

@media (max-width: 720px) {
  .setup__header {
    display: grid;
    grid-template-columns: 1fr auto;
    gap: var(--space-2);
  }
  .setup__header > div {
    display: contents;
  }
  .setup__header .el-button {
    grid-column: 2;
    grid-row: 1/3;
    align-self: center;
  }
  .setup__subtitle {
    grid-column: 1/-1;
    margin: 0;
  }
  .setup__title {
    margin: 0;
  }

  .mode-grid,
  .field-grid {
    grid-template-columns: minmax(0, 1fr);
  }

  .section__header--with-switch {
    display: grid;
    grid-template-columns: auto 1fr auto;
  }
  .section__heading {
    display: contents;
  }
  .section__heading p {
    grid-row: 2;
    grid-column: 1/-1;
  }
  .section__title {
    align-self: center;
  }
  .position-select__select {
    flex-basis: 180px;
  }
}
</style>
