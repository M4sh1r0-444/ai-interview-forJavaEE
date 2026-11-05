import type { AxiosProgressEvent, AxiosRequestConfig } from 'axios'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import { BizError } from '@/api/http'

const mocks = vi.hoisted(() => ({
  request: vi.fn(),
}))

vi.mock('@/api/http', async (importOriginal) => {
  const actual = await importOriginal<typeof import('@/api/http')>()
  return { ...actual, request: mocks.request }
})

import * as api from '@/api/resume'

/** 最近一次 request() 的配置；API 层测试只关心请求形状。 */
function lastRequestConfig(): AxiosRequestConfig {
  const calls = mocks.request.mock.calls
  return calls[calls.length - 1]?.[0] as AxiosRequestConfig
}

beforeEach(() => {
  mocks.request.mockReset()
  mocks.request.mockResolvedValue(undefined)
})

describe('简历上传与查询 API', () => {
  it('上传使用 FormData，positionId 有值才 append，超时 60s 且不手设 Content-Type', async () => {
    const file = new File(['# 简历'], 'resume.md', { type: 'text/markdown' })
    mocks.request.mockResolvedValueOnce({ id: 1, status: 'ANALYZING' })

    await expect(api.uploadResume(file, 3)).resolves.toEqual({ id: 1, status: 'ANALYZING' })

    const config = lastRequestConfig()
    expect(config).toMatchObject({ url: '/api/resumes', method: 'POST', timeout: 60_000 })
    expect(config.headers).toBeUndefined()
    expect(config.data).toBeInstanceOf(FormData)
    const form = config.data as FormData
    expect(form.get('file')).toBe(file)
    expect(form.get('positionId')).toBe('3')
  })

  it('不传岗位时 FormData 不包含 positionId', async () => {
    await api.uploadResume(new File(['x'], 'resume.txt'))
    const form = lastRequestConfig().data as FormData
    expect(form.get('positionId')).toBeNull()
  })

  it('上传进度只在百分比变化时回调，且 total 缺失时不回调', async () => {
    const onProgress = vi.fn()
    await api.uploadResume(new File(['x'], 'resume.txt'), undefined, onProgress)
    const config = lastRequestConfig()

    config.onUploadProgress?.({ loaded: 50, total: 100, bytes: 50 } as AxiosProgressEvent)
    config.onUploadProgress?.({ loaded: 50, total: 100, bytes: 50 } as AxiosProgressEvent)
    config.onUploadProgress?.({ loaded: 100, total: 100, bytes: 50 } as AxiosProgressEvent)
    config.onUploadProgress?.({ loaded: 10, total: 0, bytes: 10 } as AxiosProgressEvent)

    expect(onProgress.mock.calls).toEqual([[50], [100]])
  })

  it('列表、详情、分析与重点技能使用约定路径/参数/超时', async () => {
    const controller = new AbortController()

    await api.listResumes({ page: 2, size: 20, signal: controller.signal })
    expect(lastRequestConfig()).toMatchObject({
      url: '/api/resumes',
      method: 'GET',
      params: { page: 2, size: 20 },
      timeout: 20_000,
    })
    expect(lastRequestConfig().signal).toBe(controller.signal)

    await api.getResume(7, controller.signal)
    expect(lastRequestConfig()).toMatchObject({
      url: '/api/resumes/7',
      method: 'GET',
      timeout: 20_000,
    })
    expect(lastRequestConfig().signal).toBe(controller.signal)

    await api.getResumeAnalysis(7)
    expect(lastRequestConfig()).toMatchObject({
      url: '/api/resumes/7/analysis',
      method: 'GET',
      timeout: 20_000,
    })
    expect(lastRequestConfig().signal).toBeUndefined()

    await api.getFocusSkills(7, 3, controller.signal)
    expect(lastRequestConfig()).toMatchObject({
      url: '/api/resumes/7/focus-skills',
      method: 'GET',
      params: { positionId: 3 },
    })
    expect(lastRequestConfig().signal).toBe(controller.signal)

    await api.getFocusSkills(7)
    expect(lastRequestConfig().params).toBeUndefined()
  })

  it('重新分析/设默认/删除使用约定方法与超时', async () => {
    await api.reanalyzeResume(5)
    expect(lastRequestConfig()).toMatchObject({
      url: '/api/resumes/5/reanalyze',
      method: 'POST',
      timeout: 30_000,
    })

    await api.setActiveResume(5)
    expect(lastRequestConfig()).toMatchObject({ url: '/api/resumes/5/active', method: 'PUT' })

    await api.deleteResume(5)
    expect(lastRequestConfig()).toMatchObject({ url: '/api/resumes/5', method: 'DELETE' })
  })

  it('透传后端返回值并把业务错误抛给页面', async () => {
    mocks.request.mockResolvedValueOnce({ records: [], total: 0, size: 10, current: 1, pages: 0 })
    await expect(api.listResumes({ page: 1, size: 10 })).resolves.toMatchObject({ total: 0 })

    const error = new BizError(10010, '简历数量/频次超出限额')
    mocks.request.mockRejectedValueOnce(error)
    await expect(api.uploadResume(new File(['x'], 'resume.md'))).rejects.toBe(error)
  })
})
