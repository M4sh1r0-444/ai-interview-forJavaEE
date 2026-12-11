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
const label = computed(() => (job.value ? labels[job.value.status] : '等待索引'))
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
  <section class="index-job" data-testid="knowledge-index-job" aria-live="polite">
    <h3>{{ label }} · 任务 #{{ jobId }}</h3>
    <p v-if="source">原文已保存，可通过全文检索召回。索引失败时可重试此任务。</p>
    <template v-if="job">
      <p v-if="!job.scanCompleted">
        正在扫描，已发现 {{ job.total }} 个来源，已处理 {{ processed }} 个。
      </p>
      <p v-else>已处理 {{ processed }}/{{ job.total }} 个来源（{{ percent }}%）</p>
      <p>
        成功 {{ job.succeeded }} · 失败 {{ job.failed }} · 跳过 {{ job.skipped }} · 等待重试
        {{ job.retryWait }}
      </p>
      <p v-if="job.skipped">存在过期来源跳过，切换前需对账与补齐。</p>
      <p v-if="job.jobType === 'REBUILD'">构建完成后需执行迁移切换流程，尚未自动启用。</p>
      <p v-if="job.errorSummary" role="alert">{{ job.errorSummary }}</p>
      <el-button
        v-if="job.status === 'FAILED'"
        :loading="retrying"
        data-testid="knowledge-index-retry"
        @click="retry"
        >重试失败任务</el-button
      >
    </template>
    <p v-if="paused">进度刷新已暂停，后台任务继续执行。</p>
    <p v-if="error" role="alert">{{ error }}</p>
    <el-button v-if="!polling || error" data-testid="knowledge-index-refresh" @click="start(jobId)"
      >刷新进度</el-button
    >
  </section>
</template>

<style scoped>
.index-job {
  overflow-wrap: anywhere;
  margin-block: 16px;
}
h3 {
  font-size: 15px;
}
p {
  font-size: 13px;
  line-height: 1.7;
}
</style>
