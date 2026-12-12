<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  ArrowRight,
  Briefcase,
  Clock,
  MagicStick,
  Refresh,
  TrendCharts,
} from '@element-plus/icons-vue'
import dayjs from 'dayjs'

import { errorMessage } from '@/api/http'
import { getHistory, getRecommendations } from '@/api/growth'
import { listPositions } from '@/api/position'
import GlassPanel from '@/components/common/GlassPanel.vue'
import LoadingSkeleton from '@/components/common/LoadingSkeleton.vue'
import HandbookArt from '@/components/layout/HandbookArt.vue'
import StatusTag from '@/components/interview/StatusTag.vue'
import { useAuthStore } from '@/stores/auth'
import type { HistoryItemVO, RecommendationVO } from '@/types/growth'
import type { PositionVO } from '@/types/position'
import { INTERVIEW_MODE_LABELS } from '@/utils/constants'
import { formatDateTime, formatNumber, formatScore, truncate } from '@/utils/format'
import { scoreTone } from '@/utils/score'

const router = useRouter()
const auth = useAuthStore()

const positions = ref<PositionVO[]>([])
const history = ref<HistoryItemVO[]>([])
const historyTotal = ref(0)
const recommendations = ref<RecommendationVO[]>([])
const loading = ref(true)
const recommendationsLoading = ref(false)
const positionsError = ref('')
const historyError = ref('')
const recommendationsError = ref('')

const greeting = computed(() => {
  const hour = new Date().getHours()
  if (hour < 6) return '夜深了'
  if (hour < 12) return '上午好'
  if (hour < 18) return '下午好'
  return '晚上好'
})

const todayLabel = computed(() => dayjs().format('YYYY 年 M 月 D 日'))

const lastInterview = computed(() => history.value[0] ?? null)
const latestScore = computed(() => {
  const scored = history.value.find(
    (item) => item.status === 'FINISHED' || item.status === 'TIMEOUT',
  )
  return scored?.totalScore ?? null
})
const topRecommendation = computed(() => recommendations.value[0] ?? null)
const topResource = computed(() => topRecommendation.value?.resources?.[0] ?? null)
const resultCount = computed(
  () =>
    history.value.filter((item) => item.status === 'FINISHED' || item.status === 'TIMEOUT').length,
)

const quickActions = computed(() => [
  {
    key: 'start',
    title: '开始一场面试',
    description: positions.value.length > 1 ? '选择岗位与面试设置' : '按岗位能力模型组卷',
    icon: Briefcase,
    tone: 'primary',
    action: startInterview,
  },
  {
    key: 'history',
    title: '面试历史',
    description:
      loading.value || historyError.value
        ? '继续练习或复盘'
        : `${historyTotal.value} 场记录，可继续或复盘`,
    icon: Clock,
    tone: 'success',
    action: () => router.push('/history'),
  },
  {
    key: 'growth',
    title: '能力成长',
    description: '查看技能与成长曲线',
    icon: TrendCharts,
    tone: 'lake',
    action: () => router.push('/growth'),
  },
  {
    key: 'recommendations',
    title: '学习推荐',
    description: '查看资源与错题重练',
    icon: MagicStick,
    tone: 'warning',
    action: () => router.push('/recommendations'),
  },
])

function startInterview(positionId?: number): void {
  if (positionId != null) {
    void router.push({ name: 'interview-setup', query: { positionId: String(positionId) } })
    return
  }
  if (positions.value.length === 1) {
    startInterview(positions.value[0].id)
    return
  }
  void router.push('/positions')
}

function isActive(item: HistoryItemVO): boolean {
  return item.status === 'WAITING_USER' || item.status === 'PROCESSING_AI'
}

function recentActionLabel(item: HistoryItemVO): string {
  if (isActive(item)) return '继续面试'
  if (item.status === 'FINISHED' || item.status === 'TIMEOUT') return '查看报告'
  if (item.status === 'ABORTED') return '重新开始'
  return '进入房间'
}

function handleRecentAction(item: HistoryItemVO): void {
  if (isActive(item) || item.status === 'CREATED') {
    void router.push({ name: 'interview-room', params: { id: String(item.sessionId) } })
    return
  }
  if (item.status === 'FINISHED' || item.status === 'TIMEOUT') {
    void router.push({ name: 'interview-report', params: { id: String(item.sessionId) } })
    return
  }
  startInterview(item.positionId)
}

function goRecommendations(): void {
  const positionId = positions.value[0]?.id
  void router.push({
    name: 'recommendations',
    query: positionId != null ? { positionId: String(positionId) } : undefined,
  })
}

async function loadRecommendations(positionId?: number): Promise<void> {
  if (positionId == null) {
    recommendations.value = []
    return
  }
  recommendationsLoading.value = true
  recommendationsError.value = ''
  try {
    recommendations.value = await getRecommendations(positionId)
  } catch (error) {
    recommendations.value = []
    recommendationsError.value = errorMessage(error, '学习推荐暂时不可用')
  } finally {
    recommendationsLoading.value = false
  }
}

async function load(): Promise<void> {
  loading.value = true
  positionsError.value = ''
  historyError.value = ''
  recommendationsError.value = ''

  const [positionResult, historyResult] = await Promise.allSettled([
    listPositions(),
    getHistory({ page: 1, size: 5 }),
  ])

  if (positionResult.status === 'fulfilled') {
    positions.value = positionResult.value
  } else {
    positions.value = []
    positionsError.value = errorMessage(positionResult.reason, '岗位加载失败')
  }

  if (historyResult.status === 'fulfilled') {
    history.value = historyResult.value.records ?? []
    historyTotal.value = historyResult.value.total ?? 0
  } else {
    history.value = []
    historyTotal.value = 0
    historyError.value = errorMessage(historyResult.reason, '最近面试加载失败')
  }

  loading.value = false
  await loadRecommendations(positions.value[0]?.id)
}

onMounted(() => {
  void load()
})
</script>

<template>
  <div class="home">
    <GlassPanel tone="strong" class="hero" :padded="false">
      <div class="hero__main">
        <p class="hero__eyebrow">成长手册 · {{ todayLabel }}</p>
        <h1 class="hero__title">
          {{ greeting }}，<span :title="auth.displayName">{{ auth.displayName }}</span>
        </h1>
        <p class="hero__subtitle">选一个目标岗位，练习多轮问答，再对照报告复盘。</p>
        <div class="hero__actions">
          <el-button
            type="primary"
            size="large"
            class="hero__cta"
            data-testid="home-start"
            @click="startInterview()"
          >
            开始面试
            <el-icon><ArrowRight /></el-icon>
          </el-button>
          <el-button size="large" plain @click="router.push('/positions')">
            查看岗位能力模型
          </el-button>
        </div>
      </div>

      <HandbookArt class="hero__art" />
      <div class="hero__stats" role="group" aria-label="我的面试概况" :aria-busy="loading">
        <div class="hero__stat">
          <span class="hero__stat-label">累计面试</span>
          <strong class="hero__stat-value">{{
            loading || historyError ? '—' : formatNumber(historyTotal)
          }}</strong>
          <span class="hero__stat-unit">场</span>
        </div>
        <div class="hero__stat">
          <span class="hero__stat-label">已出分场次</span>
          <strong class="hero__stat-value">{{
            loading || historyError ? '—' : resultCount
          }}</strong>
          <span class="hero__stat-unit">场</span>
        </div>
        <div class="hero__stat">
          <span class="hero__stat-label">最近总分</span>
          <strong
            class="hero__stat-value"
            :class="
              loading || latestScore == null
                ? 'text-muted'
                : `score score--${scoreTone(latestScore)}`
            "
          >
            {{ loading || latestScore == null ? '—' : formatScore(latestScore) }}
          </strong>
          <span class="hero__stat-unit">分</span>
        </div>
      </div>
    </GlassPanel>

    <section class="quick-grid" aria-label="快捷入口">
      <button
        v-for="action in quickActions"
        :key="action.key"
        type="button"
        class="quick-card"
        :class="`quick-card--${action.tone}`"
        @click="action.action()"
      >
        <span class="quick-card__icon" aria-hidden="true">
          <el-icon :size="20"><component :is="action.icon" /></el-icon>
        </span>
        <span class="quick-card__body">
          <strong>{{ action.title }}</strong>
          <span>{{ action.description }}</span>
        </span>
        <el-icon class="quick-card__arrow" :size="15"><ArrowRight /></el-icon>
      </button>
    </section>

    <LoadingSkeleton v-if="loading" type="card" :rows="4" />

    <div v-else class="home__grid">
      <GlassPanel class="panel" :padded="false">
        <header class="panel__header">
          <div>
            <h2 class="panel__title">最近面试</h2>
            <p class="panel__subtitle">从上次停下的地方继续，或回看已生成的报告。</p>
          </div>
          <el-button text :icon="Refresh" @click="load">刷新</el-button>
        </header>

        <div v-if="historyError" class="panel__error" role="alert">
          <span>{{ historyError }}</span>
          <el-button text type="primary" @click="load">重试</el-button>
        </div>

        <div v-else-if="lastInterview" class="recent">
          <div class="recent__main">
            <div class="recent__badges">
              <StatusTag :status="lastInterview.status" size="small" />
              <el-tag effect="plain" size="small" round>
                {{ INTERVIEW_MODE_LABELS[lastInterview.mode] }}
              </el-tag>
              <el-tag effect="plain" size="small" round>
                难度 {{ lastInterview.difficulty }}
              </el-tag>
            </div>
            <h3 class="recent__position">
              {{ lastInterview.positionName || `岗位 #${lastInterview.positionId}` }}
            </h3>
            <p class="recent__meta">
              开始于 {{ formatDateTime(lastInterview.startedAt) }} · 计划
              {{ lastInterview.plannedRounds }} 轮 ·
              {{
                lastInterview.status === 'FINISHED' || lastInterview.status === 'TIMEOUT'
                  ? `已完成 ${lastInterview.plannedRounds} 轮`
                  : `当前 ${Math.min(lastInterview.currentRound + 1, lastInterview.plannedRounds)} / ${lastInterview.plannedRounds}`
              }}
            </p>
          </div>
          <div class="recent__score">
            <span>总分</span>
            <strong
              :class="
                lastInterview.totalScore == null
                  ? 'text-muted'
                  : `score score--${scoreTone(lastInterview.totalScore)}`
              "
            >
              {{ lastInterview.totalScore == null ? '—' : formatScore(lastInterview.totalScore) }}
            </strong>
          </div>
          <el-button
            type="primary"
            class="recent__action"
            data-testid="recent-action"
            @click="handleRecentAction(lastInterview)"
          >
            {{ recentActionLabel(lastInterview) }}
          </el-button>
        </div>

        <div v-else class="recent recent--empty">
          <el-icon class="recent__empty-art" :size="28" aria-hidden="true"><Briefcase /></el-icon>
          <div>
            <h3>还没有面试记录</h3>
            <p>选择目标岗位，完成第一场文字模拟面试，系统会为你生成可解释的评估报告。</p>
          </div>
          <el-button type="primary" @click="startInterview()">开始第一场面试</el-button>
        </div>

        <ul
          v-if="lastInterview && history.length > 1"
          class="recent-list"
          aria-label="更早的面试记录"
        >
          <li v-for="item in history.slice(1, 3)" :key="item.sessionId">
            <button
              type="button"
              class="recent-list__item"
              :aria-label="`查看 ${item.positionName || '岗位'} 的面试记录`"
              @click="handleRecentAction(item)"
            >
              <span class="recent-list__body">
                <strong>{{ item.positionName || `岗位 #${item.positionId}` }}</strong>
                <small>
                  {{ formatDateTime(item.startedAt) }} · {{ INTERVIEW_MODE_LABELS[item.mode] }}
                </small>
              </span>
              <StatusTag :status="item.status" size="small" class="recent-list__status" />
              <strong
                class="recent-list__score"
                :class="
                  item.totalScore == null
                    ? 'text-muted'
                    : `score score--${scoreTone(item.totalScore)}`
                "
              >
                {{ item.totalScore == null ? '—' : formatScore(item.totalScore) }}
              </strong>
              <el-icon class="recent-list__arrow" :size="14"><ArrowRight /></el-icon>
            </button>
          </li>
        </ul>

        <footer v-if="history.length > 1" class="panel__footer">
          <span>共 {{ historyTotal }} 场记录</span>
          <el-button text type="primary" @click="router.push('/history')">
            查看全部历史
            <el-icon><ArrowRight /></el-icon>
          </el-button>
        </footer>
      </GlassPanel>

      <GlassPanel class="panel panel--recommend" :padded="false">
        <header class="panel__header">
          <div>
            <h2 class="panel__title">下一步建议</h2>
            <p class="panel__subtitle">基于最近一场报告与掌握度生成。</p>
          </div>
          <MagicStick class="panel__header-icon" aria-hidden="true" />
        </header>

        <LoadingSkeleton v-if="recommendationsLoading" type="list" :rows="3" />

        <div v-else-if="recommendationsError" class="panel__error" role="alert">
          <span>{{ recommendationsError }}</span>
          <el-button text type="primary" @click="loadRecommendations(positions[0]?.id)">
            重试
          </el-button>
        </div>

        <div v-else-if="topRecommendation" class="recommend">
          <p class="recommend__eyebrow">优先练习</p>
          <h3 class="recommend__skill">{{ topRecommendation.skillName }}</h3>
          <p class="recommend__reason">
            {{ topRecommendation.weaknessReasons[0] || '继续通过模拟面试积累该技能证据。' }}
          </p>
          <div v-if="topResource" class="recommend__resource">
            <span class="recommend__resource-label">推荐资源</span>
            <strong>{{ truncate(topResource.title, 42) }}</strong>
          </div>
          <el-button type="primary" plain class="recommend__cta" @click="goRecommendations">
            查看完整推荐
            <el-icon><ArrowRight /></el-icon>
          </el-button>
        </div>

        <div v-else class="panel__empty">
          <p>完成一场面试后，这里会展示最需要补齐的技能与学习资源。</p>
          <el-button text type="primary" @click="startInterview()">先完成一场面试</el-button>
        </div>
      </GlassPanel>
    </div>

    <section class="positions" aria-label="岗位入口">
      <header class="positions__header">
        <div>
          <h2 class="positions__title">岗位入口</h2>
          <p class="positions__subtitle">不同岗位使用独立能力模型与题库，评分口径随之切换。</p>
        </div>
        <el-button text type="primary" @click="router.push('/positions')">
          全部岗位
          <el-icon><ArrowRight /></el-icon>
        </el-button>
      </header>

      <LoadingSkeleton v-if="loading" type="list" :rows="2" />
      <div v-else-if="positionsError" class="panel__error" role="alert">
        <span>{{ positionsError }}</span>
        <el-button text type="primary" @click="load">重试</el-button>
      </div>

      <div v-else-if="positions.length === 0" class="positions__empty">
        <p>暂无可面试岗位，请联系管理员启用岗位。</p>
      </div>

      <div v-else class="positions__grid">
        <GlassPanel
          v-for="position in positions"
          :key="position.id"
          hoverable
          class="position-card"
          :padded="false"
        >
          <div class="position-card__top">
            <span class="position-card__code">{{ position.code }}</span>
            <el-tag effect="plain" size="small" round>
              默认 {{ position.defaultRounds }} 轮
            </el-tag>
          </div>
          <h3 class="position-card__name">{{ position.name }}</h3>
          <p class="position-card__desc">
            {{ position.description || '岗位能力模型配置中，可进入详情查看技能权重。' }}
          </p>
          <div class="position-card__actions">
            <el-button
              text
              type="primary"
              @click="router.push({ name: 'position-detail', params: { id: String(position.id) } })"
            >
              查看能力模型
              <el-icon><ArrowRight /></el-icon>
            </el-button>
            <el-button type="primary" @click="startInterview(position.id)">开始面试</el-button>
          </div>
        </GlassPanel>
      </div>
    </section>
  </div>
</template>

<style scoped>
.home {
  --panel-space: var(--space-5);
  display: flex;
  flex-direction: column;
  gap: var(--space-5);
  padding-bottom: var(--space-5);
  overflow-wrap: anywhere;
  container-type: inline-size;
}

.home .el-button + .el-button {
  margin-left: 0;
}

.hero {
  display: grid;
  grid-template-columns: minmax(0, 1.6fr) minmax(160px, 1fr) minmax(180px, 0.8fr);
  align-items: center;
  gap: var(--space-5);
  padding: var(--space-6);
}

.hero__eyebrow,
.recommend__eyebrow {
  color: var(--color-success);
  font-size: var(--font-size-sm);
  font-weight: 600;
}

.hero__title {
  display: -webkit-box;
  margin-top: var(--space-2);
  overflow: hidden;
  font: 500 var(--font-size-page) / 1.35 var(--font-serif);
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.hero__subtitle {
  margin-top: var(--space-2);
  color: var(--color-text-secondary);
}

.hero__actions,
.position-card__actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--space-2);
}

.hero__actions {
  gap: var(--space-3);
  margin-top: var(--space-5);
}

.hero__cta {
  min-width: 140px;
}

.hero__art {
  width: 100%;
  max-width: 300px;
  justify-self: center;
}

.hero__stats {
  display: grid;
  padding-left: var(--space-5);
  border-left: 1px solid var(--color-border);
}

.hero__stat {
  display: flex;
  align-items: baseline;
  gap: var(--space-1);
  padding-block: var(--space-2);
  font-size: var(--font-size-sm);
}

.hero__stat + .hero__stat {
  border-top: 1px solid var(--color-border);
}

.hero__stat-label {
  flex: 1;
  color: var(--color-text-secondary);
}

.hero__stat-value,
.recent__score strong {
  font-size: var(--font-size-xl);
  font-variant-numeric: tabular-nums;
  font-weight: 600;
}

.hero__stat-unit {
  color: var(--color-text-secondary);
}

/* 快捷入口 */
.quick-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--space-3);
}

.quick-card {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  min-width: 0;
  padding: var(--space-4);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-xl);
  background: var(--color-paper);
  color: var(--color-text);
  text-align: left;
  font-size: var(--font-size-base);
  line-height: 1.5;
  cursor: pointer;
  transition: background-color var(--transition-fast);
}

.quick-card:hover {
  background-color: var(--color-primary-light);
}

.quick-card__icon {
  display: grid;
  flex: none;
  place-items: center;
  width: 40px;
  height: 40px;
  border-radius: var(--radius-lg);
  background: var(--color-linen);
}

.quick-card--success .quick-card__icon {
  background: var(--color-success-light);
  color: var(--color-success);
}

.quick-card--lake .quick-card__icon {
  background: color-mix(in srgb, var(--color-lake) 20%, var(--color-cream));
}

.quick-card--warning .quick-card__icon {
  background: var(--color-warning-light);
  color: var(--color-warning);
}

.quick-card__body,
.recent-list__body {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
}

.quick-card__body span,
.panel__subtitle,
.positions__subtitle,
.recent__meta,
.recent--empty p,
.recent-list__body small,
.recommend__resource-label,
.position-card__desc {
  margin-top: 2px;
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
}

.quick-card__arrow,
.recent-list__arrow {
  flex: none;
  color: var(--color-text-secondary);
}

/* 最近面试和建议 */
.home__grid {
  display: grid;
  grid-template-columns: minmax(0, 1.6fr) minmax(300px, 1fr);
  gap: var(--space-5);
  align-items: start;
}

.panel {
  display: flex;
  flex-direction: column;
  padding: var(--panel-space);
  gap: var(--space-4);
}

.panel__header,
.panel__footer,
.panel__error,
.positions__header,
.position-card__top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-2);
}

.panel__header-icon {
  flex: none;
  width: 24px;
  color: var(--color-success);
}

.panel__title,
.positions__title,
.position-card__name {
  font: 500 var(--font-size-section) / 1.4 var(--font-serif);
}

.panel__error {
  align-items: center;
  flex-wrap: wrap;
  padding: var(--space-3);
  border-radius: var(--radius-lg);
  background: var(--color-danger-light);
  color: var(--color-danger);
  font-size: var(--font-size-sm);
}

.panel__empty,
.recommend {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
}

.panel__empty {
  color: var(--color-text-secondary);
  align-items: flex-start;
}

.panel__footer {
  align-items: center;
  flex-wrap: wrap;
  padding-top: var(--space-3);
  border-top: 1px solid var(--color-border);
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
}

.recent {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--space-4);
  padding: var(--space-4);
  border-radius: var(--radius-xl);
  background: var(--color-bg);
}

.recent__main,
.recent--empty > div {
  flex: 1 1 220px;
  min-width: 0;
}

.recent__badges {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: var(--space-2);
}

.recent__position,
.recent--empty h3 {
  font-size: var(--font-size-md);
  font-weight: 600;
}

.recent__score {
  display: flex;
  flex-direction: column;
  align-items: center;
  min-width: 64px;
  padding-left: var(--space-4);
  border-left: 1px solid var(--color-border);
}

.recent__score span {
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
}

.recent__empty-art {
  color: var(--color-success);
}

.recent-list {
  margin: 0;
  padding: 0;
  list-style: none;
}

.recent-list li + li {
  border-top: 1px solid var(--color-border);
}

.recent-list__item {
  display: flex;
  width: 100%;
  align-items: center;
  gap: var(--space-3);
  padding: var(--space-2);
  border: 0;
  border-radius: var(--radius-md);
  background: transparent;
  color: var(--color-text);
  font-size: var(--font-size-base);
  line-height: 1.6;
  text-align: left;
  cursor: pointer;
  transition: background-color var(--transition-fast);
}

.recent-list__item:hover {
  background: var(--color-bg);
}

.recent-list__body strong {
  overflow: hidden;
  font-weight: 500;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.recent-list__score {
  min-width: 48px;
  font-variant-numeric: tabular-nums;
  text-align: right;
}

.recommend__skill {
  font-size: var(--font-size-lg);
  font-weight: 600;
}

.recommend__reason {
  color: var(--color-text-secondary);
}

.recommend__resource {
  display: grid;
  gap: var(--space-1);
  margin-top: var(--space-2);
  padding: var(--space-3);
  border-radius: var(--radius-lg);
  background: var(--color-bg);
}

.recommend__cta {
  align-self: flex-start;
  margin-top: var(--space-2);
}

/* 岗位入口 */
.positions {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: var(--space-4);
}

.positions__empty {
  padding: var(--panel-space);
  border: 1px dashed var(--color-border-strong);
  border-radius: var(--radius-2xl);
  color: var(--color-text-secondary);
  text-align: center;
}

.positions__grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--space-5);
}

.position-card {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  padding: var(--panel-space);
}

.position-card__top {
  flex-wrap: wrap;
}

.position-card__code {
  color: var(--color-text-secondary);
  font-family: var(--font-mono);
  font-size: var(--font-size-sm);
}

.position-card__desc {
  display: -webkit-box;
  overflow: hidden;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.position-card__actions {
  justify-content: space-between;
  margin-top: auto;
  padding-top: var(--space-2);
}

/* 以可用内容宽度响应侧栏收展。 */
@container (max-width: 960px) {
  .hero {
    grid-template-columns: minmax(0, 1fr) minmax(170px, 0.5fr);
    padding: var(--space-5);
  }

  .hero__art,
  .quick-card__arrow {
    display: none;
  }

  .quick-card {
    gap: var(--space-2);
    padding: var(--space-3);
  }

  .home__grid {
    grid-template-columns: minmax(0, 1fr);
  }
}

@container (max-width: 760px) {
  .quick-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .positions__grid {
    grid-template-columns: repeat(auto-fit, minmax(min(100%, 308px), 1fr));
  }
}

@container (max-width: 640px) {
  .hero {
    grid-template-columns: minmax(0, 1fr);
    gap: var(--space-4);
    padding: var(--space-4);
  }

  .hero__actions {
    gap: var(--space-2);
    margin-top: var(--space-4);
  }

  .hero__actions .el-button {
    flex: 1 1 auto;
    padding-inline: var(--space-3);
    min-width: 0;
  }

  .hero__stats {
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: var(--space-1);
    padding: var(--space-3) 0 0;
    border-top: 1px solid var(--color-border);
    border-left: none;
  }

  .hero__stat {
    flex-wrap: wrap;
    justify-content: center;
    gap: 0 2px;
    padding: 0;
    line-height: 1.4;
  }

  .hero__stat + .hero__stat {
    border-top: none;
  }

  .hero__stat-label {
    flex: 1 0 100%;
    text-align: center;
  }

  .hero__stat-value {
    font-size: var(--font-size-lg);
  }

  .quick-grid {
    gap: var(--space-2);
  }

  .quick-card {
    display: grid;
    grid-template-columns: auto 1fr;
    gap: var(--space-1) var(--space-2);
  }

  .quick-card__icon {
    width: 28px;
    height: 28px;
    border-radius: var(--radius-md);
  }

  .quick-card__body {
    display: contents;
  }

  .quick-card__body span {
    grid-column: 1 / -1;
    margin: 0;
  }

  .recent {
    gap: var(--space-3);
  }

  .recent__main {
    flex-basis: 100%;
  }

  .recent__score {
    flex: 1;
    flex-direction: row;
    align-items: baseline;
    gap: var(--space-2);
    padding: 0;
    border-left: none;
  }

  .recent-list__item {
    display: grid;
    grid-template-columns: 1fr auto auto;
    gap: var(--space-1);
  }

  .recent-list__body {
    grid-column: 1 / -1;
  }

  .recent-list__status {
    justify-self: start;
  }
}

@container (max-width: 316px) {
  .quick-card {
    grid-template-columns: 1fr;
  }

  .hero__actions .el-button,
  .position-card__actions .el-button {
    flex-basis: 100%;
  }
}

@media (max-width: 768px) {
  .home {
    --panel-space: var(--space-4);
  }
}
</style>
