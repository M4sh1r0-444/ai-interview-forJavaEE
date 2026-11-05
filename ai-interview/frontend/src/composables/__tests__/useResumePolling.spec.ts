import { effectScope, type EffectScope } from 'vue'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import { BizError } from '@/api/http'
import { useResumePolling, type ResumePollingOptions } from '@/composables/useResumePolling'

type PollValue = { status: 'ANALYZING' | 'ANALYZED' }

let scope: EffectScope | null = null
let visibility: DocumentVisibilityState = 'visible'

function setVisibility(value: DocumentVisibilityState): void {
  visibility = value
  Object.defineProperty(document, 'visibilityState', {
    configurable: true,
    get: () => visibility,
  })
}

function dispatchVisibility(value: DocumentVisibilityState): void {
  setVisibility(value)
  document.dispatchEvent(new Event('visibilitychange'))
}

/** 使用异步版假定时器推进，顺带清空微任务队列（flushPromises 的 setTimeout 会被假定时器挂起）。 */
async function flush(): Promise<void> {
  await vi.advanceTimersByTimeAsync(0)
}

function createPolling(
  options: Partial<ResumePollingOptions<PollValue>> &
    Pick<ResumePollingOptions<PollValue>, 'fetcher'>,
) {
  const current = effectScope()
  scope = current
  return current.run(() =>
    useResumePolling<PollValue>({
      shouldContinue: (value) => value.status === 'ANALYZING',
      onData: vi.fn(),
      ...options,
    }),
  )!
}

beforeEach(() => {
  vi.useFakeTimers()
  setVisibility('visible')
})

afterEach(() => {
  scope?.stop()
  scope = null
  vi.useRealTimers()
})

describe('useResumePolling', () => {
  it('start 立即请求一次，之后每 2s 才发起下一次且无请求重叠', async () => {
    const fetcher = vi.fn().mockResolvedValue({ status: 'ANALYZING' })
    const polling = createPolling({ fetcher })

    polling.start()
    await flush()
    expect(fetcher).toHaveBeenCalledTimes(1)
    expect(polling.isPolling.value).toBe(true)

    await vi.advanceTimersByTimeAsync(1999)
    expect(fetcher).toHaveBeenCalledTimes(1)

    await vi.advanceTimersByTimeAsync(1)
    expect(fetcher).toHaveBeenCalledTimes(2)

    // 第二次请求挂起时，时间继续走也不会堆叠第三次请求
    let release!: (value: PollValue) => void
    fetcher.mockImplementationOnce(() => new Promise<PollValue>((resolve) => (release = resolve)))
    await vi.advanceTimersByTimeAsync(2000)
    expect(fetcher).toHaveBeenCalledTimes(3)

    await vi.advanceTimersByTimeAsync(10_000)
    expect(fetcher).toHaveBeenCalledTimes(3)

    release({ status: 'ANALYZING' })
    await flush()
    await vi.advanceTimersByTimeAsync(2000)
    expect(fetcher).toHaveBeenCalledTimes(4)
  })

  it('shouldContinue 为 false 时停止轮询且不再发请求', async () => {
    const fetcher = vi.fn().mockResolvedValue({ status: 'ANALYZED' })
    const onData = vi.fn()
    const polling = createPolling({ fetcher, onData })

    polling.start()
    await flush()

    expect(onData).toHaveBeenCalledWith({ status: 'ANALYZED' })
    expect(polling.isPolling.value).toBe(false)

    await vi.advanceTimersByTimeAsync(10_000)
    expect(fetcher).toHaveBeenCalledTimes(1)
  })

  it('refreshNow 立即补拉一次，且不影响既有轮询节奏', async () => {
    const fetcher = vi.fn().mockResolvedValue({ status: 'ANALYZING' })
    const onData = vi.fn()
    const polling = createPolling({ fetcher, onData })

    polling.start()
    await flush()
    expect(fetcher).toHaveBeenCalledTimes(1)

    await polling.refreshNow()
    expect(fetcher).toHaveBeenCalledTimes(2)
    expect(onData).toHaveBeenCalledTimes(2)
    expect(polling.isPolling.value).toBe(true)

    await vi.advanceTimersByTimeAsync(2000)
    expect(fetcher).toHaveBeenCalledTimes(3)
  })

  it('60s 到限时停止并回调 onTimeout，elapsedMs 同步封顶', async () => {
    const fetcher = vi.fn().mockResolvedValue({ status: 'ANALYZING' })
    const onTimeout = vi.fn()
    const polling = createPolling({ fetcher, onTimeout })

    polling.start()
    await flush()
    await vi.advanceTimersByTimeAsync(60_000)

    expect(onTimeout).toHaveBeenCalledTimes(1)
    expect(polling.isPolling.value).toBe(false)
    expect(polling.elapsedMs.value).toBe(60_000)

    const calls = fetcher.mock.calls.length
    await vi.advanceTimersByTimeAsync(10_000)
    expect(fetcher).toHaveBeenCalledTimes(calls)
  })

  it('stop 中止在途请求并丢弃过期响应', async () => {
    let aborted = false
    const fetcher = vi.fn(
      (signal: AbortSignal) =>
        new Promise<PollValue>((resolve, reject) => {
          signal.addEventListener('abort', () => {
            aborted = true
            reject(new BizError(-1, '请求已取消'))
          })
          window.setTimeout(() => resolve({ status: 'ANALYZING' }), 5000)
        }),
    )
    const onError = vi.fn()
    const onData = vi.fn()
    const polling = createPolling({ fetcher, onData, onError })

    polling.start()
    await flush()
    expect(fetcher).toHaveBeenCalledTimes(1)

    polling.stop()
    expect(aborted).toBe(true)
    expect(polling.isPolling.value).toBe(false)
    await flush()
    expect(onData).not.toHaveBeenCalled()
    expect(onError).not.toHaveBeenCalled()
  })

  it('页面隐藏时暂停，恢复可见后立即补一次请求', async () => {
    const fetcher = vi.fn().mockResolvedValue({ status: 'ANALYZING' })
    const polling = createPolling({ fetcher })

    polling.start()
    await flush()
    expect(fetcher).toHaveBeenCalledTimes(1)

    dispatchVisibility('hidden')
    await vi.advanceTimersByTimeAsync(5000)
    expect(fetcher).toHaveBeenCalledTimes(1)

    dispatchVisibility('visible')
    await flush()
    expect(fetcher).toHaveBeenCalledTimes(2)

    await vi.advanceTimersByTimeAsync(2000)
    expect(fetcher).toHaveBeenCalledTimes(3)

    dispatchVisibility('visible')
  })

  it('瞬时错误静默重试，连续错误达到上限后停止', async () => {
    const fetcher = vi
      .fn()
      .mockRejectedValueOnce(new BizError(50001, '服务异常'))
      .mockResolvedValueOnce({ status: 'ANALYZING' })
    const onError = vi.fn()
    const polling = createPolling({ fetcher, onError, maxConsecutiveErrors: 2 })

    polling.start()
    await flush()
    expect(onError).toHaveBeenCalledTimes(1)
    expect(onError.mock.calls[0][1]).toEqual({ consecutiveErrors: 1, fatal: false })
    expect(polling.isPolling.value).toBe(true)

    await vi.advanceTimersByTimeAsync(2000)
    expect(fetcher).toHaveBeenCalledTimes(2)
    expect(polling.isPolling.value).toBe(true)

    fetcher.mockRejectedValue(new BizError(50001, '服务异常'))
    await vi.advanceTimersByTimeAsync(2000)
    await vi.advanceTimersByTimeAsync(2000)

    const lastInfo = onError.mock.calls[onError.mock.calls.length - 1][1] as {
      consecutiveErrors: number
    }
    expect(lastInfo.consecutiveErrors).toBe(2)
    expect(polling.isPolling.value).toBe(false)
  })

  it('40401 视为不可恢复错误立即停止', async () => {
    const fetcher = vi.fn().mockRejectedValue(new BizError(40401, '简历不存在'))
    const onError = vi.fn()
    const polling = createPolling({ fetcher, onError })

    polling.start()
    await flush()

    expect(onError).toHaveBeenCalledTimes(1)
    expect(onError.mock.calls[0][1]).toEqual({ consecutiveErrors: 1, fatal: true })
    expect(polling.isPolling.value).toBe(false)

    await vi.advanceTimersByTimeAsync(5000)
    expect(fetcher).toHaveBeenCalledTimes(1)
  })

  it('effectScope 销毁时停止轮询并清理定时器', async () => {
    const fetcher = vi.fn().mockResolvedValue({ status: 'ANALYZING' })
    const polling = createPolling({ fetcher })

    polling.start()
    await flush()
    expect(fetcher).toHaveBeenCalledTimes(1)

    scope?.stop()
    scope = null
    expect(polling.isPolling.value).toBe(false)

    await vi.advanceTimersByTimeAsync(10_000)
    expect(fetcher).toHaveBeenCalledTimes(1)
  })

  it('immediate=false 时按间隔发起首次请求', async () => {
    const fetcher = vi.fn().mockResolvedValue({ status: 'ANALYZING' })
    const polling = createPolling({ fetcher, immediate: false })

    polling.start()
    await flush()
    expect(fetcher).not.toHaveBeenCalled()

    await vi.advanceTimersByTimeAsync(2000)
    expect(fetcher).toHaveBeenCalledTimes(1)
  })
})
