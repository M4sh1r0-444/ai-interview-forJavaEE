import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'

import ResumeAnalysisProgress from '@/components/resume/ResumeAnalysisProgress.vue'

describe('ResumeAnalysisProgress', () => {
  it('展示分析中文案、已等待秒数与状态徽标', () => {
    const wrapper = mount(ResumeAnalysisProgress, {
      props: { status: 'ANALYZING', elapsedMs: 12_400 },
    })

    expect(wrapper.find('[data-testid="resume-analysis-progress"]').exists()).toBe(true)
    expect(wrapper.text()).toContain('正在解析并分析简历')
    expect(wrapper.text()).toContain('已等待')
    expect(wrapper.text()).toContain('12')
    expect(wrapper.text()).toContain('分析中')
    expect(wrapper.text()).toContain('每 2 秒自动刷新')
    wrapper.unmount()
  })

  it('PENDING 显示排队文案，60s 超时显示稍后刷新提示', () => {
    const pending = mount(ResumeAnalysisProgress, {
      props: { status: 'PENDING', elapsedMs: 0 },
    })
    expect(pending.text()).toContain('已排队，等待开始分析')
    expect(pending.text()).toContain('排队中')
    pending.unmount()

    const timeout = mount(ResumeAnalysisProgress, {
      props: { status: 'ANALYZING', elapsedMs: 60_000, timeout: true },
    })
    expect(timeout.text()).toContain('已超过 60 秒仍未完成')
    expect(timeout.text()).toContain('可稍后刷新')
    timeout.unmount()
  })

  it('刷新与返回按钮派发对应事件', async () => {
    const wrapper = mount(ResumeAnalysisProgress, {
      props: { status: 'ANALYZING', elapsedMs: 2000 },
    })

    const buttons = wrapper.findAll('.el-button')
    await buttons[0].trigger('click')
    await buttons[1].trigger('click')

    expect(wrapper.emitted('refresh')).toHaveLength(1)
    expect(wrapper.emitted('back')).toHaveLength(1)
    wrapper.unmount()
  })
})
