import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'

import ScoreRing from '@/components/report/ScoreRing.vue'

describe('ScoreRing', () => {
  it('展示两位小数总分与等级，并按色带着色', () => {
    const wrapper = mount(ScoreRing, { props: { score: 64.46 } })
    expect(wrapper.get('[data-testid="score-ring-value"]').text()).toBe('64.46')
    expect(wrapper.text()).toContain('总分')
    expect(wrapper.text()).toContain('合格')
    expect(wrapper.classes()).toContain('score-ring--warning')
    expect(wrapper.attributes('aria-label')).toContain('64.46')
  })

  it('高分为绿色成功态', () => {
    const wrapper = mount(ScoreRing, { props: { score: 90 } })
    expect(wrapper.classes()).toContain('score-ring--success')
    expect(wrapper.text()).toContain('优秀')
  })

  it('空分数显示占位且不崩溃', () => {
    const wrapper = mount(ScoreRing, { props: { score: null } })
    expect(wrapper.get('[data-testid="score-ring-value"]').text()).toBe('—')
    expect(wrapper.text()).toContain('暂无评分')
    expect(wrapper.classes()).toContain('score-ring--danger')
  })

  it('precision=0 时按整数展示（简历总分），默认仍保留两位', () => {
    const resumeScore = mount(ScoreRing, { props: { score: 82, precision: 0 } })
    expect(resumeScore.get('[data-testid="score-ring-value"]').text()).toBe('82')
    expect(resumeScore.attributes('aria-label')).toContain('82 分')

    const reportScore = mount(ScoreRing, { props: { score: 82 } })
    expect(reportScore.get('[data-testid="score-ring-value"]').text()).toBe('82.00')
  })
})

it.each([
  [59.99, '待提升', 'danger'],
  [60, '合格', 'warning'],
  [74.99, '合格', 'warning'],
  [75, '良好', 'primary'],
  [84.99, '良好', 'primary'],
  [85, '优秀', 'success'],
] as const)('总分 %s 保留等级和评分边界', (score, label, tone) => {
  const wrapper = mount(ScoreRing, { props: { score } })
  expect(wrapper.classes()).toContain('score-ring--' + tone)
  expect(wrapper.attributes('aria-label')).toContain(score.toFixed(2) + ' 分，' + label)
})
