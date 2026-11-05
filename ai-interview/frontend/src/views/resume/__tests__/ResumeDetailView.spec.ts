import { flushPromises, mount, type VueWrapper } from '@vue/test-utils'
import { ElMessage, ElMessageBox } from 'element-plus'
import { createMemoryHistory, createRouter, type Router } from 'vue-router'
import { afterEach, describe, expect, it, vi } from 'vitest'

import { BizError } from '@/api/http'
import ResumeDetailView from '@/views/resume/ResumeDetailView.vue'
import type { ResumeAnalysisVO, ResumeDetailVO } from '@/types/resume'

const mocks = vi.hoisted(() => ({
  getResume: vi.fn(),
  getResumeAnalysis: vi.fn(),
  reanalyzeResume: vi.fn(),
  setActiveResume: vi.fn(),
  deleteResume: vi.fn(),
}))

vi.mock('@/api/resume', () => ({
  getResume: mocks.getResume,
  getResumeAnalysis: mocks.getResumeAnalysis,
  reanalyzeResume: mocks.reanalyzeResume,
  setActiveResume: mocks.setActiveResume,
  deleteResume: mocks.deleteResume,
}))

vi.mock('echarts/core', () => ({
  init: () => ({ setOption: vi.fn(), resize: vi.fn(), dispose: vi.fn() }),
}))

vi.mock('@/utils/echarts', () => ({
  ensureEcharts: vi.fn(),
}))

const wrappers: VueWrapper[] = []

function track<T extends VueWrapper>(wrapper: T): T {
  wrappers.push(wrapper)
  return wrapper
}

function analysis(overrides: Partial<ResumeAnalysisVO> = {}): ResumeAnalysisVO {
  return {
    resumeId: 21,
    provider: 'mock',
    overallScore: 82,
    dimensionScores: {
      basic: 72,
      education: 78,
      skill: 88,
      project: 64,
      experience: 70,
      expression: 90,
    },
    strengths: ['项目描述包含量化结果'],
    suggestions: [
      {
        riskLevel: 'HIGH',
        dimension: 'skill',
        title: '技能缺少分层',
        issue: 'issue-high',
        suggestion: 'suggestion-high',
        evidence: 'evidence-high',
      },
      {
        riskLevel: 'MEDIUM',
        dimension: 'project',
        title: '项目深度不足',
        issue: 'issue-medium',
        suggestion: 'suggestion-medium',
        evidence: 'evidence-medium',
      },
      {
        riskLevel: 'LOW',
        dimension: 'expression',
        title: '排版可优化',
        issue: 'issue-low',
        suggestion: 'suggestion-low',
      },
    ],
    summary: '总评：结构清晰，建议补强项目深度。',
    createdAt: '2026-10-27T10:05:00',
    ...overrides,
  }
}

function detail(overrides: Partial<ResumeDetailVO> = {}): ResumeDetailVO {
  return {
    id: 21,
    fileName: 'resume_demo.md',
    fileType: 'MD',
    fileSize: 2048,
    positionId: 1,
    positionName: 'Java 后端开发',
    status: 'ANALYZED',
    charCount: 1600,
    isActive: false,
    createdAt: '2026-10-27T10:00:00',
    updatedAt: '2026-10-27T10:05:00',
    digest: {
      skills: [
        { name: 'Java', level: '精通' },
        { name: 'Redis', level: '熟悉' },
      ],
      projects: [
        {
          name: '在线面试平台',
          techStack: ['Spring Boot', 'MySQL'],
          highlights: ['支持 1000 并发'],
        },
      ],
      experiences: [{ org: '某科技公司', role: '后端实习生', months: 3 }],
      education: { degree: '本科', major: '软件工程' },
    },
    analysis: analysis(),
    ...overrides,
  }
}

async function createTestRouter(path: string): Promise<Router> {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/resumes', name: 'resumes', component: { template: '<div />' } },
      {
        path: '/resumes/:id(\\d+)',
        name: 'resume-detail',
        component: ResumeDetailView,
      },
      { path: '/interview/setup', name: 'interview-setup', component: { template: '<div />' } },
      { path: '/home', name: 'home', component: { template: '<div />' } },
    ],
  })
  await router.push(path)
  await router.isReady()
  return router
}

function mountPage(router: Router): VueWrapper {
  return track(
    mount(ResumeDetailView, {
      global: { plugins: [router] },
      attachTo: document.body,
    }),
  )
}

afterEach(() => {
  while (wrappers.length > 0) wrappers.pop()?.unmount()
  vi.useRealTimers()
  document.body.innerHTML = ''
})

describe('ResumeDetailView', () => {
  it('ANALYZING 每 2s 轮询，ANALYZED 后停止并渲染六维、建议与摘要', async () => {
    mocks.getResume
      .mockResolvedValueOnce(
        detail({ status: 'ANALYZING', analysis: null, digest: null, failReason: null }),
      )
      .mockResolvedValueOnce(detail())

    const router = await createTestRouter('/resumes/21')
    vi.useFakeTimers()
    const wrapper = mountPage(router)

    await vi.advanceTimersByTimeAsync(0)
    expect(mocks.getResume).toHaveBeenCalledWith(21, expect.any(AbortSignal))
    expect(wrapper.text()).toContain('正在解析并分析简历')
    expect(wrapper.text()).toContain('分析中')
    expect(wrapper.find('[data-testid="resume-score-panel"]').exists()).toBe(false)

    await vi.advanceTimersByTimeAsync(2000)
    expect(mocks.getResume).toHaveBeenCalledTimes(2)
    expect(wrapper.find('[data-testid="resume-score-panel"]').exists()).toBe(true)
    expect(wrapper.get('[data-testid="score-ring-value"]').text()).toBe('82')
    expect(wrapper.text()).toContain('总评：结构清晰')
    expect(wrapper.get('[data-testid="resume-risk-HIGH"]').text()).toContain('技能缺少分层')
    expect(wrapper.text()).toContain('在线面试平台')
    expect(wrapper.text()).toContain('支持 1000 并发')

    await vi.advanceTimersByTimeAsync(6000)
    expect(mocks.getResume).toHaveBeenCalledTimes(2)
  })

  it('ANALYZED 缺 analysis 时补拉一次 R-04 并渲染', async () => {
    mocks.getResume.mockResolvedValue(detail({ analysis: null }))
    mocks.getResumeAnalysis.mockResolvedValue(analysis())

    const router = await createTestRouter('/resumes/21')
    const wrapper = mountPage(router)
    await flushPromises()
    await flushPromises()

    expect(mocks.getResumeAnalysis).toHaveBeenCalledWith(21, expect.any(AbortSignal))
    expect(wrapper.find('[data-testid="resume-score-panel"]').exists()).toBe(true)
    expect(wrapper.text()).toContain('总评：结构清晰')
  })

  it('R-04 返回 10006 时继续轮询，不展示全局错误', async () => {
    mocks.getResume.mockResolvedValue(detail({ analysis: null }))
    mocks.getResumeAnalysis.mockRejectedValue(new BizError(10006, '分析结果尚未就绪'))

    const router = await createTestRouter('/resumes/21')
    vi.useFakeTimers()
    const wrapper = mountPage(router)
    await vi.advanceTimersByTimeAsync(0)
    await vi.advanceTimersByTimeAsync(2000)

    expect(mocks.getResumeAnalysis).toHaveBeenCalledTimes(1)
    expect(mocks.getResume.mock.calls.length).toBeGreaterThanOrEqual(2)
    expect(wrapper.text()).not.toContain('10006')
    expect(wrapper.find('[data-testid="resume-score-panel"]').exists()).toBe(false)
  })

  it('FAILED [PARSE] 展示去前缀原因，主按钮为重新上传并回到列表上传区', async () => {
    mocks.getResume.mockResolvedValue(
      detail({
        status: 'FAILED',
        analysis: null,
        digest: null,
        profile: null,
        failReason: '[PARSE] 抽取文本过短（少于 200 字）',
      }),
    )

    const router = await createTestRouter('/resumes/21')
    const wrapper = mountPage(router)
    await flushPromises()

    const reason = wrapper.get('[data-testid="resume-fail-reason"]')
    expect(reason.text()).toContain('抽取文本过短（少于 200 字）')
    expect(reason.text()).not.toContain('[PARSE]')
    expect(wrapper.get('[data-testid="resume-reupload"]').text()).toContain('重新上传文本型文件')
    expect(wrapper.get('[data-testid="resume-reanalyze"]').text()).toContain('仍要重新分析')

    await wrapper.get('[data-testid="resume-reupload"]').trigger('click')
    await flushPromises()
    expect(router.currentRoute.value.name).toBe('resumes')
    expect(router.currentRoute.value.query.focus).toBe('upload')
  })

  it('FAILED 无前缀时展示未知原因，不伪造 [AI] 分类', async () => {
    mocks.getResume.mockResolvedValue(
      detail({
        status: 'FAILED',
        analysis: null,
        digest: null,
        failReason: '存储文件损坏，无法读取',
      }),
    )

    const router = await createTestRouter('/resumes/21')
    const wrapper = mountPage(router)
    await flushPromises()

    expect(wrapper.get('[data-testid="resume-fail-reason"]').text()).toContain('存储文件损坏')
    const panel = wrapper.get('[data-testid="resume-failure"]')
    expect(panel.text()).toContain('未知原因')
    expect(panel.text()).not.toContain('[AI]')
    expect(panel.text()).toContain('重新分析')
  })

  it('strengths 缺席时按空数组兜底，不使整页崩溃', async () => {
    mocks.getResume.mockResolvedValue(
      detail({ analysis: analysis({ strengths: null as unknown as string[] }) }),
    )

    const router = await createTestRouter('/resumes/21')
    const wrapper = mountPage(router)
    await flushPromises()

    expect(wrapper.find('[data-testid="resume-score-panel"]').exists()).toBe(true)
    expect(wrapper.text()).toContain('暂无亮点记录')
  })

  it('R-04 返回非 10006 错误时展示页面内提示并停止补拉', async () => {
    mocks.getResume.mockResolvedValue(detail({ analysis: null }))
    mocks.getResumeAnalysis.mockRejectedValue(new BizError(10007, '分析失败，请重新分析'))

    const router = await createTestRouter('/resumes/21')
    const wrapper = mountPage(router)
    await flushPromises()
    await flushPromises()

    expect(mocks.getResumeAnalysis).toHaveBeenCalledTimes(1)
    expect(wrapper.text()).toContain('分析结果暂不可用')
    expect(wrapper.text()).toContain('分析失败，请重新分析')
    expect(wrapper.find('[data-testid="resume-score-panel"]').exists()).toBe(false)
  })

  it('轮询网络错误时保留已有进度并提示同步失败', async () => {
    mocks.getResume
      .mockResolvedValueOnce(
        detail({ status: 'ANALYZING', analysis: null, digest: null, failReason: null }),
      )
      .mockRejectedValueOnce(new BizError(-1, '网络异常，请检查后端服务后重试'))

    const router = await createTestRouter('/resumes/21')
    vi.useFakeTimers()
    const wrapper = mountPage(router)
    await vi.advanceTimersByTimeAsync(0)
    expect(wrapper.text()).toContain('正在解析并分析简历')

    await vi.advanceTimersByTimeAsync(2000)
    await vi.advanceTimersByTimeAsync(0)

    expect(mocks.getResume.mock.calls.length).toBeGreaterThanOrEqual(2)
    expect(wrapper.text()).toContain('正在解析并分析简历')
    expect(wrapper.text()).toContain('同步失败')
    expect(wrapper.text()).toContain('网络异常')
  })

  it('FAILED [AI] 重新分析后进入 ANALYZING，并轮询到 ANALYZED', async () => {
    mocks.getResume
      .mockResolvedValueOnce(
        detail({
          status: 'FAILED',
          analysis: null,
          digest: null,
          failReason: '[AI] 分析超时',
        }),
      )
      .mockResolvedValueOnce(
        detail({ status: 'ANALYZING', analysis: null, digest: null, failReason: null }),
      )
      .mockResolvedValueOnce(detail())
    mocks.reanalyzeResume.mockResolvedValue({
      id: 21,
      fileName: 'resume_demo.md',
      fileType: 'MD',
      fileSize: 2048,
      status: 'ANALYZING',
      createdAt: '2026-10-27T10:10:00',
    })
    vi.spyOn(ElMessageBox, 'confirm').mockResolvedValue('confirm' as never)
    vi.spyOn(ElMessage, 'success').mockImplementation(() => undefined as never)

    const router = await createTestRouter('/resumes/21')
    vi.useFakeTimers()
    const wrapper = mountPage(router)
    await vi.advanceTimersByTimeAsync(0)
    expect(wrapper.get('[data-testid="resume-reanalyze"]').text()).toContain('重新分析')

    await wrapper.get('[data-testid="resume-reanalyze"]').trigger('click')
    await vi.advanceTimersByTimeAsync(0)

    expect(mocks.reanalyzeResume).toHaveBeenCalledWith(21)
    expect(wrapper.text()).toContain('正在解析并分析简历')

    await vi.advanceTimersByTimeAsync(2000)
    expect(wrapper.find('[data-testid="resume-score-panel"]').exists()).toBe(true)
    expect(wrapper.text()).toContain('总评：结构清晰')
  })

  it('重新分析返回 10006 时提示正在分析并继续轮询', async () => {
    mocks.getResume
      .mockResolvedValueOnce(
        detail({
          status: 'FAILED',
          analysis: null,
          digest: null,
          failReason: '[AI] 分析超时',
        }),
      )
      .mockResolvedValueOnce(
        detail({ status: 'ANALYZING', analysis: null, digest: null, failReason: null }),
      )
    mocks.reanalyzeResume.mockRejectedValue(new BizError(10006, '简历分析进行中，请勿重复发起'))
    vi.spyOn(ElMessageBox, 'confirm').mockResolvedValue('confirm' as never)
    const info = vi.spyOn(ElMessage, 'info').mockImplementation(() => undefined as never)

    const router = await createTestRouter('/resumes/21')
    vi.useFakeTimers()
    const wrapper = mountPage(router)
    await vi.advanceTimersByTimeAsync(0)

    await wrapper.get('[data-testid="resume-reanalyze"]').trigger('click')
    await vi.advanceTimersByTimeAsync(0)

    expect(info).toHaveBeenCalled()
    expect(mocks.getResume.mock.calls.length).toBeGreaterThanOrEqual(2)
    expect(wrapper.text()).toContain('正在解析并分析简历')
  })

  it('超过 60s 停止轮询并提示稍后刷新', async () => {
    mocks.getResume.mockResolvedValue(
      detail({ status: 'ANALYZING', analysis: null, digest: null, failReason: null }),
    )

    const router = await createTestRouter('/resumes/21')
    vi.useFakeTimers()
    const wrapper = mountPage(router)
    await vi.advanceTimersByTimeAsync(0)
    await vi.advanceTimersByTimeAsync(60_000)

    expect(wrapper.text()).toContain('已超过 60 秒仍未完成')
    const calls = mocks.getResume.mock.calls.length
    await vi.advanceTimersByTimeAsync(10_000)
    expect(mocks.getResume).toHaveBeenCalledTimes(calls)
  })

  it('40401 显示空态且不提供重试，可返回列表', async () => {
    mocks.getResume.mockRejectedValue(new BizError(40401, '简历不存在或已删除'))

    const router = await createTestRouter('/resumes/21')
    const wrapper = mountPage(router)
    await flushPromises()

    const notFound = wrapper.get('[data-testid="resume-not-found"]')
    expect(notFound.text()).toContain('简历不存在或已删除')
    expect(wrapper.text()).not.toContain('重试')

    await notFound.find('button').trigger('click')
    await flushPromises()
    expect(router.currentRoute.value.name).toBe('resumes')
  })

  it('设为默认后刷新详情并回显“当前默认”', async () => {
    mocks.getResume
      .mockResolvedValueOnce(detail({ isActive: false }))
      .mockResolvedValueOnce(detail({ isActive: true }))
    mocks.setActiveResume.mockResolvedValue({ id: 21, isActive: true })
    vi.spyOn(ElMessage, 'success').mockImplementation(() => undefined as never)

    const router = await createTestRouter('/resumes/21')
    const wrapper = mountPage(router)
    await flushPromises()

    await wrapper.get('[data-testid="resume-active"]').trigger('click')
    await flushPromises()

    expect(mocks.setActiveResume).toHaveBeenCalledWith(21)
    expect(wrapper.get('[data-testid="resume-active"]').text()).toContain('当前默认')
    expect(wrapper.text()).toContain('默认简历')
  })

  it('删除二次确认后回到简历列表', async () => {
    mocks.getResume.mockResolvedValue(detail())
    mocks.deleteResume.mockResolvedValue({ id: 21, deleted: true })
    vi.spyOn(ElMessageBox, 'confirm').mockResolvedValue('confirm' as never)
    vi.spyOn(ElMessage, 'success').mockImplementation(() => undefined as never)

    const router = await createTestRouter('/resumes/21')
    const wrapper = mountPage(router)
    await flushPromises()

    await wrapper.get('[data-testid="resume-delete"]').trigger('click')
    await flushPromises()

    expect(mocks.deleteResume).toHaveBeenCalledWith(21)
    expect(router.currentRoute.value.name).toBe('resumes')
  })
})
