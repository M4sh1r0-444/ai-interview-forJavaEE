import { effectScope, type EffectScope } from 'vue'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { adminGetKnowledgeIndexJob } from '@/api/admin'
import { BizError } from '@/api/http'
import { useKnowledgeIndexJob } from '@/composables/useKnowledgeIndexJob'
import type { IndexJob } from '@/types/knowledgeIndex'
vi.mock('@/api/admin', () => ({ adminGetKnowledgeIndexJob: vi.fn() }))
const fetcher = vi.mocked(adminGetKnowledgeIndexJob)
let scope: EffectScope
const sample = (status: IndexJob['status'] = 'RUNNING'): IndexJob => ({
  jobId: 1,
  jobType: 'REBUILD',
  status,
  targetCollection: 'isolated',
  indexVersion: 'rag-v1',
  scanCompleted: false,
  total: 2,
  pending: 1,
  running: 1,
  retryWait: 0,
  succeeded: 0,
  failed: 0,
  skipped: 0,
  manualRetryCount: 0,
})
function visibility(state: DocumentVisibilityState) {
  Object.defineProperty(document, 'visibilityState', { configurable: true, value: state })
  document.dispatchEvent(new Event('visibilitychange'))
}
function setup() {
  scope = effectScope()
  return scope.run(() => useKnowledgeIndexJob())!
}
beforeEach(() => {
  vi.useFakeTimers()
  vi.setSystemTime(new Date('2026-12-01'))
  visibility('visible')
  fetcher.mockReset()
  fetcher.mockResolvedValue(sample())
})
afterEach(() => {
  scope?.stop()
  vi.useRealTimers()
})
it('polls every 2 seconds and stops on a terminal state', async () => {
  fetcher.mockResolvedValueOnce(sample()).mockResolvedValueOnce(sample('SUCCEEDED'))
  const polling = setup()
  polling.start(1)
  await vi.advanceTimersByTimeAsync(2000)
  expect(fetcher).toHaveBeenCalledTimes(2)
  expect(polling.polling.value).toBe(false)
  await vi.advanceTimersByTimeAsync(10000)
  expect(fetcher).toHaveBeenCalledTimes(2)
})
it('backs off on failures up to 10 seconds and resets on success', async () => {
  fetcher.mockRejectedValue(new Error('offline'))
  const p = setup()
  p.start(1)
  await vi.advanceTimersByTimeAsync(3999)
  expect(fetcher).toHaveBeenCalledTimes(1)
  await vi.advanceTimersByTimeAsync(1)
  expect(fetcher).toHaveBeenCalledTimes(2)
  await vi.advanceTimersByTimeAsync(8000)
  expect(fetcher).toHaveBeenCalledTimes(3)
  fetcher.mockResolvedValue(sample())
  await vi.advanceTimersByTimeAsync(10000)
  expect(fetcher).toHaveBeenCalledTimes(4)
  await vi.advanceTimersByTimeAsync(2000)
  expect(fetcher).toHaveBeenCalledTimes(5)
})
it('pauses after 60 visible seconds and manual refresh restarts', async () => {
  const p = setup()
  p.start(1)
  await vi.advanceTimersByTimeAsync(60000)
  expect(p.paused.value).toBe(true)
  expect(p.polling.value).toBe(false)
  const count = fetcher.mock.calls.length
  await vi.advanceTimersByTimeAsync(30000)
  expect(fetcher).toHaveBeenCalledTimes(count)
  p.start(1)
  await vi.advanceTimersByTimeAsync(0)
  expect(fetcher).toHaveBeenCalledTimes(count + 1)
})
it('hidden time does not consume the foreground budget and resumes once visible', async () => {
  const p = setup()
  p.start(1)
  await vi.advanceTimersByTimeAsync(10000)
  visibility('hidden')
  const count = fetcher.mock.calls.length
  await vi.advanceTimersByTimeAsync(120000)
  expect(fetcher).toHaveBeenCalledTimes(count)
  visibility('visible')
  await vi.advanceTimersByTimeAsync(0)
  expect(fetcher).toHaveBeenCalledTimes(count + 1)
  await vi.advanceTimersByTimeAsync(50000)
  expect(p.paused.value).toBe(true)
})
it('aborts pending requests and discards late results on replacement and unmount', async () => {
  let resolve!: (value: IndexJob) => void
  fetcher.mockImplementationOnce(
    () =>
      new Promise((r) => {
        resolve = r
      }),
  )
  const p = setup()
  p.start(1)
  const oldSignal = fetcher.mock.calls[0][1]!
  p.start(2)
  await vi.advanceTimersByTimeAsync(0)
  expect(oldSignal.aborted).toBe(true)
  resolve({ ...sample('FAILED'), jobId: 1 })
  await vi.advanceTimersByTimeAsync(0)
  expect(p.job.value?.status).toBe('RUNNING')
  const currentSignal = fetcher.mock.calls[1][1]!
  scope.stop()
  expect(currentSignal.aborted).toBe(true)
  expect(vi.getTimerCount()).toBe(0)
})
it('does not overlap pending requests and stops on unknown or forbidden jobs', async () => {
  fetcher.mockImplementationOnce(() => new Promise(() => {}))
  const p = setup()
  p.start(1)
  await vi.advanceTimersByTimeAsync(10000)
  expect(fetcher).toHaveBeenCalledTimes(1)
  fetcher.mockRejectedValue(new BizError(40401, '任务不存在'))
  p.start(2)
  await vi.advanceTimersByTimeAsync(0)
  expect(p.error.value).toBe('任务不存在')
  expect(p.polling.value).toBe(false)
})
