import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'

import ResumeStatusTag from '@/components/resume/ResumeStatusTag.vue'

describe('ResumeStatusTag', () => {
  it('四种状态映射标签文案与语义色', () => {
    const cases = [
      { status: 'PENDING', label: '排队中', type: 'info' },
      { status: 'ANALYZING', label: '分析中', type: 'warning' },
      { status: 'ANALYZED', label: '已分析', type: 'success' },
      { status: 'FAILED', label: '失败', type: 'danger' },
    ] as const

    for (const item of cases) {
      const wrapper = mount(ResumeStatusTag, { props: { status: item.status } })
      expect(wrapper.text()).toContain(item.label)
      expect(wrapper.find('.el-tag').classes()).toContain(`el-tag--${item.type}`)
      wrapper.unmount()
    }
  })

  it('分析中显示脉冲圆点，失败态不显示', () => {
    const analyzing = mount(ResumeStatusTag, { props: { status: 'ANALYZING' } })
    expect(analyzing.find('.resume-status-tag__dot').classes()).toContain(
      'resume-status-tag__dot--pulse',
    )
    analyzing.unmount()

    const failed = mount(ResumeStatusTag, { props: { status: 'FAILED' } })
    expect(failed.find('.resume-status-tag__dot').classes()).not.toContain(
      'resume-status-tag__dot--pulse',
    )
    failed.unmount()
  })

  it('未知状态回退为普通标签并保留原文', () => {
    const wrapper = mount(ResumeStatusTag, { props: { status: 'CUSTOM' } })
    expect(wrapper.text()).toContain('CUSTOM')
    expect(wrapper.find('.el-tag').classes()).toContain('el-tag--info')
  })
})
