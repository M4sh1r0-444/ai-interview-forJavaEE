import { flushPromises, mount, type VueWrapper } from '@vue/test-utils'
import { ElMessageBox } from 'element-plus'
import { nextTick } from 'vue'
import { createMemoryHistory, createRouter, type Router } from 'vue-router'
import { afterEach, describe, expect, it, vi } from 'vitest'

import { BizError } from '@/api/http'
import PaginationBar from '@/components/common/PaginationBar.vue'
import ResumeCard from '@/components/resume/ResumeCard.vue'
import ResumeUploadPanel from '@/components/resume/ResumeUploadPanel.vue'
import ResumeListView from '@/views/resume/ResumeListView.vue'
import type { PageResult } from '@/types/api'
import type { ResumeItemVO } from '@/types/resume'

const mocks = vi.hoisted(() => ({
  listResumes: vi.fn(),
  uploadResume: vi.fn(),
  setActiveResume: vi.fn(),
  deleteResume: vi.fn(),
  reanalyzeResume: vi.fn(),
  listPositions: vi.fn(),
}))

vi.mock('@/api/resume', () => ({
  listResumes: mocks.listResumes,
  uploadResume: mocks.uploadResume,
  setActiveResume: mocks.setActiveResume,
  deleteResume: mocks.deleteResume,
  reanalyzeResume: mocks.reanalyzeResume,
}))

vi.mock('@/api/position', () => ({
  listPositions: mocks.listPositions,
}))

const wrappers: VueWrapper[] = []

function track<T extends VueWrapper>(wrapper: T): T {
  wrappers.push(wrapper)
  return wrapper
}

function pageResult(
  records: ResumeItemVO[],
  overrides: Partial<PageResult<ResumeItemVO>> = {},
): PageResult<ResumeItemVO> {
  return {
    records,
    total: records.length,
    size: 10,
    current: 1,
    pages: 1,
    ...overrides,
  }
}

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

async function createTestRouter(path: string): Promise<Router> {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/resumes', name: 'resumes', component: ResumeListView },
      {
        path: '/resumes/:id(\\d+)',
        name: 'resume-detail',
        component: { template: '<div />' },
      },
      { path: '/home', name: 'home', component: { template: '<div />' } },
    ],
  })
  await router.push(path)
  await router.isReady()
  return router
}

function mountPage(router: Router): VueWrapper {
  return track(
    mount(ResumeListView, {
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

describe('ResumeListView', () => {
  it('分页与 URL 同步，非法 page/size 回退并回写', async () => {
    mocks.listPositions.mockResolvedValue([])
    mocks.listResumes.mockImplementation(({ page, size }: { page: number; size: number }) =>
      Promise.resolve(pageResult([resumeItem()], { total: 25, pages: 3, current: page, size })),
    )

    const router = await createTestRouter('/resumes?page=2&size=20')
    const wrapper = mountPage(router)
    await flushPromises()
    expect(mocks.listResumes).toHaveBeenLastCalledWith({ page: 2, size: 20 })
    expect(wrapper.find('[data-testid="resume-page"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="resume-upload"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="resume-list"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="resume-card"]').exists()).toBe(true)

    const pagination = wrapper.findComponent(PaginationBar)
    pagination.vm.$emit('update:page', 3)
    await flushPromises()
    await nextTick()
    expect(mocks.listResumes).toHaveBeenLastCalledWith({ page: 3, size: 20 })
    expect(router.currentRoute.value.query.page).toBe('3')

    pagination.vm.$emit('update:size', 50)
    await flushPromises()
    await nextTick()
    expect(mocks.listResumes).toHaveBeenLastCalledWith({ page: 1, size: 50 })
    expect(router.currentRoute.value.query).toMatchObject({ page: '1', size: '50' })

    await router.replace('/resumes?page=abc&size=15')
    await flushPromises()
    await nextTick()
    await flushPromises()
    expect(mocks.listResumes).toHaveBeenLastCalledWith({ page: 1, size: 10 })
    expect(router.currentRoute.value.query).toMatchObject({ page: '1', size: '10' })
  })

  it('上传返回 FAILED 时展示失败提示而非成功/分析中，并刷新列表', async () => {
    const failed = resumeItem({
      id: 31,
      fileName: 'resume_short.txt',
      fileType: 'TXT',
      status: 'FAILED',
      overallScore: null,
    })
    mocks.listPositions.mockResolvedValue([])
    mocks.listResumes
      .mockResolvedValueOnce(pageResult([]))
      .mockResolvedValue(pageResult([failed], { total: 1 }))
    mocks.uploadResume.mockResolvedValue({
      id: 31,
      fileName: 'resume_short.txt',
      fileType: 'TXT',
      fileSize: 128,
      status: 'FAILED',
      failReason: '[PARSE] 抽取文本过短（少于 200 字）',
    })

    const router = await createTestRouter('/resumes')
    const wrapper = mountPage(router)
    await flushPromises()

    wrapper
      .findComponent(ResumeUploadPanel)
      .vm.$emit('submit', new File(['short'], 'resume_short.txt'))
    await flushPromises()

    expect(mocks.uploadResume).toHaveBeenCalledTimes(1)
    expect(mocks.uploadResume).toHaveBeenCalledWith(
      expect.any(File),
      undefined,
      expect.any(Function),
    )
    const notice = wrapper.get('[data-testid="resume-upload-notice"]')
    expect(notice.text()).toContain('文件已收到，但解析失败')
    expect(notice.text()).toContain('抽取文本过短')
    expect(wrapper.text()).not.toContain('简历已上传，正在分析')
    expect(mocks.listResumes).toHaveBeenCalledTimes(2)
    expect(router.currentRoute.value.name).toBe('resumes')
  })

  it('上传配额 10010 就地提示，并提供去清理旧简历入口', async () => {
    mocks.listPositions.mockResolvedValue([])
    mocks.listResumes.mockResolvedValue(pageResult([]))
    mocks.uploadResume.mockRejectedValue(new BizError(10010, '简历数量/频次超出限额'))
    const scrollSpy = vi.spyOn(Element.prototype, 'scrollIntoView')

    const router = await createTestRouter('/resumes')
    const wrapper = mountPage(router)
    await flushPromises()

    wrapper.findComponent(ResumeUploadPanel).vm.$emit('submit', new File(['x'], 'resume.md'))
    await flushPromises()

    const alert = wrapper.get('[data-testid="resume-quota-error"]')
    expect(alert.text()).toContain('简历数量/频次超出限额')
    expect(alert.text()).toContain('去清理旧简历')

    await wrapper.get('[data-testid="resume-quota-action"]').trigger('click')
    expect(scrollSpy).toHaveBeenCalled()
  })

  it('列表页存在分析中项时每 2s 轮询，终态后停止', async () => {
    mocks.listPositions.mockResolvedValue([])
    mocks.listResumes
      .mockResolvedValueOnce(pageResult([resumeItem({ status: 'ANALYZING', overallScore: null })]))
      .mockResolvedValueOnce(pageResult([resumeItem({ status: 'ANALYZED', overallScore: 82 })]))

    const router = await createTestRouter('/resumes')
    vi.useFakeTimers()
    const wrapper = mountPage(router)
    await vi.advanceTimersByTimeAsync(0)
    expect(mocks.listResumes).toHaveBeenCalledTimes(1)
    expect(wrapper.text()).toContain('分析中')

    await vi.advanceTimersByTimeAsync(2000)
    expect(mocks.listResumes).toHaveBeenCalledTimes(2)
    expect(wrapper.text()).toContain('已分析')
    expect(wrapper.text()).not.toContain('正在分析，列表会自动刷新')

    await vi.advanceTimersByTimeAsync(5000)
    expect(mocks.listResumes).toHaveBeenCalledTimes(2)
  })

  it('删除当前页最后一条时回退上一页并同步 URL', async () => {
    mocks.listPositions.mockResolvedValue([])
    mocks.listResumes
      .mockResolvedValueOnce(
        pageResult([resumeItem({ id: 41 })], { total: 11, pages: 2, current: 2 }),
      )
      .mockResolvedValueOnce(
        pageResult([resumeItem({ id: 40 })], { total: 10, pages: 1, current: 1 }),
      )
    mocks.deleteResume.mockResolvedValue({ id: 41, deleted: true })
    vi.spyOn(ElMessageBox, 'confirm').mockResolvedValue('confirm' as never)

    const router = await createTestRouter('/resumes?page=2&size=10')
    const wrapper = mountPage(router)
    await flushPromises()

    wrapper.findComponent(ResumeCard).vm.$emit('delete')
    await flushPromises()
    await nextTick()

    expect(mocks.deleteResume).toHaveBeenCalledWith(41)
    expect(mocks.listResumes).toHaveBeenLastCalledWith({ page: 1, size: 10 })
    expect(router.currentRoute.value.query.page).toBe('1')
  })

  it('详情页失败态携带 focus=upload 进入时聚焦上传区并清理参数', async () => {
    mocks.listPositions.mockResolvedValue([])
    mocks.listResumes.mockResolvedValue(pageResult([]))
    const scrollSpy = vi.spyOn(Element.prototype, 'scrollIntoView')
    const focusSpy = vi.spyOn(HTMLElement.prototype, 'focus')

    const router = await createTestRouter('/resumes?focus=upload')
    mountPage(router)
    await flushPromises()
    await nextTick()
    await nextTick()

    expect(scrollSpy).toHaveBeenCalled()
    expect(focusSpy).toHaveBeenCalled()
    expect(router.currentRoute.value.query.focus).toBeUndefined()
  })
})
