import { flushPromises, mount, type VueWrapper } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { ref } from 'vue'
import { createMemoryHistory, createRouter, type Router } from 'vue-router'
import { afterEach, describe, expect, it, vi } from 'vitest'

import { useInterviewStore } from '@/stores/interview'
import type { InterviewDetailVO } from '@/types/interview'
import RoomView from '@/views/interview/RoomView.vue'

const room = {
  wsState: ref('open'),
  wsAttempt: ref(0),
  countdownRemain: ref(600),
  answerDraft: ref(''),
  submitError: ref(''),
  actionError: ref(''),
  startFailed: ref(false),
  aiSlow: ref(false),
  disabledHint: ref(''),
  canAnswer: ref(true),
  bubbles: ref<unknown[]>([]),
  terminalTitle: ref(''),
  terminalDescription: ref(''),
  initialize: vi.fn(),
  retryLoad: vi.fn(),
  retryStart: vi.fn(),
  submitAnswer: vi.fn(),
  submitAudio: vi.fn(),
  finishRoom: vi.fn(),
  abortRoom: vi.fn(),
  leaveRoom: vi.fn(),
  reconnect: vi.fn(),
}

vi.mock('@/composables/useInterviewRoom', () => ({
  useInterviewRoom: () => room,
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
    currentRound: 0,
    status: 'WAITING_USER',
    personalized: true,
    resumeId: 21,
    resumeFileName: 'resume_demo.md',
    remainSeconds: 900,
    ...overrides,
  }
}

async function createTestRouter(): Promise<Router> {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/interview/:id(\\d+)', name: 'interview-room', component: RoomView },
      { path: '/interview/setup', name: 'interview-setup', component: { template: '<div />' } },
      { path: '/history', name: 'history', component: { template: '<div />' } },
      {
        path: '/interview/:id(\\d+)/report',
        name: 'interview-report',
        component: { template: '<div />' },
      },
    ],
  })
  await router.push('/interview/7')
  await router.isReady()
  return router
}

async function mountPage(overrides: Partial<InterviewDetailVO> = {}): Promise<VueWrapper> {
  setActivePinia(createPinia())
  const store = useInterviewStore()
  store.detail = detail(overrides)
  store.loaded = true
  store.loading = false

  const router = await createTestRouter()
  // 通过 <router-view> 挂载，保证 onBeforeRouteLeave 能拿到活动路由记录。
  const wrapper = mount(
    { template: '<router-view />' },
    {
      global: { plugins: [router] },
      attachTo: document.body,
    },
  )
  wrappers.push(wrapper)
  await flushPromises()
  return wrapper
}

afterEach(() => {
  while (wrappers.length > 0) wrappers.pop()?.unmount()
  document.body.innerHTML = ''
})

describe('RoomView 个性化来源标识', () => {
  it('个性化面试展示标签与来源文件名', async () => {
    const wrapper = await mountPage()
    expect(wrapper.get('[data-testid="room-personalized-tag"]').text()).toContain('个性化面试')
    expect(wrapper.get('[data-testid="room-resume-source"]').text()).toBe('来源：resume_demo.md')
  })

  it('来源简历被删除时降级为可读说明，仍保留个性化标签', async () => {
    const wrapper = await mountPage({ resumeFileName: null })
    expect(wrapper.get('[data-testid="room-personalized-tag"]').text()).toContain('个性化面试')
    expect(wrapper.get('[data-testid="room-resume-source"]').text()).toBe('来源简历已删除或不可用')
  })

  it('普通面试不渲染个性化标签或来源，原有头部信息保持不变', async () => {
    const wrapper = await mountPage({ personalized: false, resumeId: null, resumeFileName: null })
    expect(wrapper.find('[data-testid="room-personalized-tag"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="room-resume-source"]').exists()).toBe(false)
    expect(wrapper.text()).toContain('文字面试')
    expect(wrapper.text()).toContain('难度 3')
  })
})

describe('RoomView 终态恢复', () => {
  it('重新打开已中止的面试时不显示完成或继续作答', async () => {
    const wrapper = await mountPage({ status: 'ABORTED' })
    const progress = wrapper.get('[data-testid="round-progress"]')
    expect(wrapper.get('[data-testid="status-tag"]').text()).toContain('已中止')
    expect(progress.text()).toContain('已作答 0 题')
    expect(progress.text()).not.toContain('已完成')
    expect(wrapper.find('[data-testid="answer-input"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="timer-badge"]').exists()).toBe(false)
  })
})
