import { mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import ResumeRadarChart from '@/components/resume/ResumeRadarChart.vue'

const mocks = vi.hoisted(() => {
  const setOption = vi.fn()
  return {
    setOption,
    chart: { setOption, resize: vi.fn(), dispose: vi.fn() },
  }
})

vi.mock('echarts/core', () => ({
  init: () => mocks.chart,
}))

vi.mock('@/utils/echarts', () => ({
  ensureEcharts: vi.fn(),
}))

interface RadarOptionShape {
  radar: { indicator: Array<{ name: string; max: number }> }
  series: Array<{ data: Array<{ value: number[] }> }>
}

beforeEach(() => {
  mocks.setOption.mockClear()
})

describe('ResumeRadarChart', () => {
  it('按固定中文顺序绘制后端实际返回的六维', () => {
    const wrapper = mount(ResumeRadarChart, {
      props: {
        scores: {
          basic: 72,
          education: 78,
          skill: 88,
          project: 64,
          experience: 70,
          expression: 90,
        },
      },
    })

    expect(mocks.setOption).toHaveBeenCalled()
    const option = mocks.setOption.mock.calls.at(-1)?.[0] as RadarOptionShape
    expect(option.radar.indicator.map((item) => item.name)).toEqual([
      '基础信息',
      '教育背景',
      '技能匹配',
      '项目经历',
      '实践经验',
      '表达排版',
    ])
    expect(option.series[0].data[0].value).toEqual([72, 78, 88, 64, 70, 90])
    expect(wrapper.text()).toContain('缺失维度不补 0 分')
    wrapper.unmount()
  })

  it('缺失维度不补 0，只绘制已有维度', () => {
    const wrapper = mount(ResumeRadarChart, {
      props: {
        scores: { education: 80, project: 60, experience: 70 },
      },
    })

    const option = mocks.setOption.mock.calls.at(-1)?.[0] as RadarOptionShape
    expect(option.radar.indicator.map((item) => item.name)).toEqual([
      '教育背景',
      '项目经历',
      '实践经验',
    ])
    expect(option.series[0].data[0].value).toEqual([80, 60, 70])
    wrapper.unmount()
  })

  it('有效维度不足 3 个时不初始化图表并给出说明', () => {
    const wrapper = mount(ResumeRadarChart, {
      props: { scores: { basic: 72, skill: 88 } },
    })

    expect(mocks.setOption).not.toHaveBeenCalled()
    expect(wrapper.text()).toContain('有效维度不足 3 个')
    wrapper.unmount()
  })
})
