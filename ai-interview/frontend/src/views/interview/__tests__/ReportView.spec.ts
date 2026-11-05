import { flushPromises, mount, type VueWrapper } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { createMemoryHistory, createRouter, type Router } from 'vue-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import type { InterviewDetailVO } from '@/types/interview'
import type { ReportVO } from '@/types/report'
import ReportView from '@/views/interview/ReportView.vue'

const mocks = vi.hoisted(() => ({
  getInterview: vi.fn(),
  getReport: vi.fn(),
  getMessages: vi.fn(),
  finishInterview: vi.fn(),
  getRecommendations: vi.fn(),
  getPositionSkills: vi.fn(),
}))

vi.mock('@/api/interview', () => ({
  getInterview: mocks.getInterview,
  getReport: mocks.getReport,
  getMessages: mocks.getMessages,
  finishInterview: mocks.finishInterview,
}))

vi.mock('@/api/growth', () => ({
  getRecommendations: mocks.getRecommendations,
}))

vi.mock('@/api/position', () => ({
  getPositionSkills: mocks.getPositionSkills,
}))

vi.mock('echarts/core', () => ({
  init: () => ({ setOption: vi.fn(), resize: vi.fn(), dispose: vi.fn() }),
}))

vi.mock('@/utils/echarts', () => ({
  ensureEcharts: vi.fn(),
}))

const wrappers: VueWrapper[] = []

function detail(overrides: Partial<InterviewDetailVO> = {}): InterviewDetailVO {
  return {
    id: 7,
    userId: 2,
    positionId: 1,
    positionName: 'Java 后端开发',
    mode: 'TEXT',
    difficulty: 3,
    plannedRounds: 6,
    currentRound: 5,
    status: 'FINISHED',
    totalScore: 78,
    startedAt: '2026-11-05T08:00:00',
    finishedAt: '2026-11-05T08:20:00',
    personalized: true,
    resumeId: 21,
    resumeFileName: 'resume_demo.md',
    ...overrides,
  }
}

function report(overrides: Partial<ReportVO> = {}): ReportVO {
  return {
    reportId: 1,
    sessionId: 7,
    positionName: 'Java 后端开发',
    mode: 'TEXT',
    status: 'FINISHED',
    totalScore: 78,
    dimensionScores: {
      technical: 80,
      depth: 72,
      logic: 76,
      match: 82,
      communication: 74,
    },
    summary: '整体表现稳定，项目深度仍有提升空间。',
    strengths: ['表达清晰', '简历中的 Redis 经受住了追问验证（相关题目平均 86 分）'],
    weaknesses: ['深度不足', '简历中自述掌握 MySQL，但相关题目表现偏弱（52 分），建议重点巩固'],
    improvementPlan: ['补强 MySQL 索引与事务原理'],
    questionEvidence: [],
    createdAt: '2026-11-05T08:20:10',
    ...overrides,
  }
}

async function createTestRouter(): Promise<Router> {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      {
        path: '/interview/:id(\\d+)/report',
        name: 'interview-report',
        component: ReportView,
      },
      { path: '/interview/:id(\\d+)', name: 'interview-room', component: { template: '<div />' } },
      { path: '/interview/setup', name: 'interview-setup', component: { template: '<div />' } },
      { path: '/history', name: 'history', component: { template: '<div />' } },
      { path: '/growth', name: 'growth', component: { template: '<div />' } },
      { path: '/recommendations', name: 'recommendations', component: { template: '<div />' } },
    ],
  })
  await router.push('/interview/7/report')
  await router.isReady()
  return router
}

async function mountPage(
  detailOverrides: Partial<InterviewDetailVO> = {},
  reportOverrides: Partial<ReportVO> = {},
): Promise<VueWrapper> {
  setActivePinia(createPinia())
  mocks.getInterview.mockResolvedValue(detail(detailOverrides))
  mocks.getReport.mockResolvedValue(report(reportOverrides))

  const router = await createTestRouter()
  const wrapper = mount(
    { template: '<router-view />' },
    {
      global: { plugins: [router] },
      attachTo: document.body,
    },
  )
  wrappers.push(wrapper)
  await flushPromises()
  await flushPromises()
  return wrapper
}

beforeEach(() => {
  mocks.getInterview.mockReset()
  mocks.getReport.mockReset()
  mocks.getMessages.mockReset()
  mocks.finishInterview.mockReset()
  mocks.getRecommendations.mockReset()
  mocks.getPositionSkills.mockReset()

  mocks.getMessages.mockResolvedValue([])
  mocks.getRecommendations.mockResolvedValue([])
  mocks.getPositionSkills.mockResolvedValue([])
})

afterEach(() => {
  while (wrappers.length > 0) wrappers.pop()?.unmount()
  document.body.innerHTML = ''
})

describe('ReportView 简历对比卡', () => {
  it('个性化报告拆分对比条目，普通亮点/不足不再重复展示', async () => {
    const wrapper = await mountPage()

    expect(wrapper.get('[data-testid="report-personalized-tag"]').text()).toContain('个性化面试')
    expect(wrapper.get('[data-testid="report-resume-source"]').text()).toBe('来源：resume_demo.md')

    const card = wrapper.get('[data-testid="resume-comparison-card"]')
    expect(card.text()).toContain('简历中的 Redis 经受住了追问验证')
    expect(card.text()).toContain('简历中自述掌握 MySQL')

    const strengths = wrapper.get('[data-testid="report-strengths"]')
    expect(strengths.text()).toContain('表达清晰')
    expect(strengths.text()).not.toContain('简历中的 Redis')
    expect(strengths.text()).toContain('1')

    const weaknesses = wrapper.get('[data-testid="report-weaknesses"]')
    expect(weaknesses.text()).toContain('深度不足')
    expect(weaknesses.text()).not.toContain('简历中自述掌握')
  })

  it('个性化报告但无对比条目时展示空态卡', async () => {
    const wrapper = await mountPage({}, { strengths: [], weaknesses: [], improvementPlan: [] })

    expect(wrapper.get('[data-testid="resume-comparison-empty"]').text()).toContain(
      '本场未考察到可与简历技能对比的题目',
    )
    expect(wrapper.get('[data-testid="report-strengths"]').text()).toContain('暂无亮点记录')
  })

  it('普通报告不渲染对比卡与个性化标签，条目原样保留', async () => {
    const wrapper = await mountPage(
      { personalized: false, resumeId: null, resumeFileName: null },
      {
        strengths: ['表达清晰', '简历中的 Redis 经受住了追问验证（相关题目平均 86 分）'],
        weaknesses: ['深度不足'],
      },
    )

    expect(wrapper.find('[data-testid="report-personalized-tag"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="report-resume-source"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="resume-comparison-card"]').exists()).toBe(false)

    // 普通报告不做前缀拆分，保持基线渲染。
    const strengths = wrapper.get('[data-testid="report-strengths"]')
    expect(strengths.text()).toContain('简历中的 Redis 经受住了追问验证')
    expect(strengths.text()).toContain('表达清晰')
  })

  it('个性化但来源简历已删除时，标签保留且来源降级', async () => {
    const wrapper = await mountPage({ resumeFileName: null })
    expect(wrapper.get('[data-testid="report-personalized-tag"]').text()).toContain('个性化面试')
    expect(wrapper.get('[data-testid="report-resume-source"]').text()).toBe(
      '来源简历已删除或不可用',
    )
  })
})
