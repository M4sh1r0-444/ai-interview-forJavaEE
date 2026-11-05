import { flushPromises, mount, type VueWrapper } from '@vue/test-utils'
import { createMemoryHistory, createRouter, type Router } from 'vue-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import { BizError } from '@/api/http'
import type { PageResult } from '@/types/api'
import type { CreateInterviewPayload, InterviewDetailVO } from '@/types/interview'
import type { PositionVO, SkillVO } from '@/types/position'
import type { FocusSkillsVO, ResumeItemVO } from '@/types/resume'
import SetupView from '@/views/interview/SetupView.vue'

const mocks = vi.hoisted(() => ({
  createInterview: vi.fn(),
  listPositions: vi.fn(),
  getPosition: vi.fn(),
  getPositionSkills: vi.fn(),
  listResumes: vi.fn(),
  getFocusSkills: vi.fn(),
}))

vi.mock('@/api/interview', () => ({
  createInterview: mocks.createInterview,
}))

vi.mock('@/api/position', () => ({
  listPositions: mocks.listPositions,
  getPosition: mocks.getPosition,
  getPositionSkills: mocks.getPositionSkills,
}))

vi.mock('@/api/resume', () => ({
  listResumes: mocks.listResumes,
  getFocusSkills: mocks.getFocusSkills,
}))

const wrappers: VueWrapper[] = []

const position: PositionVO = {
  id: 1,
  code: 'JAVA',
  name: 'Java 后端开发',
  description: '负责后端服务开发',
  defaultRounds: 6,
  skillCount: 2,
}

const skills: SkillVO[] = [
  { skillCode: 'java', skillName: 'Java', weight: 0.6 },
  { skillCode: 'redis', skillName: 'Redis', weight: 0.4 },
]

function resumeItem(overrides: Partial<ResumeItemVO> = {}): ResumeItemVO {
  return {
    id: 21,
    fileName: 'resume_demo.md',
    fileType: 'MD',
    positionId: 1,
    positionName: 'Java 后端开发',
    status: 'ANALYZED',
    overallScore: 82,
    isActive: false,
    createdAt: '2026-10-27T10:00:00',
    ...overrides,
  }
}

function resumePage(records: ResumeItemVO[]): PageResult<ResumeItemVO> {
  return { records, total: records.length, size: 50, current: 1, pages: 1 }
}

function focusSkills(overrides: Partial<FocusSkillsVO> = {}): FocusSkillsVO {
  return {
    resumeId: 22,
    positionId: 1,
    positionName: 'Java 后端开发',
    matched: [{ skillCode: 'java', skillName: 'Java', weight: 0.6, matchedTerms: ['Java', 'JVM'] }],
    gaps: [{ skillCode: 'redis', skillName: 'Redis' }],
    hitRatio: 0.6,
    ...overrides,
  }
}

function createdInterview(): InterviewDetailVO {
  return {
    id: 99,
    userId: 2,
    positionId: 1,
    positionName: 'Java 后端开发',
    mode: 'TEXT',
    difficulty: 3,
    plannedRounds: 6,
    currentRound: 0,
    status: 'CREATED',
    personalized: true,
    resumeId: 22,
    resumeFileName: 'resume-active.md',
  }
}

async function createTestRouter(): Promise<Router> {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/interview/setup', name: 'interview-setup', component: SetupView },
      {
        path: '/interview/:id(\\d+)',
        name: 'interview-room',
        component: { template: '<div />' },
      },
      { path: '/resumes', name: 'resumes', component: { template: '<div />' } },
      { path: '/home', name: 'home', component: { template: '<div />' } },
    ],
  })
  await router.push('/interview/setup?positionId=1')
  await router.isReady()
  return router
}

async function mountPage(): Promise<{ wrapper: VueWrapper; router: Router }> {
  const router = await createTestRouter()
  const wrapper = mount(SetupView, {
    global: { plugins: [router] },
    attachTo: document.body,
  })
  wrappers.push(wrapper)
  await flushPromises()
  return { wrapper, router }
}

async function togglePersonalized(wrapper: VueWrapper, enabled: boolean): Promise<void> {
  const switchWrapper = wrapper.findComponent({ name: 'ElSwitch' })
  expect(switchWrapper.exists()).toBe(true)
  await switchWrapper.vm.$emit('update:modelValue', enabled)
  await switchWrapper.vm.$emit('change', enabled)
  await flushPromises()
}

async function submit(wrapper: VueWrapper): Promise<void> {
  await wrapper.get('[data-testid="setup-submit"]').trigger('click')
  await flushPromises()
}

beforeEach(() => {
  mocks.createInterview.mockReset()
  mocks.listPositions.mockReset()
  mocks.getPosition.mockReset()
  mocks.getPositionSkills.mockReset()
  mocks.listResumes.mockReset()
  mocks.getFocusSkills.mockReset()

  mocks.listPositions.mockResolvedValue([position])
  mocks.getPosition.mockResolvedValue(position)
  mocks.getPositionSkills.mockResolvedValue(skills)
  mocks.listResumes.mockResolvedValue(resumePage([resumeItem()]))
  mocks.getFocusSkills.mockResolvedValue(focusSkills())
  mocks.createInterview.mockResolvedValue(createdInterview())
})

afterEach(() => {
  while (wrappers.length > 0) wrappers.pop()?.unmount()
  document.body.innerHTML = ''
})

describe('SetupView 个性化面试', () => {
  it('关闭开关提交时 payload 不含 resumeId（普通面试基线）', async () => {
    const { wrapper } = await mountPage()
    expect(mocks.listResumes).not.toHaveBeenCalled()

    await submit(wrapper)

    expect(mocks.createInterview).toHaveBeenCalledTimes(1)
    const payload = mocks.createInterview.mock.calls[0]?.[0] as CreateInterviewPayload
    expect(payload).not.toHaveProperty('resumeId')
    expect(payload).toMatchObject({
      positionId: 1,
      mode: 'TEXT',
      difficulty: 3,
      rounds: 6,
      durationMinutes: 15,
    })
  })

  it('开启后只列出 ANALYZED、优先选中默认简历，并展示 focus-skills 预览', async () => {
    mocks.listResumes.mockResolvedValue(
      resumePage([
        resumeItem({ id: 21, fileName: 'resume-normal.md', isActive: false, overallScore: 78 }),
        resumeItem({ id: 22, fileName: 'resume-active.md', isActive: true, overallScore: 90 }),
        resumeItem({ id: 23, fileName: 'resume-analyzing.md', status: 'ANALYZING' }),
        resumeItem({ id: 24, fileName: 'resume-failed.md', status: 'FAILED' }),
      ]),
    )
    mocks.getFocusSkills.mockResolvedValue(focusSkills())

    const { wrapper } = await mountPage()
    await togglePersonalized(wrapper, true)

    expect(mocks.listResumes).toHaveBeenCalledWith(
      expect.objectContaining({ page: 1, size: 50, signal: expect.any(AbortSignal) }),
    )
    // 简历下拉只渲染两份 ANALYZED；默认简历（id=22）被自动选中。
    const resumeSelect = wrapper
      .findAllComponents({ name: 'ElSelect' })
      .find((item) => item.props('modelValue') === 22)
    expect(resumeSelect).toBeTruthy()
    expect(resumeSelect?.findAllComponents({ name: 'ElOption' })).toHaveLength(2)
    expect(wrapper.text()).toContain('resume-active.md')

    expect(mocks.getFocusSkills).toHaveBeenCalledWith(22, 1, expect.any(AbortSignal))
    const focusPanel = wrapper.get('[data-testid="setup-focus-preview"]')
    expect(focusPanel.text()).toContain('命中率 60.0%')
    expect(focusPanel.text()).toContain('Java')
    expect(focusPanel.text()).toContain('Redis')
    expect(focusPanel.text()).toContain('简历未体现')

    await submit(wrapper)
    const payload = mocks.createInterview.mock.calls[0]?.[0] as CreateInterviewPayload
    expect(payload.resumeId).toBe(22)
  })

  it('切换简历会作废旧 focus-skills 请求并重新计算', async () => {
    mocks.listResumes.mockResolvedValue(
      resumePage([
        resumeItem({ id: 21, fileName: 'resume-normal.md', isActive: false }),
        resumeItem({ id: 22, fileName: 'resume-active.md', isActive: true }),
      ]),
    )
    const { wrapper } = await mountPage()
    await togglePersonalized(wrapper, true)

    expect(mocks.getFocusSkills).toHaveBeenCalledTimes(1)
    const firstSignal = mocks.getFocusSkills.mock.calls[0]?.[2] as AbortSignal

    const resumeSelect = wrapper
      .findAllComponents({ name: 'ElSelect' })
      .find((item) => item.props('modelValue') === 22)
    expect(resumeSelect).toBeTruthy()
    await resumeSelect?.vm.$emit('update:modelValue', 21)
    await resumeSelect?.vm.$emit('change', 21)
    await flushPromises()

    expect(firstSignal.aborted).toBe(true)
    expect(mocks.getFocusSkills).toHaveBeenLastCalledWith(21, 1, expect.any(AbortSignal))
  })

  it('无 ANALYZED 简历时禁用提交并给出上传入口', async () => {
    mocks.listResumes.mockResolvedValue(
      resumePage([
        resumeItem({ id: 23, fileName: 'resume-analyzing.md', status: 'ANALYZING' }),
        resumeItem({ id: 24, fileName: 'resume-failed.md', status: 'FAILED' }),
      ]),
    )
    const { wrapper } = await mountPage()
    await togglePersonalized(wrapper, true)

    const empty = wrapper.get('[data-testid="setup-resume-empty"]')
    expect(empty.text()).toContain('还没有可用的已分析简历')
    expect(empty.text()).toContain('另有 2 份简历正在分析或分析失败')
    expect(empty.text()).toContain('去上传简历')

    const submitButton = wrapper.get('[data-testid="setup-submit"]')
    expect(submitButton.attributes('disabled')).toBeDefined()
    await submitButton.trigger('click')
    await flushPromises()
    expect(mocks.createInterview).not.toHaveBeenCalled()
  })

  it('预览失败只做内联提示，不阻塞创建', async () => {
    mocks.getFocusSkills.mockRejectedValue(new BizError(-1, '网络异常'))

    const { wrapper } = await mountPage()
    await togglePersonalized(wrapper, true)

    expect(wrapper.get('[data-testid="setup-focus-preview"]').text()).toContain(
      '预览暂不可用，不影响创建面试',
    )

    await submit(wrapper)
    expect(mocks.createInterview).toHaveBeenCalledTimes(1)
    const payload = mocks.createInterview.mock.calls[0]?.[0] as CreateInterviewPayload
    expect(payload.resumeId).toBe(21)
  })

  it('创建返回 10009 时就地提示并刷新简历列表', async () => {
    mocks.listResumes.mockResolvedValue(
      resumePage([
        resumeItem({ id: 21, fileName: 'resume-demo.md', isActive: true, status: 'ANALYZED' }),
      ]),
    )
    mocks.createInterview.mockRejectedValueOnce(
      new BizError(10009, '简历尚未完成分析，无法用于个性化面试'),
    )

    const { wrapper } = await mountPage()
    await togglePersonalized(wrapper, true)
    expect(mocks.listResumes).toHaveBeenCalledTimes(1)

    await submit(wrapper)

    expect(wrapper.text()).toContain('该简历尚未完成分析')
    expect(mocks.listResumes).toHaveBeenCalledTimes(2)
  })

  it('创建返回 40401 时清除失效简历并刷新列表', async () => {
    mocks.createInterview.mockRejectedValueOnce(new BizError(40401, '资源不存在或无权访问'))

    const { wrapper } = await mountPage()
    await togglePersonalized(wrapper, true)
    expect(mocks.listResumes).toHaveBeenCalledTimes(1)

    await submit(wrapper)

    expect(wrapper.text()).toContain('所选简历不存在或无权访问')
    expect(mocks.listResumes).toHaveBeenCalledTimes(2)
    expect(wrapper.find('[data-testid="setup-focus-preview"]').exists()).toBe(true)
  })
})
