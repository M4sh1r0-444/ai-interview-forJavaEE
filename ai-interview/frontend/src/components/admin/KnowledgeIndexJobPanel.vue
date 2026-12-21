<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { adminRetryKnowledgeIndexJob } from '@/api/admin'
import { errorMessage } from '@/api/http'
import { useKnowledgeIndexJob } from '@/composables/useKnowledgeIndexJob'
import type { IndexJobStatus } from '@/types/knowledgeIndex'

const props = defineProps<{ jobId: number; source?: boolean }>()
const emit = defineEmits<{ status: [value: IndexJobStatus] }>()
const { job, error, paused, polling, start } = useKnowledgeIndexJob()
const retrying = ref(false)
const labels: Record<IndexJobStatus, string> = {
  QUEUED: '等待索引',
  RUNNING: '正在索引',
  SUCCEEDED: '索引完成',
  FAILED: '索引失败',
  CANCELLED: '任务已取消',
}
const label = computed(() => {
  if (job.value) return labels[job.value.status]
  if (error.value) return '查询失败'
  return paused.value ? '查询已暂停' : '正在查询'
})
const processed = computed(
  () => (job.value?.succeeded ?? 0) + (job.value?.failed ?? 0) + (job.value?.skipped ?? 0),
)
const percent = computed(() =>
  job.value?.total ? Math.floor((processed.value / job.value.total) * 100) : 0,
)
async function retry() {
  if (retrying.value) return
  retrying.value = true
  error.value = ''
  try {
    await adminRetryKnowledgeIndexJob(props.jobId)
    start(props.jobId)
  } catch (cause) {
    error.value = errorMessage(cause, '任务重试失败')
  } finally {
    retrying.value = false
  }
}
watch(
  () => props.jobId,
  (id) => start(id),
  { immediate: true },
)
watch(
  () => job.value?.status,
  (value) => {
    if (value) emit('status', value)
  },
)
</script>

<template>
  <section
    class="index-job"
    :data-status="job?.status"
    data-testid="knowledge-index-job"
    aria-live="polite"
  >
    <h3>{{ label }} · 任务 #{{ jobId }}</h3>
    <p v-if="source">原文已保存，可通过全文检索召回。索引失败时可重试此任务。</p>
    <template v-if="job">
      <p v-if="job.status === 'QUEUED'">任务已排队，等待后台处理。</p>
      <p v-else-if="!job.scanCompleted && job.status === 'RUNNING'">
        正在扫描，已发现 {{ job.total }} 个来源，已处理 {{ processed }} 个。
      </p>
      <p v-else-if="!job.scanCompleted">
        扫描未完成，已发现 {{ job.total }} 个来源，已处理 {{ processed }} 个。
      </p>
      <p v-else-if="job.total">已处理 {{ processed }}/{{ job.total }} 个来源（{{ percent }}%）</p>
      <p v-else>扫描完成，未发现需要处理的来源。</p>
      <p>
        成功 {{ job.succeeded }} · 失败 {{ job.failed }} · 跳过 {{ job.skipped }} · 等待重试
        {{ job.retryWait }}
      </p>
      <p v-if="job.skipped">存在过期来源跳过，切换前需对账与补齐。</p>
      <p v-if="job.jobType === 'REBUILD'">构建完成后需执行迁移切换流程，尚未自动启用。</p>
      <p v-if="job.errorSummary" role="alert">{{ job.errorSummary }}</p>
    </template>
    <p v-if="paused">进度刷新已暂停，后台任务继续执行。</p>
    <p v-if="error" role="alert">{{ error }}</p>
    <div v-if="!polling || error || job?.status === 'FAILED'" class="index-job__actions">
      <el-button
        type="primary"
        v-if="job?.status === 'FAILED'"
        :loading="retrying"
        data-testid="knowledge-index-retry"
        @click="retry"
        >重试失败任务</el-button
      >
      <el-button
        v-if="!polling || error"
        data-testid="knowledge-index-refresh"
        @click="start(jobId)"
        >刷新进度</el-button
      >
    </div>
  </section>
</template>

<style scoped>
.index-job {
  display: grid;
  gap: var(--space-2);
  width: 100%;
  overflow-wrap: anywhere;
  margin-top: var(--space-3);
  padding: var(--space-3);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  background: var(--color-cream);
  font-size: var(--font-size-sm);
  font-variant-numeric: tabular-nums;
}

h3 {
  font-size: var(--font-size-base);
}

.index-job[data-status='SUCCEEDED'] h3 {
  color: var(--color-success);
}

.index-job[data-status='FAILED'] h3,
[role='alert'] {
  color: var(--color-danger);
}

.index-job__actions {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
}

.index-job__actions :deep(.el-button) {
  margin-left: 0;
}
</style>
