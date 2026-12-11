import { onScopeDispose, ref } from 'vue'
import { adminGetKnowledgeIndexJob } from '@/api/admin'
import { errorMessage, isBizError } from '@/api/http'
import type { IndexJob } from '@/types/knowledgeIndex'

/** Serial, cancellable polling. Only visible foreground time consumes the 60 second budget. */
export function useKnowledgeIndexJob() {
  const job = ref<IndexJob | null>(null)
  const error = ref('')
  const paused = ref(false)
  const polling = ref(false)
  let id: number | null = null
  let seq = 0
  let timer: ReturnType<typeof setTimeout> | undefined
  let deadline: ReturnType<typeof setTimeout> | undefined
  let controller: AbortController | undefined
  let delay = 2000
  let remaining = 60_000
  let visibleSince = 0

  function cancelRequest() {
    seq++
    clearTimeout(timer)
    clearTimeout(deadline)
    controller?.abort()
    controller = undefined
    if (visibleSince) remaining = Math.max(0, remaining - (Date.now() - visibleSince))
    visibleSince = 0
  }
  function stop() {
    cancelRequest()
    polling.value = false
  }
  function armDeadline() {
    if (visibleSince || document.visibilityState === 'hidden') return
    visibleSince = Date.now()
    deadline = setTimeout(() => {
      stop()
      paused.value = true
    }, remaining)
  }
  async function fetchJob() {
    if (!polling.value || id == null || document.visibilityState === 'hidden') return
    armDeadline()
    const current = ++seq
    controller = new AbortController()
    try {
      const value = await adminGetKnowledgeIndexJob(id, controller.signal)
      if (current !== seq || !polling.value) return
      job.value = value
      error.value = ''
      delay = 2000
      if (['SUCCEEDED', 'FAILED', 'CANCELLED'].includes(value.status)) {
        stop()
        return
      }
    } catch (cause) {
      if (current !== seq || !polling.value) return
      error.value = errorMessage(cause, '任务进度读取失败，正在重试')
      if (isBizError(cause) && [40401, 40101, 40301].includes(cause.code)) {
        stop()
        return
      }
      delay = Math.min(10_000, delay * 2)
    }
    if (current === seq && polling.value) timer = setTimeout(() => void fetchJob(), delay)
  }
  function start(jobId: number) {
    stop()
    if (id !== jobId) job.value = null
    id = jobId
    error.value = ''
    paused.value = false
    remaining = 60_000
    delay = 2000
    polling.value = true
    void fetchJob()
  }
  function visibility() {
    if (!polling.value) return
    if (document.visibilityState === 'hidden') cancelRequest()
    else void fetchJob()
  }
  document.addEventListener('visibilitychange', visibility)
  onScopeDispose(() => {
    stop()
    document.removeEventListener('visibilitychange', visibility)
  })
  return { job, error, paused, polling, start, stop }
}
