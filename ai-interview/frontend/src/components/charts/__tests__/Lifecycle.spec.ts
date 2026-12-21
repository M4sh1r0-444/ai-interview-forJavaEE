import { mount } from '@vue/test-utils'
import { afterEach, describe, expect, it, vi } from 'vitest'

import GrowthLineChart from '@/components/charts/GrowthLineChart.vue'
import { buildGrowthSeries } from '@/utils/growth'

const mocks = vi.hoisted(() => ({
  init: vi.fn(),
  chart: { setOption: vi.fn(), resize: vi.fn(), dispose: vi.fn() },
}))
vi.mock('echarts/core', () => ({ init: mocks.init }))
vi.mock('@/utils/echarts', () => ({ ensureEcharts: vi.fn() }))

const series = buildGrowthSeries([
  {
    skillCode: 'SQL',
    skillName: '数据库',
    current: 82,
    records: [{ evaluatedAt: '2026-12-01T09:30:00', score: 82 }],
  },
])

afterEach(() => {
  vi.unstubAllGlobals()
  vi.clearAllMocks()
})

describe('图表生命周期', () => {
  it('空态不初始化，显示、隐藏和再次显示复用实例，卸载取消排队的 resize', async () => {
    mocks.init.mockReturnValue(mocks.chart)
    const disconnect = vi.fn()
    let notify!: () => void
    vi.stubGlobal(
      'ResizeObserver',
      class {
        constructor(callback: () => void) {
          notify = callback
        }
        observe() {}
        disconnect = disconnect
      },
    )
    let draw!: FrameRequestCallback
    vi.stubGlobal('requestAnimationFrame', (fn: FrameRequestCallback) => {
      draw = fn
      return 17
    })
    const cancel = vi.fn()
    vi.stubGlobal('cancelAnimationFrame', cancel)
    const wrapper = mount(GrowthLineChart)
    expect(mocks.init).not.toHaveBeenCalled()
    await wrapper.setProps({ series })
    await wrapper.setProps({ series: [] })
    expect(wrapper.text()).toContain('还没有成长记录')
    await wrapper.setProps({ series })
    expect(mocks.init).toHaveBeenCalledTimes(1)
    expect(mocks.chart.setOption).toHaveBeenCalledTimes(2)
    notify()
    window.dispatchEvent(new Event('resize'))
    draw(16)
    expect(mocks.chart.resize).toHaveBeenCalledTimes(1)
    notify()
    wrapper.unmount()
    expect(cancel).toHaveBeenCalledWith(17)
    expect(disconnect).toHaveBeenCalledOnce()
    expect(mocks.chart.dispose).toHaveBeenCalledOnce()
    draw(32)
    expect(mocks.chart.resize).toHaveBeenCalledTimes(1)
  })

  it('挂载前暂存的配置遵守减少动态效果，偏好变更后同步并解绑', () => {
    const motion = Object.assign(new EventTarget(), { matches: true })
    vi.stubGlobal('matchMedia', () => motion)
    mocks.init.mockReturnValue(mocks.chart)
    const wrapper = mount(GrowthLineChart, { props: { series } })
    expect(mocks.chart.setOption).toHaveBeenCalledWith(
      expect.objectContaining({ animation: false }),
      { notMerge: true },
    )
    motion.matches = false
    motion.dispatchEvent(new Event('change'))
    expect(mocks.chart.setOption).toHaveBeenLastCalledWith({ animation: true })
    wrapper.unmount()
    motion.dispatchEvent(new Event('change'))
    expect(mocks.chart.setOption).toHaveBeenCalledTimes(2)
  })

  it('初始化失败后保留可读提示，不打断页面', async () => {
    const warn = vi.spyOn(console, 'warn').mockImplementation(() => {})
    mocks.init.mockImplementationOnce(() => {
      throw new Error('Canvas unavailable')
    })
    const wrapper = mount(GrowthLineChart, { props: { series } })
    await wrapper.vm.$nextTick()
    expect(wrapper.get('[role="status"]').text()).toContain('图表暂时无法显示')
    expect(warn).toHaveBeenCalledOnce()
    wrapper.unmount()
  })
})
