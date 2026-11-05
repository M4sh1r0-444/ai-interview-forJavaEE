import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'

import ResumeScorePanel from '@/components/resume/ResumeScorePanel.vue'
import type { ResumeAnalysisVO } from '@/types/resume'

function analysis(overrides: Partial<ResumeAnalysisVO> = {}): ResumeAnalysisVO {
  return {
    resumeId: 21,
    provider: 'mock',
    overallScore: 82,
    dimensionScores: {
      basic: 72,
      education: 78,
      skill: 88,
      project: 64,
      experience: 70,
      expression: 90,
    },
    strengths: ['项目描述有量化结果'],
    suggestions: [],
    summary: '整体结构清晰，技能与项目描述具体，建议补强项目深度。',
    createdAt: '2026-10-27T10:05:00',
    ...overrides,
  }
}

describe('ResumeScorePanel', () => {
  it('展示总分、Provider、总评与六维维度条', () => {
    const wrapper = mount(ResumeScorePanel, { props: { analysis: analysis() } })

    expect(wrapper.find('[data-testid="resume-score-panel"]').exists()).toBe(true)
    expect(wrapper.get('[data-testid="score-ring-value"]').text()).toBe('82')
    expect(wrapper.get('[data-testid="resume-provider"]').text()).toContain('mock')
    expect(wrapper.text()).toContain('整体结构清晰')
    expect(wrapper.text()).toContain('2026-10-27 10:05')

    for (const [key, value] of Object.entries({
      basic: '72',
      education: '78',
      skill: '88',
      project: '64',
      experience: '70',
      expression: '90',
    })) {
      expect(wrapper.get(`[data-testid="resume-dimension-${key}"]`).text()).toContain(value)
    }
    wrapper.unmount()
  })

  it('缺失维度显示“—”且不补 0 分', () => {
    const wrapper = mount(ResumeScorePanel, {
      props: {
        analysis: analysis({
          dimensionScores: { skill: 88, project: 64 },
          provider: null,
          summary: null,
        }),
      },
    })

    expect(wrapper.get('[data-testid="resume-dimension-basic"]').text()).toContain('—')
    expect(wrapper.get('[data-testid="resume-dimension-skill"]').text()).toContain('88')
    expect(wrapper.text()).toContain('缺失维度显示“—”')
    expect(wrapper.get('[data-testid="resume-provider"]').text()).toContain('未知来源')
    expect(wrapper.text()).toContain('暂无总评。')
    wrapper.unmount()
  })

  it('qwen 来源按真实大模型标注，其他来源原样展示', () => {
    const wrapper = mount(ResumeScorePanel, {
      props: { analysis: analysis({ provider: 'qwen' }) },
    })
    expect(wrapper.get('[data-testid="resume-provider"]').text()).toContain('qwen')
    expect(wrapper.get('[data-testid="resume-provider"]').text()).toContain('真实大模型')
    wrapper.unmount()

    const custom = mount(ResumeScorePanel, {
      props: { analysis: analysis({ provider: 'self-hosted' }) },
    })
    expect(custom.get('[data-testid="resume-provider"]').text()).toContain('self-hosted')
    custom.unmount()
  })
})
