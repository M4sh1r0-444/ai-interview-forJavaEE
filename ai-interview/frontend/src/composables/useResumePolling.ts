import { onScopeDispose, ref, type Ref } from 'vue'

import { isBizError } from '@/api/http'
import { BUSINESS_CODE } from '@/types/api'

/**
 * 简历轮询（简历前端计划 §5.4）：
 * - 串行：一次请求完成后再 setTimeout，禁止 setInterval 造成请求堆叠；
 * - 每次请求独立 AbortController，stop/卸载/重新分析时 abort 并丢弃过期响应；
 * - 60s 到期限时停止并回调 onTimeout；
 * - 页面隐藏时暂停发请求，恢复可见后立即补一次；
 * - 40401/40101/40301 等不可恢复错误立即停止，其余错误静默重试到上限。
 */
export interface ResumePollingErrorInfo {
  consecutiveErrors: number
  fatal: boolean
}

export interface ResumePollingOptions<T> {
  fetcher: (signal: AbortSignal) => Promise<T>
  shouldContinue: (value: T) => boolean
  onData: (value: T) => void
  onError?: (error: unknown, info: ResumePollingErrorInfo) => void
  onTimeout?: () => void
  /** 默认 2000ms */
  intervalMs?: number
  /** 默认 60000ms */
  maxDurationMs?: number
  /** 连续可恢复错误上限，默认 3；达到后停止 */
  maxConsecutiveErrors?: number
  /** start() 后是否立即请求一次；列表页传 false 只按间隔刷新，默认 true */
  immediate?: boolean
  /** 是否监听 visibilitychange，默认 true（测试可关闭） */
  handleVisibility?: boolean
}

export interface ResumePollingController {
  isPolling: Ref<boolean>
  elapsedMs: Ref<number>
  start: () => void
  stop: () => void
  refreshNow: () => Promise<void>
}

const FATAL_ERROR_CODES = new Set<number>([
  BUSINESS_CODE.NOT_FOUND,
  BUSINESS_CODE.UNAUTHORIZED,
  BUSINESS_CODE.FORBIDDEN,
])

function isFatalPollingError(error: unknown): boolean {
  return isBizError(error) && FATAL_ERROR_CODES.has(error.code)
}

export function useResumePolling<T>(options: ResumePollingOptions<T>): ResumePollingController {
  const intervalMs = options.intervalMs ?? 2000
  const maxDurationMs = options.maxDurationMs ?? 60_000
  const maxConsecutiveErrors = Math.max(1, options.maxConsecutiveErrors ?? 3)
  const immediate = options.immediate ?? true

  const isPolling = ref(false)
  const elapsedMs = ref(0)

  let startedAt = 0
  let hasStarted = false
  let cycleTimer: number | null = null
  let elapsedTimer: number | null = null
  let deadlineTimer: number | null = null
  let controller: AbortController | null = null
  let requestSeq = 0
  let consecutiveErrors = 0
  let pausedByVisibility = false

  function updateElapsed(): void {
    if (!hasStarted) return
    const elapsed = Date.now() - startedAt
    elapsedMs.value = Math.min(maxDurationMs, Math.max(0, elapsed))
  }

  function clearCycleTimer(): void {
    if (cycleTimer != null) {
      window.clearTimeout(cycleTimer)
      cycleTimer = null
    }
  }

  function clearTimers(): void {
    clearCycleTimer()
    if (elapsedTimer != null) {
      window.clearInterval(elapsedTimer)
      elapsedTimer = null
    }
    if (deadlineTimer != null) {
      window.clearTimeout(deadlineTimer)
      deadlineTimer = null
    }
  }

  function scheduleNext(): void {
    if (!isPolling.value || cycleTimer != null) return
    if (document.visibilityState === 'hidden') {
      pausedByVisibility = true
      return
    }
    cycleTimer = window.setTimeout(() => {
      cycleTimer = null
      if (!isPolling.value) return
      if (document.visibilityState === 'hidden') {
        pausedByVisibility = true
        return
      }
      void fetchOnce()
    }, intervalMs)
  }

  async function fetchOnce(): Promise<void> {
    if (!isPolling.value) return
    if (document.visibilityState === 'hidden') {
      pausedByVisibility = true
      return
    }
    clearCycleTimer()
    const seq = ++requestSeq
    controller?.abort()
    const current = new AbortController()
    controller = current

    try {
      const value = await options.fetcher(current.signal)
      if (seq !== requestSeq || !isPolling.value) return
      controller = null
      consecutiveErrors = 0
      pausedByVisibility = false
      updateElapsed()
      options.onData(value)
      if (!options.shouldContinue(value)) {
        stop()
        return
      }
      scheduleNext()
    } catch (error) {
      if (seq !== requestSeq || !isPolling.value) return
      controller = null
      consecutiveErrors += 1
      updateElapsed()
      const fatal = isFatalPollingError(error)
      options.onError?.(error, { consecutiveErrors, fatal })
      if (!isPolling.value) return
      if (fatal || consecutiveErrors >= maxConsecutiveErrors) {
        stop()
        return
      }
      scheduleNext()
    }
  }

  function start(): void {
    stop()
    isPolling.value = true
    hasStarted = true
    startedAt = Date.now()
    elapsedMs.value = 0
    consecutiveErrors = 0
    pausedByVisibility = false
    elapsedTimer = window.setInterval(updateElapsed, 1000)
    deadlineTimer = window.setTimeout(() => {
      deadlineTimer = null
      if (!isPolling.value) return
      updateElapsed()
      stop()
      options.onTimeout?.()
    }, maxDurationMs)

    if (immediate) {
      void fetchOnce()
    } else {
      scheduleNext()
    }
  }

  function stop(): void {
    isPolling.value = false
    requestSeq += 1
    clearTimers()
    controller?.abort()
    controller = null
    pausedByVisibility = false
    updateElapsed()
  }

  async function refreshNow(): Promise<void> {
    if (!isPolling.value) return
    await fetchOnce()
  }

  function handleVisibility(): void {
    if (!isPolling.value) return
    if (document.visibilityState === 'hidden') {
      clearCycleTimer()
      pausedByVisibility = true
      return
    }
    if (!pausedByVisibility) return
    pausedByVisibility = false
    void fetchOnce()
  }

  if (options.handleVisibility !== false) {
    document.addEventListener('visibilitychange', handleVisibility)
  }

  onScopeDispose(() => {
    document.removeEventListener('visibilitychange', handleVisibility)
    stop()
  })

  return { isPolling, elapsedMs, start, stop, refreshNow }
}
