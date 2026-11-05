<script setup lang="ts">
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'

import { errorMessage, isBizError } from '@/api/http'
import { listPositions } from '@/api/position'
import {
  deleteResume,
  listResumes,
  reanalyzeResume,
  setActiveResume,
  uploadResume,
} from '@/api/resume'
import AppPageHeader from '@/components/common/AppPageHeader.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import ErrorState from '@/components/common/ErrorState.vue'
import GlassPanel from '@/components/common/GlassPanel.vue'
import LoadingSkeleton from '@/components/common/LoadingSkeleton.vue'
import PaginationBar from '@/components/common/PaginationBar.vue'
import ResumeCard from '@/components/resume/ResumeCard.vue'
import ResumeUploadPanel from '@/components/resume/ResumeUploadPanel.vue'
import { DEFAULT_PAGE_SIZES, usePagination } from '@/composables/usePagination'
import { useResumePolling } from '@/composables/useResumePolling'
import { BUSINESS_CODE, type PageResult } from '@/types/api'
import type { PositionVO } from '@/types/position'
import type { ResumeItemVO, UploadResumeVO } from '@/types/resume'
import { canSetActiveResume, isResumeProcessing, stripResumeFailPrefix } from '@/utils/resume'

interface ResumeUploadPanelExpose {
  reset: () => void
  focus: () => void
}

interface UploadNotice {
  type: 'success' | 'warning' | 'error'
  title: string
  description: string
}

const route = useRoute()
const router = useRouter()

const pagination = usePagination<ResumeItemVO>({
  fetcher: ({ page, size }) => listResumes({ page, size }),
  pageSizes: [...DEFAULT_PAGE_SIZES],
  initialPage: 1,
  initialSize: DEFAULT_PAGE_SIZES[0],
})

const { page, size, total, records, loading, error, load, refresh } = pagination

const positions = ref<PositionVO[]>([])
const positionsLoading = ref(false)
const positionsError = ref('')

const uploadPanel = ref<ResumeUploadPanelExpose | null>(null)
const listColumn = ref<HTMLElement | null>(null)

const uploading = ref(false)
const uploadProgress = ref(0)
const uploadError = ref('')
const uploadErrorCode = ref<number | null>(null)
const uploadErrorTrace = ref('')
const uploadNotice = ref<UploadNotice | null>(null)
const quotaExceeded = ref(false)

const busyId = ref<number | null>(null)
const pendingAction = ref<'active' | 'delete' | 'reanalyze' | null>(null)
const actionError = ref('')
const actionErrorTrace = ref('')

const pollTimeout = ref(false)
const pollError = ref('')

const {
  isPolling,
  start: startPolling,
  stop: stopPolling,
} = useResumePolling<PageResult<ResumeItemVO>>({
  fetcher: (signal) => listResumes({ page: page.value, size: size.value, signal }),
  shouldContinue: (result) => result.records.some((item) => isResumeProcessing(item.status)),
  onData: (result) => {
    records.value = Array.isArray(result.records) ? result.records : []
    total.value = Math.max(0, Math.trunc(Number(result.total) || 0))
    pollTimeout.value = false
    pollError.value = ''
  },
  onError: (cause, info) => {
    if (info.fatal || info.consecutiveErrors >= 3) {
      pollError.value = errorMessage(cause, '简历状态刷新失败，请稍后重试')
    }
  },
  onTimeout: () => {
    pollTimeout.value = true
  },
  intervalMs: 2000,
  maxDurationMs: 60_000,
  maxConsecutiveErrors: 3,
  immediate: false,
})

const processingCount = computed(
  () => records.value.filter((item) => isResumeProcessing(item.status)).length,
)
const listErrorText = computed(() => errorMessage(error.value, '简历列表加载失败，请稍后重试'))
const listErrorCode = computed(() => (isBizError(error.value) ? error.value.code : undefined))
const listErrorTrace = computed(() => (isBizError(error.value) ? (error.value.traceId ?? '') : ''))

let routeLoading = false
let pendingRoute = false

function parseQuery(): { page: number; size: number } {
  const rawPage = Number(route.query.page)
  const rawSize = Number(route.query.size)
  return {
    page: Number.isInteger(rawPage) && rawPage > 0 ? rawPage : 1,
    size: DEFAULT_PAGE_SIZES.includes(rawSize as (typeof DEFAULT_PAGE_SIZES)[number])
      ? rawSize
      : DEFAULT_PAGE_SIZES[0],
  }
}

function replaceQuery(nextPage: number, nextSize: number): void {
  void router.replace({
    name: 'resumes',
    query: {
      ...(route.query as Record<string, string>),
      page: String(nextPage),
      size: String(nextSize),
    },
  })
}

/** 非法 page/size 深链接在加载后回写为合法值，保持 URL 可分享。 */
function needsQueryNormalization(): boolean {
  const query = parseQuery()
  const rawPage = route.query.page
  const rawSize = route.query.size
  return (
    (rawPage != null && rawPage !== String(query.page)) ||
    (rawSize != null && rawSize !== String(query.size))
  )
}

function syncPolling(): void {
  if (records.value.some((item) => isResumeProcessing(item.status))) {
    if (!isPolling.value) startPolling()
  } else if (isPolling.value) {
    stopPolling()
  }
}

async function applyRoute(force = false): Promise<void> {
  if (routeLoading) {
    if (!force) pendingRoute = true
    return
  }
  const query = parseQuery()
  const normalize = needsQueryNormalization()
  if (!force && query.page === page.value && query.size === size.value) {
    if (normalize) replaceQuery(query.page, query.size)
    return
  }

  routeLoading = true
  stopPolling()
  pollTimeout.value = false
  pollError.value = ''
  try {
    const result = await load(query.page, query.size)
    // 深链接页码越界时 usePagination 会回退；非法值也回写 URL。
    if (result && (page.value !== query.page || size.value !== query.size || normalize)) {
      replaceQuery(page.value, size.value)
    }
    syncPolling()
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
  stopPolling()
  replaceQuery(nextPage, size.value)
}

function handleSize(nextSize: number): void {
  if (nextSize === size.value) return
  stopPolling()
  replaceQuery(1, nextSize)
}

async function loadPositions(): Promise<void> {
  positionsLoading.value = true
  positionsError.value = ''
  try {
    positions.value = await listPositions()
  } catch (cause) {
    positions.value = []
    positionsError.value = errorMessage(cause, '岗位列表加载失败')
  } finally {
    positionsLoading.value = false
  }
}

async function reloadAfterMutation(): Promise<void> {
  pollTimeout.value = false
  pollError.value = ''
  await load(page.value, size.value)
  syncPolling()
}

async function reloadFirstPage(): Promise<void> {
  stopPolling()
  await load(1, size.value)
  if (route.query.page !== String(page.value) || route.query.size !== String(size.value)) {
    replaceQuery(page.value, size.value)
  }
  syncPolling()
}

function clearUploadError(): void {
  uploadError.value = ''
  uploadErrorCode.value = null
  uploadErrorTrace.value = ''
  quotaExceeded.value = false
}

function focusUpload(): void {
  void nextTick(() => uploadPanel.value?.focus())
}

function scrollToResumes(): void {
  listColumn.value?.scrollIntoView({ behavior: 'smooth', block: 'start' })
}

function handleUploadResult(result: UploadResumeVO): void {
  if (result.status === 'FAILED') {
    uploadNotice.value = {
      type: 'error',
      title: '文件已收到，但解析失败',
      description:
        stripResumeFailPrefix(result.failReason) ||
        '请确认文件为文本型 PDF/DOCX/MD/TXT 后重新上传。',
    }
    return
  }
  uploadNotice.value = {
    type: 'success',
    title: isResumeProcessing(result.status) ? '简历已上传，正在分析' : '简历已上传',
    description: '列表状态会自动刷新，分析完成后可查看六维评分与建议。',
  }
}

async function handleUpload(file: File, positionId?: number): Promise<void> {
  if (uploading.value) return
  uploading.value = true
  uploadProgress.value = 0
  uploadNotice.value = null
  actionError.value = ''
  actionErrorTrace.value = ''
  pollTimeout.value = false
  pollError.value = ''
  clearUploadError()
  stopPolling()

  try {
    const result = await uploadResume(file, positionId, (percent) => {
      uploadProgress.value = percent
    })
    uploadProgress.value = 100
    uploadPanel.value?.reset()
    handleUploadResult(result)
    await reloadFirstPage()
  } catch (cause) {
    const biz = isBizError(cause)
    uploadError.value = errorMessage(cause, '简历上传失败，请稍后重试')
    uploadErrorCode.value = biz ? cause.code : null
    uploadErrorTrace.value = biz ? (cause.traceId ?? '') : ''
    quotaExceeded.value = biz && cause.code === BUSINESS_CODE.RESUME_QUOTA_EXCEEDED
  } finally {
    uploading.value = false
  }
}

function canOperate(resume: ResumeItemVO): boolean {
  return busyId.value == null && resume.id > 0
}

async function handleActive(resume: ResumeItemVO): Promise<void> {
  if (!canOperate(resume) || !canSetActiveResume(resume.status) || resume.isActive) return
  busyId.value = resume.id
  pendingAction.value = 'active'
  actionError.value = ''
  actionErrorTrace.value = ''
  stopPolling()
  try {
    await setActiveResume(resume.id)
    ElMessage.success('已设为默认简历')
    await reloadAfterMutation()
  } catch (cause) {
    actionError.value = errorMessage(cause, '设为默认失败，请稍后重试')
    actionErrorTrace.value = isBizError(cause) ? (cause.traceId ?? '') : ''
    if (
      isBizError(cause) &&
      (cause.code === BUSINESS_CODE.NOT_FOUND || cause.code === BUSINESS_CODE.VALIDATION_FAILED)
    ) {
      await reloadAfterMutation()
    }
  } finally {
    busyId.value = null
    pendingAction.value = null
  }
}

async function handleDelete(resume: ResumeItemVO): Promise<void> {
  try {
    await ElMessageBox.confirm(
      `确认删除简历「${resume.fileName}」？删除后历史面试报告仍保留，但简历列表和新面试不可再引用该简历。`,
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
  if (!canOperate(resume)) return

  busyId.value = resume.id
  pendingAction.value = 'delete'
  actionError.value = ''
  actionErrorTrace.value = ''
  stopPolling()
  const lastRowOnPage = records.value.length === 1
  try {
    await deleteResume(resume.id)
    ElMessage.success('简历已删除')
    // 配额提示随旧简历删除而失效，清除后允许用户直接重试上传
    if (quotaExceeded.value) clearUploadError()
    const targetPage = lastRowOnPage && page.value > 1 ? page.value - 1 : page.value
    await load(targetPage, size.value)
    if (route.query.page !== String(page.value) || route.query.size !== String(size.value)) {
      replaceQuery(page.value, size.value)
    }
    syncPolling()
  } catch (cause) {
    actionError.value = errorMessage(cause, '删除简历失败，请稍后重试')
    actionErrorTrace.value = isBizError(cause) ? (cause.traceId ?? '') : ''
    if (isBizError(cause) && cause.code === BUSINESS_CODE.NOT_FOUND) {
      await reloadAfterMutation()
    }
  } finally {
    busyId.value = null
    pendingAction.value = null
  }
}

async function handleReanalyze(resume: ResumeItemVO): Promise<void> {
  if (!canOperate(resume)) return
  try {
    await ElMessageBox.confirm(
      `重新分析会覆盖「${resume.fileName}」当前的分析结果，确认继续？`,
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

  busyId.value = resume.id
  pendingAction.value = 'reanalyze'
  actionError.value = ''
  actionErrorTrace.value = ''
  stopPolling()
  try {
    const result = await reanalyzeResume(resume.id)
    if (result.status === 'FAILED') {
      actionError.value = `重新分析未通过：${
        stripResumeFailPrefix(result.failReason) || '请重新上传文本型简历文件'
      }`
    } else {
      ElMessage.success('已重新发起分析')
    }
    await reloadAfterMutation()
  } catch (cause) {
    if (isBizError(cause) && cause.code === BUSINESS_CODE.RESUME_NOT_READY) {
      ElMessage.info('该简历正在分析中，已开始刷新状态')
      await reloadAfterMutation()
    } else {
      actionError.value = errorMessage(cause, '重新分析失败，请稍后重试')
      actionErrorTrace.value = isBizError(cause) ? (cause.traceId ?? '') : ''
      if (isBizError(cause) && cause.code === BUSINESS_CODE.NOT_FOUND) {
        await reloadAfterMutation()
      }
    }
  } finally {
    busyId.value = null
    pendingAction.value = null
  }
}

function handleReupload(): void {
  focusUpload()
}

function handleDetail(resume: ResumeItemVO): void {
  void router.push({ name: 'resume-detail', params: { id: String(resume.id) } })
}

async function handleRefresh(): Promise<void> {
  stopPolling()
  pollTimeout.value = false
  pollError.value = ''
  actionError.value = ''
  actionErrorTrace.value = ''
  await refresh()
  if (positionsError.value) void loadPositions()
  syncPolling()
}

onMounted(() => {
  void loadPositions()
  void applyRoute(true).then(() => {
    if (route.query.focus !== 'upload') return
    // 详情页失败态“重新上传”以 ?focus=upload 回到列表：滚动并聚焦上传卡，随后清理该参数。
    void nextTick(() => focusUpload())
    const rest = { ...route.query }
    delete rest.focus
    void router.replace({ name: 'resumes', query: rest })
  })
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
  <div class="resume-page" data-testid="resume-page">
    <AppPageHeader
      title="简历管理"
      description="上传简历后自动完成脱敏解析与六维分析；支持 PDF / DOCX / MD / TXT，单个文件不超过 10MB。"
    >
      <template #actions>
        <el-button :icon="Refresh" :loading="loading" @click="handleRefresh">刷新</el-button>
      </template>
    </AppPageHeader>

    <div class="resume-layout">
      <div class="resume-layout__aside">
        <ResumeUploadPanel
          ref="uploadPanel"
          :positions="positions"
          :positions-loading="positionsLoading"
          :positions-error="positionsError"
          :submitting="uploading"
          :progress="uploadProgress"
          :error-text="uploadError"
          :error-code="uploadErrorCode"
          :trace-id="uploadErrorTrace"
          :quota-exceeded="quotaExceeded"
          @submit="handleUpload"
          @quota-action="scrollToResumes"
          @retry-positions="loadPositions"
          @clear-error="clearUploadError"
        />

        <el-alert
          v-if="uploadNotice"
          class="resume-notice"
          :type="uploadNotice.type"
          :title="uploadNotice.title"
          :description="uploadNotice.description"
          show-icon
          closable
          data-testid="resume-upload-notice"
          @close="uploadNotice = null"
        />

        <p class="resume-policy">简历仅本人可见；页面不保存文件内容，分析结果以服务端为准。</p>
      </div>

      <div ref="listColumn" class="resume-layout__main">
        <GlassPanel class="resume-list-panel" :padded="false" data-testid="resume-list">
          <header class="resume-list-head">
            <div>
              <h2 class="resume-list-head__title">
                我的简历
                <span>共 {{ total }} 份</span>
              </h2>
              <p class="resume-list-head__subtitle">
                按上传时间倒序；分析中的简历每 2 秒自动刷新，最长 60 秒。
              </p>
            </div>
            <el-tag
              v-if="isPolling"
              type="warning"
              effect="light"
              round
              class="resume-list-head__tag"
              aria-live="polite"
            >
              {{ processingCount }} 份分析中
            </el-tag>
            <el-tag
              v-else-if="total > 0"
              type="info"
              effect="plain"
              round
              class="resume-list-head__tag"
            >
              共 {{ total }} 份
            </el-tag>
          </header>

          <div class="resume-list-notices">
            <el-alert
              v-if="pollTimeout"
              type="warning"
              title="分析仍在进行"
              description="已等待超过 60 秒，可稍后点击刷新查看结果。"
              show-icon
              @close="pollTimeout = false"
            />
            <el-alert v-if="pollError" type="error" :title="pollError" show-icon :closable="false">
              <el-button link type="primary" size="small" @click="handleRefresh">
                重新加载
              </el-button>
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

          <LoadingSkeleton v-if="loading && records.length === 0" type="list" :rows="5" />

          <ErrorState
            v-else-if="error"
            title="简历列表加载失败"
            :message="listErrorText"
            :code="listErrorCode"
            :trace-id="listErrorTrace"
            @retry="handleRefresh"
          />

          <div
            v-else-if="records.length === 0"
            class="resume-empty-wrap"
            data-testid="resume-empty"
          >
            <EmptyState
              title="还没有简历"
              description="上传第一份简历后，这里会展示解析状态、总分与六维分析入口。"
              action-text="上传第一份简历"
              @action="focusUpload"
            />
          </div>

          <template v-else>
            <div class="resume-cards">
              <ResumeCard
                v-for="item in records"
                :key="item.id"
                :resume="item"
                :pending-action="busyId === item.id ? pendingAction : null"
                :disabled="busyId != null && busyId !== item.id"
                @detail="handleDetail(item)"
                @active="handleActive(item)"
                @reupload="handleReupload"
                @reanalyze="handleReanalyze(item)"
                @delete="handleDelete(item)"
              />
            </div>

            <div class="resume-pagination" data-testid="resume-pagination">
              <PaginationBar
                :page="page"
                :size="size"
                :total="total"
                :page-sizes="[...DEFAULT_PAGE_SIZES]"
                :disabled="loading"
                @update:page="handlePage"
                @update:size="handleSize"
              />
            </div>
          </template>
        </GlassPanel>
      </div>
    </div>
  </div>
</template>

<style scoped>
.resume-page {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
  padding-bottom: var(--space-6);
}

.resume-layout {
  display: grid;
  grid-template-columns: minmax(0, 1.4fr) minmax(320px, 0.8fr);
  align-items: start;
  gap: var(--space-4);
}

.resume-layout__aside {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
  min-width: 0;
}

.resume-layout__main {
  min-width: 0;
}

.resume-notice {
  --el-alert-padding: 10px 12px;
}

.resume-policy {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  line-height: 1.6;
}

.resume-list-panel {
  min-width: 0;
}

.resume-list-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-3);
  padding: var(--space-4) var(--space-5);
  border-bottom: 1px solid rgba(255, 255, 255, 0.46);
}

.resume-list-head__title {
  font-size: var(--font-size-lg);
  font-weight: 700;
  color: var(--color-text);
}

.resume-list-head__title span {
  margin-left: var(--space-1);
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  font-weight: 500;
}

.resume-list-head__subtitle {
  margin-top: 2px;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  line-height: 1.6;
}

.resume-list-head__tag {
  flex: none;
}

.resume-list-notices {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  padding: 0 var(--space-5);
}

.resume-list-notices:not(:empty) {
  padding-top: var(--space-3);
}

.resume-empty-wrap {
  padding: var(--space-2) 0;
}

.resume-cards {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
  padding: var(--space-4) var(--space-5);
}

.resume-pagination {
  border-top: 1px solid rgba(255, 255, 255, 0.46);
}

@media (max-width: 1024px) {
  .resume-layout {
    grid-template-columns: minmax(0, 1fr);
  }
}

@media (max-width: 640px) {
  .resume-list-head {
    padding: var(--space-3) var(--space-4);
  }

  .resume-list-notices {
    padding-inline: var(--space-4);
  }

  .resume-cards {
    padding: var(--space-3) var(--space-4);
  }
}
</style>
