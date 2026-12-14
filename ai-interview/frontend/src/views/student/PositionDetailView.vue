<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowLeft,
  ArrowRight,
  DataAnalysis,
  Refresh,
  WarningFilled,
} from '@element-plus/icons-vue'

import { errorMessage, isBizError } from '@/api/http'
import { getPosition, getPositionSkills } from '@/api/position'
import AppPageHeader from '@/components/common/AppPageHeader.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import ErrorState from '@/components/common/ErrorState.vue'
import GlassPanel from '@/components/common/GlassPanel.vue'
import LoadingSkeleton from '@/components/common/LoadingSkeleton.vue'
import type { PositionVO, SkillVO } from '@/types/position'
import { formatPercent } from '@/utils/format'

const route = useRoute()
const router = useRouter()

const position = ref<PositionVO | null>(null)
const skills = ref<SkillVO[]>([])
const loading = ref(true)
const error = ref('')
const errorCode = ref<number | null>(null)
const traceId = ref('')
const notFound = ref(false)

const positionId = computed(() => {
  const parsed = Number(route.params.id)
  return Number.isInteger(parsed) && parsed > 0 ? parsed : null
})

const totalWeight = computed(() =>
  skills.value.reduce((sum, skill) => sum + (skill.weight || 0), 0),
)
const weightValid = computed(() => Math.abs(totalWeight.value - 1) <= 0.01)
const canStart = computed(() => skills.value.length > 0 && !!position.value)

const scoreRules = [
  { label: '内容正确性', weight: '50%', description: '得分点覆盖、技术准确性、深度与证据' },
  { label: '表达与逻辑', weight: '30%', description: '结构化表达、因果衔接、沟通清晰度' },
  { label: '应变与追问', weight: '10%', description: '追问响应质量、边界条件与取舍' },
  { label: '岗位匹配', weight: '10%', description: '技能关键词、真实场景与岗位要求' },
]

async function load(): Promise<void> {
  if (positionId.value == null) {
    error.value = '岗位编号无效'
    errorCode.value = 40401
    loading.value = false
    return
  }
  loading.value = true
  error.value = ''
  errorCode.value = null
  traceId.value = ''
  notFound.value = false

  const [positionResult, skillResult] = await Promise.allSettled([
    getPosition(positionId.value),
    getPositionSkills(positionId.value),
  ])

  if (positionResult.status === 'fulfilled') {
    position.value = positionResult.value
  } else {
    position.value = null
    if (isBizError(positionResult.reason) && positionResult.reason.code === 40401) {
      notFound.value = true
    } else {
      error.value = errorMessage(positionResult.reason, '岗位详情加载失败')
      errorCode.value = isBizError(positionResult.reason) ? positionResult.reason.code : null
      traceId.value = isBizError(positionResult.reason) ? (positionResult.reason.traceId ?? '') : ''
    }
    loading.value = false
    return
  }

  if (skillResult.status === 'fulfilled') {
    skills.value = skillResult.value
  } else {
    skills.value = []
    error.value = errorMessage(skillResult.reason, '能力模型加载失败')
    errorCode.value = isBizError(skillResult.reason) ? skillResult.reason.code : null
    traceId.value = isBizError(skillResult.reason) ? (skillResult.reason.traceId ?? '') : ''
  }
  loading.value = false
}

function goSetup(): void {
  if (positionId.value == null) return
  void router.push({ name: 'interview-setup', query: { positionId: String(positionId.value) } })
}

function goBack(): void {
  void router.push('/positions')
}

watch(
  () => route.params.id,
  () => {
    void load()
  },
  { immediate: true },
)
</script>

<template>
  <div class="position-detail">
    <AppPageHeader :title="position?.name || '岗位详情'" show-back back-to="/positions">
      <template #actions>
        <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
        <el-button v-if="canStart" type="primary" data-testid="detail-start" @click="goSetup">
          开始面试
          <el-icon><ArrowRight /></el-icon>
        </el-button>
      </template>
    </AppPageHeader>

    <LoadingSkeleton v-if="loading" type="card" :rows="4" />

    <GlassPanel v-else-if="notFound" :padded="false">
      <EmptyState
        title="岗位不存在或已停用"
        description="该岗位可能已被管理员停用，返回岗位列表查看当前可面试的岗位。"
        action-text="返回岗位列表"
        @action="goBack"
      />
    </GlassPanel>

    <ErrorState
      v-else-if="error && !position"
      title="岗位详情加载失败"
      :message="error"
      :code="errorCode ?? undefined"
      :trace-id="traceId"
      @retry="load"
    />

    <template v-else-if="position">
      <div v-if="error" class="position-detail__error" role="alert">
        <span>{{ error }}</span>
        <el-button text type="primary" @click="load">重试</el-button>
      </div>

      <div class="position-detail__grid">
        <GlassPanel class="summary-card" tone="strong">
          <div class="summary-card__main">
            <span class="summary-card__code">{{ position.code }}</span>
            <h2 class="summary-card__title">岗位概览</h2>
            <p class="summary-card__desc">
              {{ position.description || '该岗位暂未填写描述。' }}
            </p>
          </div>
          <dl class="summary-card__facts">
            <div>
              <dt>默认轮次</dt>
              <dd>{{ position.defaultRounds }}</dd>
            </div>
            <div>
              <dt>技能项</dt>
              <dd>{{ position.skillCount ?? skills.length }}</dd>
            </div>
            <div>
              <dt>权重合计</dt>
              <dd :class="weightValid ? 'text-success' : 'text-danger'">
                {{ formatPercent(totalWeight) }}
              </dd>
            </div>
          </dl>

          <div class="summary-card__tip">
            <strong>面试准备建议</strong>
            <p>准备一两个有量化结果的项目案例。回答时先说结论，再说明依据和取舍。</p>
          </div>
        </GlassPanel>

        <GlassPanel class="weight-card">
          <header class="weight-card__header">
            <div>
              <h2 class="weight-card__title">能力模型</h2>
              <p class="weight-card__subtitle">权重用于组卷和评分。条形表示岗位要求等级。</p>
            </div>
            <el-tag :type="weightValid ? 'success' : 'danger'" effect="light" round size="small">
              {{ weightValid ? '权重校验通过' : '权重合计异常' }}
            </el-tag>
          </header>

          <div v-if="skills.length === 0" class="weight-card__empty">
            <el-icon :size="20"><WarningFilled /></el-icon>
            <div>
              <strong>能力模型配置中</strong>
              <p>该岗位还没有技能项，暂时无法开始面试。</p>
            </div>
          </div>

          <ul v-else class="skill-list">
            <li v-for="(skill, index) in skills" :key="skill.skillCode" class="skill-row">
              <div class="skill-row__head">
                <span class="skill-row__index">{{ String(index + 1).padStart(2, '0') }}</span>
                <div class="skill-row__name">
                  <strong>{{ skill.skillName }}</strong>
                  <code>{{ skill.skillCode }}</code>
                </div>
                <span class="skill-row__weight">权重 {{ formatPercent(skill.weight) }}</span>
              </div>
              <p v-if="skill.description" class="skill-row__desc">{{ skill.description }}</p>
              <div
                v-if="skill.requiredLevel != null"
                class="skill-row__bar"
                role="img"
                :aria-label="`要求等级 ${skill.requiredLevel} / 100`"
              >
                <span
                  class="skill-row__bar-fill"
                  :style="{
                    width: `${Math.min(100, Math.max(2, skill.requiredLevel ?? 0))}%`,
                  }"
                />
              </div>
              <p v-if="skill.requiredLevel != null" class="skill-row__level">
                要求等级 {{ skill.requiredLevel }} / 100
              </p>
            </li>
          </ul>
        </GlassPanel>

        <GlassPanel class="rules-card">
          <header class="rules-card__header">
            <span class="rules-card__icon" aria-hidden="true">
              <el-icon :size="19"><DataAnalysis /></el-icon>
            </span>
            <div>
              <h2>评分口径</h2>
              <p>这里展示默认权重，管理员可按岗位调整。</p>
            </div>
          </header>
          <ul class="rules-list">
            <li v-for="rule in scoreRules" :key="rule.label">
              <div class="rules-list__head">
                <strong>{{ rule.label }}</strong>
                <span>{{ rule.weight }}</span>
              </div>
              <p>{{ rule.description }}</p>
            </li>
          </ul>
        </GlassPanel>

        <GlassPanel class="explain-card">
          <h2>这场面试会怎样进行？</h2>
          <ol class="explain-list">
            <li>
              <strong>组卷</strong>
              <span>按岗位技能权重与难度抽取 5~8 道主问题，覆盖技术/项目/场景/行为。</span>
            </li>
            <li>
              <strong>多轮追问</strong>
              <span>AI 根据回答的得分点覆盖与模糊程度追问，最多 3 次后推进下一题。</span>
            </li>
            <li>
              <strong>收卷评分</strong>
              <span>结束后异步生成报告，包含维度得分、逐题证据与改进建议。</span>
            </li>
          </ol>
          <el-button
            v-if="canStart"
            type="primary"
            size="large"
            class="explain-card__cta"
            @click="goSetup"
          >
            进入面试设置
            <el-icon><ArrowRight /></el-icon>
          </el-button>
          <el-button v-else text disabled class="explain-card__cta">
            能力模型配置完成后可开始
          </el-button>
        </GlassPanel>
      </div>

      <div class="position-detail__back">
        <el-button text @click="goBack">
          <el-icon><ArrowLeft /></el-icon>
          返回岗位列表
        </el-button>
      </div>
    </template>
  </div>
</template>

<style scoped>
.position-detail {
  display: flex;
  flex-direction: column;
  gap: var(--space-5);
  overflow-wrap: anywhere;
  padding-bottom: var(--space-6);
}

.position-detail__error {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-2);
  padding: var(--space-3) var(--space-4);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-danger-light);
  color: var(--color-danger);
  font-size: var(--font-size-base);
}

.summary-card {
  display: flex;
  flex-direction: column;
  gap: var(--space-5);
}

.summary-card__main {
  min-width: 0;
}

.summary-card__code {
  color: var(--color-primary);
  font-family: var(--font-mono);
  font-size: var(--font-size-xs);
  font-weight: 700;
  letter-spacing: 0.12em;
}

.summary-card__title {
  margin-top: var(--space-2);
  font-family: var(--font-serif);
  font-size: var(--font-size-section);
  font-weight: 500;
  line-height: 1.35;
}

.summary-card__desc {
  margin-top: var(--space-2);
  color: var(--color-text-secondary);
  font-size: var(--font-size-base);
  line-height: 1.7;
}

.summary-card__facts {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: var(--space-2);
  margin: 0;
  padding-top: var(--space-3);
  border-top: 1px solid var(--color-border);
}

.summary-card__facts div {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.summary-card__facts dt {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.summary-card__facts dd {
  margin: 0;
  font-size: var(--font-size-section);
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}

.summary-card__tip {
  padding: var(--space-3);
  border: 1px dashed var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-success-light);
}

.summary-card__tip strong {
  display: block;
  color: var(--color-primary);
  font-size: var(--font-size-xs);
  letter-spacing: 0.06em;
}

.summary-card__tip p {
  margin-top: 4px;
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
  line-height: 1.7;
}

.weight-card__header {
  flex-wrap: wrap;
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-3);
  margin-bottom: var(--space-4);
}

.weight-card__title {
  font-family: var(--font-serif);
  font-size: var(--font-size-section);
  font-weight: 500;
}

.weight-card__subtitle {
  margin-top: 2px;
  color: var(--color-text-secondary);
  font-size: var(--font-size-base);
}

.weight-card__empty {
  display: flex;
  align-items: flex-start;
  gap: var(--space-3);
  padding: var(--space-4);
  border: 1px dashed var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-warning-light);
  color: var(--color-warning);
}

.weight-card__empty strong {
  font-size: var(--font-size-base);
}

.weight-card__empty p {
  margin-top: 2px;
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
}

.skill-list {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
  margin: 0;
  padding: 0;
  list-style: none;
}

.skill-row {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: var(--space-3);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-cream);
}

.skill-row__head {
  display: flex;
  align-items: center;
  gap: var(--space-3);
}

.skill-row__index {
  flex: none;
  width: 24px;
  color: var(--color-text-tertiary);
  font-family: var(--font-mono);
  font-size: var(--font-size-xs);
}

.skill-row__name {
  display: flex;
  flex: 1;
  flex-wrap: wrap;
  align-items: baseline;
  gap: var(--space-2);
  min-width: 0;
}

.skill-row__name strong {
  font-size: var(--font-size-base);
}

.skill-row__name code {
  overflow-wrap: anywhere;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.skill-row__weight {
  flex: none;
  padding: 2px 8px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-pill);
  background: var(--color-success-light);
  color: var(--color-success);
  font-size: var(--font-size-xs);
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.skill-row__desc {
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
}

.skill-row__bar {
  height: 7px;
  overflow: hidden;
  border-radius: var(--radius-pill);
  background: var(--color-linen);
}

.skill-row__bar-fill {
  display: block;
  height: 100%;
  border-radius: inherit;
  background: var(--color-success);
}

.skill-row__level {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.position-detail__grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1.25fr);
  gap: var(--space-5);
  grid-template-rows: auto auto 1fr;
  align-items: start;
}

.rules-card__header {
  display: flex;
  align-items: flex-start;
  gap: var(--space-3);
  margin-bottom: var(--space-4);
}

.rules-card__icon {
  display: grid;
  flex: none;
  place-items: center;
  width: 38px;
  height: 38px;
  border: 1px solid var(--color-border);
  border-radius: 12px;
  background: var(--color-success-light);
  color: var(--color-primary);
}

.rules-card__header h2 {
  font-family: var(--font-serif);
  font-size: var(--font-size-section);
  font-weight: 500;
}

.rules-card__header p {
  margin-top: 2px;
  color: var(--color-text-secondary);
  font-size: var(--font-size-base);
}

.rules-list {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--space-3);
  margin: 0;
  padding: 0;
  list-style: none;
}

.rules-list li {
  padding: var(--space-3);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-cream);
}

.rules-list__head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--space-2);
}

.rules-list__head strong {
  font-size: var(--font-size-sm);
}

.rules-list__head span {
  color: var(--color-primary);
  font-size: var(--font-size-base);
  font-weight: 700;
}

.rules-list li p {
  margin-top: 4px;
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
  line-height: 1.6;
}

.explain-card h2 {
  font-family: var(--font-serif);
  font-size: var(--font-size-section);
  font-weight: 500;
}

.explain-list {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
  margin: var(--space-4) 0 0;
  padding: 0 0 0 18px;
  color: var(--color-text-secondary);
  font-size: var(--font-size-base);
}

.explain-list li {
  padding-left: 4px;
}

.explain-list strong {
  display: block;
  color: var(--color-text);
  font-size: var(--font-size-base);
}

.explain-list span {
  display: block;
  margin-top: 2px;
  line-height: 1.65;
}

.explain-card__cta {
  margin-top: var(--space-5);
}

.position-detail__back {
  display: flex;
  justify-content: flex-start;
}

.weight-card {
  grid-column: 2;
  grid-row: 1 / span 3;
}
.weight-card__header > div {
  flex: 1 1 15rem;
}

.page-header {
  margin-bottom: 0;
}
@media (max-width: 1024px) {
  .position-detail__grid {
    grid-template-columns: minmax(0, 1fr);
    grid-template-rows: auto;
  }
  .weight-card {
    grid-area: auto;
  }
}
@media (max-width: 640px) {
  .rules-list {
    grid-template-columns: minmax(0, 1fr);
  }
  .skill-row__head {
    gap: var(--space-2);
  }
  .skill-row__index {
    width: auto;
  }
  .summary-card__facts dd {
    font-size: var(--font-size-lg);
  }
}
</style>
