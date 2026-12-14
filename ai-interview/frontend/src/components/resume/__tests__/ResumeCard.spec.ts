import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'

import ResumeCard from '@/components/resume/ResumeCard.vue'
import type { ResumeItemVO } from '@/types/resume'

const analyzed: ResumeItemVO = {
  id: 11,
  fileName: 'resume_demo.md',
  fileType: 'MD',
  positionId: 2,
  positionName: '前端开发工程师',
  status: 'ANALYZED',
  overallScore: 86,
  isActive: true,
  createdAt: '2026-10-27T10:00:00',
}

const analyzing: ResumeItemVO = {
  id: 12,
  fileName: 'resume_analyzing.pdf',
  fileType: 'PDF',
  status: 'ANALYZING',
  isActive: false,
  createdAt: '2026-10-27T11:00:00',
}

const failed: ResumeItemVO = {
  id: 13,
  fileName: 'resume_short.txt',
  fileType: 'TXT',
  status: 'FAILED',
  isActive: false,
  createdAt: '2026-10-27T12:00:00',
}

describe('ResumeCard', () => {
  it('已分析卡片展示分数、默认标记、岗位与操作按钮', () => {
    const wrapper = mount(ResumeCard, { props: { resume: analyzed } })
    expect(wrapper.text()).toContain('resume_demo.md')
    expect(wrapper.get('[data-testid="resume-status"]').text()).toContain('已分析')
    expect(wrapper.get('[data-testid="resume-score"]').text()).toContain('86')
    expect(wrapper.get('[data-testid="resume-active"]').text()).toContain('默认')
    expect(wrapper.text()).toContain('前端开发工程师')
    expect(wrapper.get('[data-testid="resume-action-active"]').text()).toContain('当前默认')
    expect(wrapper.get('[data-testid="resume-action-active"]').attributes('disabled')).toBeDefined()
    expect(wrapper.find('[data-testid="resume-action-reanalyze"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="resume-action-delete"]').exists()).toBe(true)
    wrapper.unmount()
  })

  it('已分析非默认卡片可设默认并派发对应事件', async () => {
    const wrapper = mount(ResumeCard, {
      props: { resume: { ...analyzed, isActive: false } },
    })
    expect(wrapper.find('[data-testid="resume-active"]').exists()).toBe(false)
    await wrapper.get('[data-testid="resume-action-active"]').trigger('click')
    await wrapper.get('[data-testid="resume-action-reanalyze"]').trigger('click')
    await wrapper.get('[data-testid="resume-action-detail"]').trigger('click')
    await wrapper.get('[data-testid="resume-action-delete"]').trigger('click')

    expect(wrapper.emitted('active')).toHaveLength(1)
    expect(wrapper.emitted('reanalyze')).toHaveLength(1)
    expect(wrapper.emitted('detail')).toHaveLength(1)
    expect(wrapper.emitted('delete')).toHaveLength(1)
    wrapper.unmount()
  })

  it('排队时不提前显示正在分析或历史分数', () => {
    const wrapper = mount(ResumeCard, {
      props: { resume: { ...analyzing, status: 'PENDING', overallScore: 85 } },
    })
    expect(wrapper.text()).toContain('排队中')
    expect(wrapper.text()).not.toContain('正在分析')
    expect(wrapper.find('[data-testid="resume-score"]').exists()).toBe(false)
    wrapper.unmount()
  })

  it('分析中卡片展示进度、不展示分数与设默认/重分析', () => {
    const wrapper = mount(ResumeCard, { props: { resume: analyzing } })
    expect(wrapper.get('[data-testid="resume-status"]').text()).toContain('分析中')
    expect(wrapper.text()).toContain('正在分析，列表会自动刷新')
    expect(wrapper.find('[data-testid="resume-score"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="resume-action-active"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="resume-action-reanalyze"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="resume-action-reupload"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="resume-action-delete"]').exists()).toBe(true)
    expect(wrapper.text()).toContain('通用分析')
    wrapper.unmount()
  })

  it('失败卡片提示失败原因入口并提供重新上传/重新分析', async () => {
    const wrapper = mount(ResumeCard, { props: { resume: failed } })
    expect(wrapper.get('[data-testid="resume-status"]').text()).toContain('失败')
    expect(wrapper.text()).toContain('解析或分析失败')
    expect(wrapper.find('[data-testid="resume-score"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="resume-action-active"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="resume-action-reupload"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="resume-action-reanalyze"]').exists()).toBe(true)

    await wrapper.get('[data-testid="resume-action-reupload"]').trigger('click')
    expect(wrapper.emitted('reupload')).toHaveLength(1)
    wrapper.unmount()
  })

  it('操作进行中禁用其它操作并按动作显示 loading', () => {
    const wrapper = mount(ResumeCard, {
      props: { resume: { ...analyzed, isActive: false }, pendingAction: 'delete' },
    })
    expect(wrapper.get('[data-testid="resume-action-delete"]').classes()).toContain('is-loading')
    expect(wrapper.get('[data-testid="resume-action-detail"]').attributes('disabled')).toBeDefined()
    wrapper.unmount()
  })

  it('其它卡片操作进行中时本卡片整体禁用', () => {
    const wrapper = mount(ResumeCard, {
      props: { resume: { ...analyzed, isActive: false }, disabled: true },
    })
    expect(wrapper.get('[data-testid="resume-action-delete"]').attributes('disabled')).toBeDefined()
    expect(wrapper.get('[data-testid="resume-action-active"]').attributes('disabled')).toBeDefined()
    wrapper.unmount()
  })
})
