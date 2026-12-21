import { mount, flushPromises } from '@vue/test-utils'
import { afterEach, expect, it, vi } from 'vitest'
import { ref } from 'vue'
import KnowledgeIndexJobPanel from '@/components/admin/KnowledgeIndexJobPanel.vue'
import { adminRetryKnowledgeIndexJob } from '@/api/admin'
import { BizError } from '@/api/http'
const state = vi.hoisted(() => ({ start: vi.fn() }))
vi.mock('@/api/admin', () => ({ adminRetryKnowledgeIndexJob: vi.fn() }))
const job = ref({
  jobId: 7,
  jobType: 'REBUILD',
  status: 'RUNNING',
  scanCompleted: false,
  total: 8,
  succeeded: 2,
  failed: 0,
  skipped: 1,
  retryWait: 1,
})
const error = ref('')
vi.mock('@/composables/useKnowledgeIndexJob', () => ({
  useKnowledgeIndexJob: () => ({
    job,
    error,
    paused: ref(false),
    polling: ref(true),
    start: state.start,
  }),
}))
const wrappers: ReturnType<typeof mount>[] = []
function panel() {
  const w = mount(KnowledgeIndexJobPanel, {
    props: { jobId: 7, source: true },
    global: { stubs: { ElButton: { template: '<button><slot /></button>' } } },
  })
  wrappers.push(w)
  return w
}
afterEach(() => {
  wrappers.forEach((w) => w.unmount())
  wrappers.length = 0
  vi.clearAllMocks()
  error.value = ''
  job.value.status = 'RUNNING'
  job.value.scanCompleted = false
})
it('keeps source saved and does not display a stable percentage during scan', async () => {
  const w = panel()
  expect(w.text()).toContain('原文已保存')
  expect(w.text()).toContain('正在扫描')
  expect(w.text()).not.toContain('%')
  job.value.scanCompleted = true
  await flushPromises()
  expect(w.text()).toContain('37%')
  expect(w.text()).toContain('迁移切换流程')
  expect(w.text()).toContain('过期来源')
})
it('only retries failed tasks and never resubmits knowledge', async () => {
  job.value.status = 'FAILED'
  vi.mocked(adminRetryKnowledgeIndexJob).mockResolvedValue({
    jobId: 7,
    jobType: 'REBUILD',
    status: 'QUEUED',
    targetCollection: 'isolated',
    indexVersion: 'v1',
  })
  const w = panel()
  await w.get('[data-testid="knowledge-index-retry"]').trigger('click')
  await flushPromises()
  expect(adminRetryKnowledgeIndexJob).toHaveBeenCalledWith(7)
  expect(state.start).toHaveBeenLastCalledWith(7)
})
it('shows 10012 conflicts inline without losing the task', async () => {
  job.value.status = 'FAILED'
  vi.mocked(adminRetryKnowledgeIndexJob).mockRejectedValue(
    new BizError(10012, '已有全量构建正在运行'),
  )
  const w = panel()
  await w.get('[data-testid="knowledge-index-retry"]').trigger('click')
  await flushPromises()
  expect(w.text()).toContain('已有全量构建正在运行')
  expect(w.text()).toContain('任务 #7')
})

it('排队、扫描中断与查无任务不误报为正在扫描', async () => {
  job.value.status = 'QUEUED'
  const w = panel()
  expect(w.text()).toContain('任务已排队')
  expect(w.text()).not.toContain('正在扫描')
  job.value.status = 'FAILED'
  await flushPromises()
  expect(w.text()).toContain('扫描未完成')
  expect(w.text()).not.toContain('%')
  const original = job.value
  try {
    Object.assign(job, { value: null })
    error.value = '索引任务不存在'
    await flushPromises()
    expect(w.text()).toContain('查询失败')
    expect(w.text()).toContain('索引任务不存在')
    expect(w.text()).not.toContain('等待索引')
  } finally {
    job.value = original
  }
})
