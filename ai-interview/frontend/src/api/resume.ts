import { cleanParams, request } from '@/api/http'
import type { PageResult } from '@/types/api'
import type {
  FocusSkillsVO,
  ResumeAnalysisVO,
  ResumeDetailVO,
  ResumeItemVO,
  UploadResumeVO,
} from '@/types/resume'

/**
 * 简历接口（简历前端计划 §5.3 / 协议 R-01~R-08）。
 * 全部经现有 request<T>() 入口，不直接 import axios，不在 API 层自动重试；
 * 轮询/重试由页面 composable 控制。
 */

export interface ListResumeParams {
  page: number
  size: number
  signal?: AbortSignal
}

/** R-01：multipart 上传；positionId 有值才 append，禁止手设 Content-Type/boundary。 */
export function uploadResume(
  file: File,
  positionId?: number,
  onProgress?: (percent: number) => void,
): Promise<UploadResumeVO> {
  const form = new FormData()
  form.append('file', file)
  if (positionId != null) form.append('positionId', String(positionId))

  let lastPercent = -1
  return request<UploadResumeVO>({
    url: '/api/resumes',
    method: 'POST',
    data: form,
    timeout: 60_000,
    onUploadProgress: (event: { loaded: number; total?: number }) => {
      if (!onProgress || !event.total) return
      const percent = Math.max(0, Math.min(100, Math.round((event.loaded / event.total) * 100)))
      if (percent === lastPercent) return
      lastPercent = percent
      onProgress(percent)
    },
  })
}

/** R-02：服务端分页，createdAt 倒序；size 1~50（越界 40002）。 */
export function listResumes({
  page,
  size,
  signal,
}: ListResumeParams): Promise<PageResult<ResumeItemVO>> {
  return request<PageResult<ResumeItemVO>>({
    url: '/api/resumes',
    method: 'GET',
    params: { page, size },
    timeout: 20_000,
    ...(signal ? { signal } : {}),
  })
}

/** R-03：详情/轮询主端点；ANALYZED 时内嵌 analysis/profile/digest。 */
export function getResume(id: number, signal?: AbortSignal): Promise<ResumeDetailVO> {
  return request<ResumeDetailVO>({
    url: `/api/resumes/${id}`,
    method: 'GET',
    timeout: 20_000,
    ...(signal ? { signal } : {}),
  })
}

/** R-04：仅分析结果；分析中 10006、解析失败 10008、分析失败 10007。 */
export function getResumeAnalysis(id: number, signal?: AbortSignal): Promise<ResumeAnalysisVO> {
  return request<ResumeAnalysisVO>({
    url: `/api/resumes/${id}/analysis`,
    method: 'GET',
    timeout: 20_000,
    ...(signal ? { signal } : {}),
  })
}

/** R-05：重新分析（覆盖旧结果）；分析中重复调用 10006。 */
export function reanalyzeResume(id: number): Promise<UploadResumeVO> {
  return request<UploadResumeVO>({
    url: `/api/resumes/${id}/reanalyze`,
    method: 'POST',
    timeout: 30_000,
  })
}

/** R-06：设为默认（仅 ANALYZED）；响应可能只含最小字段，调用方以刷新为准。 */
export function setActiveResume(id: number): Promise<{ id: number; isActive: boolean }> {
  return request<{ id: number; isActive: boolean }>({
    url: `/api/resumes/${id}/active`,
    method: 'PUT',
    timeout: 20_000,
  })
}

/** R-07：逻辑删除；历史面试报告不受影响。 */
export function deleteResume(id: number): Promise<{ id: number; deleted: boolean }> {
  return request<{ id: number; deleted: boolean }>({
    url: `/api/resumes/${id}`,
    method: 'DELETE',
    timeout: 20_000,
  })
}

/** R-08：重点考察预览；positionId 缺省时后端使用简历绑定岗位。 */
export function getFocusSkills(
  id: number,
  positionId?: number,
  signal?: AbortSignal,
): Promise<FocusSkillsVO> {
  const params = cleanParams({ positionId })
  const config: Parameters<typeof request>[0] = {
    url: `/api/resumes/${id}/focus-skills`,
    method: 'GET',
    timeout: 20_000,
  }
  if (Object.keys(params).length > 0) config.params = params
  if (signal) config.signal = signal
  return request<FocusSkillsVO>(config)
}
