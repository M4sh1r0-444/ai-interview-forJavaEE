<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Clock, Refresh, Right } from '@element-plus/icons-vue'

import { getHistory } from '@/api/growth'
import { errorMessage, isBizError } from '@/api/http'
import AppPageHeader from '@/components/common/AppPageHeader.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import ErrorState from '@/components/common/ErrorState.vue'
import GlassPanel from '@/components/common/GlassPanel.vue'
import LoadingSkeleton from '@/components/common/LoadingSkeleton.vue'
import PaginationBar from '@/components/common/PaginationBar.vue'
import StatusTag from '@/components/interview/StatusTag.vue'
import { DEFAULT_PAGE_SIZES, usePagination } from '@/composables/usePagination'
import type { HistoryItemVO } from '@/types/growth'
import { INTERVIEW_MODE_LABELS } from '@/utils/constants'
import { formatDateTime, formatScore } from '@/utils/format'
import { scoreClass } from '@/utils/score'

type StatusFilter = 'all' | 'active' | 'finished' | 'aborted'

const FILTER_OPTIONS: { value: StatusFilter; label: string }[] = [
  { value: 'all', label: '全部' },
  { value: 'active', label: '进行中' },
  { value: 'finished', label: '已完成' },
  { value: 'aborted', label: '已中止' },
]

const route = useRoute()
const router = useRouter()

const pagination = usePagination<HistoryItemVO>({
  fetcher: ({ page, size }) => getHistory({ page, size }),
  pageSizes: [...DEFAULT_PAGE_SIZES],
  initialPage: 1,
  initialSize: DEFAULT_PAGE_SIZES[0],
})

const { page, size, total, records, loading, error, load, refresh } = pagination

const filter = ref<StatusFilter>('all')
let routeLoading = false
let pendingRoute = false

const pageCounts = computed(() => {
  const counts: Record<StatusFilter, number> = { all: 0, active: 0, finished: 0, aborted: 0 }
  for (const item of records.value) {
    counts.all += 1
    const group = statusGroup(item.status)
    if (group) counts[group] += 1
  }
  return counts
})

const visibleRecords = computed(() => {
  if (filter.value === 'all') return records.value
  return records.value.filter((item) => statusGroup(item.status) === filter.value)
})

const errorText = computed(() => errorMessage(error.value, '面试历史加载失败，请稍后重试'))
const errorCode = computed(() => (isBizError(error.value) ? error.value.code : undefined))
const errorTrace = computed(() => (isBizError(error.value) ? error.value.traceId : ''))
const hasHistory = computed(() => total.value > 0)
const hasVisibleRecords = computed(() => visibleRecords.value.length > 0)

function statusGroup(status: HistoryItemVO['status']): Exclude<StatusFilter, 'all'> | null {
  if (status === 'RUNNING' || status === 'WAITING_USER' || status === 'PROCESSING_AI') {
    return 'active'
  }
  if (status === 'FINISHED' || status === 'TIMEOUT') return 'finished'
  if (status === 'ABORTED') return 'aborted'
  return null
}

function parseFilter(value: unknown): StatusFilter {
  return value === 'active' || value === 'finished' || value === 'aborted' ? value : 'all'
}

function parseQuery(): { page: number; size: number; filter: StatusFilter } {
  const rawPage = Number(route.query.page)
  const rawSize = Number(route.query.size)
  return {
    page: Number.isInteger(rawPage) && rawPage > 0 ? rawPage : 1,
    size: DEFAULT_PAGE_SIZES.includes(rawSize as (typeof DEFAULT_PAGE_SIZES)[number])
      ? rawSize
      : DEFAULT_PAGE_SIZES[0],
    filter: parseFilter(route.query.status),
  }
}

function replaceQuery(
  nextPage: number,
  nextSize: number,
  nextFilter: StatusFilter = filter.value,
): void {
  const query: Record<string, string> = {
    ...(route.query as Record<string, string>),
    page: String(nextPage),
    size: String(nextSize),
  }
  if (nextFilter === 'all') delete query.status
  else query.status = nextFilter
  void router.replace({ name: 'history', query })
}

async function applyRoute(force = false): Promise<void> {
  if (routeLoading) {
    if (!force) pendingRoute = true
    return
  }
  const query = parseQuery()
  filter.value = query.filter
  if (!force && query.page === page.value && query.size === size.value) return

  routeLoading = true
  try {
    const result = await load(query.page, query.size)
    // 深链接页码越界时 usePagination 会回退到最后一页，同步回 URL。
    if (result && (pagination.page.value !== query.page || pagination.size.value !== query.size)) {
      replaceQuery(pagination.page.value, pagination.size.value, filter.value)
    }
  } finally {
    routeLoading = false
    if (pendingRoute) {
      pendingRoute = false
      void applyRoute(true)
    }
  }
}

function handlePage(nextPage: number): void {
  if (nextPage === page.value) return
  replaceQuery(nextPage, size.value)
}

function handleSize(nextSize: number): void {
  if (nextSize === size.value) return
  replaceQuery(1, nextSize)
}

function handleFilter(next: string | number | boolean | undefined): void {
  const normalized = parseFilter(next)
  if (normalized === filter.value) return
  filter.value = normalized
  replaceQuery(page.value, size.value, normalized)
}

function clearFilter(): void {
  handleFilter('all')
}

function isActive(row: HistoryItemVO): boolean {
  return statusGroup(row.status) === 'active'
}

function actionLabel(item: HistoryItemVO): string {
  if (isActive(item)) return '继续面试'
  if (item.status === 'FINISHED' || item.status === 'TIMEOUT') return '查看报告'
  return '重新开始'
}

function handleAction(item: HistoryItemVO): void {
  if (isActive(item)) {
    void router.push({ name: 'interview-room', params: { id: String(item.sessionId) } })
    return
  }
  if (item.status === 'FINISHED' || item.status === 'TIMEOUT') {
    void router.push({ name: 'interview-report', params: { id: String(item.sessionId) } })
    return
  }
  void router.push({ name: 'interview-setup', query: { positionId: String(item.positionId) } })
}

function modeLabel(item: HistoryItemVO): string {
  return INTERVIEW_MODE_LABELS[item.mode] ?? item.mode
}

function roundLabel(item: HistoryItemVO): string {
  const planned = item.plannedRounds || 0
  const current = planned > 0 ? Math.min(Math.max(item.currentRound + 1, 1), planned) : 0
  return `${current} / ${planned}`
}

function startNew(): void {
  void router.push('/positions')
}

onMounted(() => {
  void applyRoute(true)
})

watch(
  () => `${String(route.query.page ?? '')}:${String(route.query.size ?? '')}`,
  () => {
    if (routeLoading) return
    void applyRoute()
  },
)
</script>

<template>
  <div class="history-page" data-testid="history-page">
    <AppPageHeader
      title="面试历史"
      description="所有已开始的面试场次（含进行中、已完成、已中止与超时）；按状态继续、查看报告或重新开始。"
    >
      <template #actions>
        <el-button :icon="Refresh" :loading="loading" @click="refresh">刷新</el-button>
        <el-button type="primary" data-testid="history-start" @click="startNew">
          开始新面试
          <el-icon><Right /></el-icon>
        </el-button>
      </template>
    </AppPageHeader>

    <GlassPanel class="history-panel" :padded="false">
      <div class="history-toolbar">
        <el-radio-group
          :model-value="filter"
          class="history-filter"
          aria-label="按本页状态筛选"
          data-testid="history-filter"
          @change="handleFilter"
        >
          <el-radio-button
            v-for="option in FILTER_OPTIONS"
            :key="option.value"
            :value="option.value"
            :label="`${option.label} ${pageCounts[option.value]}`"
          />
        </el-radio-group>
        <p class="history-toolbar__note">
          状态筛选只作用于当前页；{{ total }} 场中当前第 {{ page }} 页、每页 {{ size }} 条。
        </p>
      </div>

      <LoadingSkeleton v-if="loading && records.length === 0" type="list" :rows="6" />

      <ErrorState
        v-else-if="error"
        title="面试历史加载失败"
        :message="errorText"
        :code="errorCode"
        :trace-id="errorTrace"
        @retry="refresh"
      />

      <template v-else>
        <div v-if="!hasHistory" class="history-empty" data-testid="history-empty">
          <EmptyState
            title="还没有面试记录"
            description="完成第一场模拟面试后，这里会展示分数、状态与复盘入口。"
            action-text="选择岗位开始面试"
            @action="startNew"
          />
        </div>

        <template v-else>
          <table class="history-table" data-testid="history-table" aria-label="面试记录">
            <thead>
              <tr>
                <th scope="col">开始时间</th>
                <th scope="col">岗位</th>
                <th scope="col">模式与难度</th>
                <th scope="col">轮次</th>
                <th scope="col">状态</th>
                <th scope="col" class="history-score">总分</th>
                <th scope="col" class="history-action">操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="row in visibleRecords" :key="row.sessionId">
                <td class="history-time">{{ formatDateTime(row.startedAt) }}</td>
                <td class="history-position">
                  <strong>{{ row.positionName || `岗位 #${row.positionId}` }}</strong>
                  <small>会话 #{{ row.sessionId }}</small>
                </td>
                <td class="history-mode">{{ modeLabel(row) }} · 难度 {{ row.difficulty }}</td>
                <td class="history-round"><span>轮次 </span>{{ roundLabel(row) }}</td>
                <td class="history-status"><StatusTag :status="row.status" size="small" /></td>
                <td class="history-score">
                  <span>总分 </span>
                  <strong v-if="row.totalScore != null" :class="scoreClass(row.totalScore)">{{
                    formatScore(row.totalScore)
                  }}</strong>
                  <span v-else aria-label="暂无评分">—</span>
                </td>
                <td class="history-action">
                  <el-button
                    text
                    type="primary"
                    :data-testid="`history-action-${row.sessionId}`"
                    @click.stop="handleAction(row)"
                  >
                    {{ actionLabel(row) }}
                  </el-button>
                </td>
              </tr>
            </tbody>
          </table>
          <div v-if="!hasVisibleRecords" class="history-empty">
            <p>
              当前页没有“{{
                FILTER_OPTIONS.find((item) => item.value === filter)?.label
              }}”状态的记录。
            </p>
            <el-button text type="primary" @click="clearFilter">查看全部</el-button>
          </div>

          <PaginationBar
            :page="page"
            :size="size"
            :total="total"
            :disabled="loading"
            @update:page="handlePage"
            @update:size="handleSize"
          />
        </template>
      </template>
    </GlassPanel>

    <p v-if="hasHistory && !hasVisibleRecords" class="history-tip">
      <el-icon><Clock /></el-icon>
      当前页没有匹配记录；切换分页或筛选条件可查看其他场次。
    </p>
  </div>
</template>

<style scoped>
.history-page {
  display: flex;
  flex-direction: column;
  gap: var(--space-5);
  padding-bottom: var(--space-6);
}
.page-header {
  margin-bottom: 0;
}
.history-panel {
  container-type: inline-size;
  padding-bottom: var(--space-3);
}
.history-toolbar,
.history-filter,
.history-tip {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--space-2);
}
.history-toolbar {
  justify-content: space-between;
  padding: var(--space-4) var(--space-5);
}
.history-filter :deep(.el-radio-button__inner) {
  border: 1px solid var(--color-border-strong);
  border-radius: var(--radius-pill);
  font-size: var(--font-size-xs);
  box-shadow: none;
}
.history-filter :deep(.el-radio-button:focus-within .el-radio-button__inner) {
  outline: 2px solid var(--color-focus);
  outline-offset: 2px;
}
.history-toolbar__note,
.history-tip,
.history-position small {
  font-size: var(--font-size-xs);
  color: var(--color-text-secondary);
}
.history-table {
  width: 100%;
  border-collapse: collapse;
  font-variant-numeric: tabular-nums;
  text-align: left;
  font-size: var(--font-size-sm);
}
.history-table tr {
  border-block: 1px solid var(--color-border);
}
.history-table th,
.history-table td {
  padding: var(--space-3);
}
.history-table th:first-child,
.history-table td.history-time {
  padding-left: var(--space-5);
}
.history-table th:last-child,
.history-table td.history-action {
  padding-right: var(--space-5);
}
.history-table th {
  color: var(--color-text-secondary);
  font-weight: 500;
}
.history-table tbody {
  background: var(--color-paper);
}
.history-table tbody tr:is(:hover, :focus-within) {
  background: var(--color-cream);
}
.history-position {
  max-width: 18rem;
  overflow-wrap: anywhere;
}
.history-position small {
  display: block;
}
.history-position strong,
.history-score strong {
  font-size: var(--font-size-base);
}
.history-score,
.history-action {
  text-align: right;
}
.history-round span,
.history-score span:first-child {
  display: none;
}
.history-empty {
  padding: var(--space-5);
  text-align: center;
  background: var(--color-cream);
}

/* 以内容宽度为准，同一条记录在侧栏展开和窄屏时改为两列。 */
@container (max-width: 880px) {
  .history-toolbar {
    padding: var(--space-4);
  }
  .history-table,
  .history-table tbody {
    display: block;
  }
  .history-table thead {
    position: absolute;
    width: 1px;
    height: 1px;
    overflow: hidden;
    clip-path: inset(50%);
  }
  .history-table tbody tr {
    display: grid;
    grid-template-columns: minmax(0, 1fr) auto;
    grid-template-areas: 'time status' 'position score' 'mode action' 'round action';
    align-items: center;
    padding: var(--space-4);
    gap: 4px var(--space-2);
    border-bottom: 0;
  }
  .history-table tbody tr > td {
    padding: 0 !important;
  }
  .history-table tbody {
    border-bottom: 1px solid var(--color-border);
  }
  .history-time {
    grid-area: time;
    color: var(--color-text-secondary);
  }
  .history-status {
    grid-area: status;
    justify-self: end;
  }
  .history-position {
    grid-area: position;
    max-width: none;
  }
  .history-mode {
    grid-area: mode;
  }
  .history-round {
    grid-area: round;
  }
  .history-score {
    grid-area: score;
  }
  .history-action {
    grid-area: action;
  }
  .history-action :deep(.el-button) {
    background: var(--color-primary-soft);
  }
  .history-round span,
  .history-score span:first-child {
    display: inline;
  }
}
@container (max-width: 440px) {
  .history-filter {
    display: grid;
    grid-template-columns: 1fr 1fr;
    width: 100%;
  }
  .history-filter :deep(.el-radio-button__inner) {
    width: 100%;
  }
}
</style>
