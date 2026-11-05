import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'

import ResumeSuggestionGroup from '@/components/resume/ResumeSuggestionGroup.vue'
import type { ResumeRiskLevel, ResumeSuggestionVO } from '@/types/resume'

function suggestion(
  riskLevel: ResumeRiskLevel,
  title: string,
  overrides: Partial<ResumeSuggestionVO> = {},
): ResumeSuggestionVO {
  return {
    riskLevel,
    dimension: 'skill',
    title,
    issue: `${title} 的问题描述`,
    suggestion: `${title} 的改进建议`,
    evidence: `${title} 的原文证据`,
    ...overrides,
  }
}

describe('ResumeSuggestionGroup', () => {
  it('按 HIGH→MEDIUM→LOW 分组，HIGH/MEDIUM 默认展开、LOW 收起', () => {
    const wrapper = mount(ResumeSuggestionGroup, {
      props: {
        suggestions: [
          suggestion('MEDIUM', 'M1'),
          suggestion('HIGH', 'H1'),
          suggestion('LOW', 'L1'),
          suggestion('MEDIUM', 'M2'),
          suggestion('HIGH', 'H2'),
        ],
      },
    })

    const items = wrapper.findAll('.el-collapse-item')
    expect(items).toHaveLength(3)
    expect(items[0].attributes('data-testid')).toBe('resume-risk-HIGH')
    expect(items[1].attributes('data-testid')).toBe('resume-risk-MEDIUM')
    expect(items[2].attributes('data-testid')).toBe('resume-risk-LOW')
    expect(items[0].classes()).toContain('is-active')
    expect(items[1].classes()).toContain('is-active')
    expect(items[2].classes()).not.toContain('is-active')

    expect(items[0].text()).toContain('高风险')
    expect(items[0].text()).toContain('2 条')
    expect(items[1].text()).toContain('中风险')
    expect(items[2].text()).toContain('低风险')
    wrapper.unmount()
  })

  it('每条建议完整展示标题、维度、问题、建议与证据句', () => {
    const wrapper = mount(ResumeSuggestionGroup, {
      props: {
        suggestions: [
          suggestion('HIGH', '技能罗列缺少分层', {
            dimension: 'skill',
            issue: '技能列表没有掌握程度',
            suggestion: '按熟练度分组并补充使用场景',
            evidence: '熟悉 Java、MySQL、Redis',
          }),
          suggestion('LOW', '项目缺少量化', {
            dimension: 'project',
            evidence: '   ',
          }),
        ],
      },
    })

    expect(wrapper.text()).toContain('技能罗列缺少分层')
    expect(wrapper.text()).toContain('技能匹配')
    expect(wrapper.text()).toContain('技能列表没有掌握程度')
    expect(wrapper.text()).toContain('按熟练度分组并补充使用场景')
    expect(wrapper.text()).toContain('熟悉 Java、MySQL、Redis')

    // LOW 组默认折叠，仍可在展开后看到证据兜底文案
    const lowGroup = wrapper.get('[data-testid="resume-risk-LOW"]')
    expect(lowGroup.text()).toContain('未提供原文证据')
    wrapper.unmount()
  })

  it('点击 LOW 组标题可展开', async () => {
    const wrapper = mount(ResumeSuggestionGroup, {
      props: {
        suggestions: [suggestion('LOW', 'L1')],
      },
    })

    const lowGroup = wrapper.get('[data-testid="resume-risk-LOW"]')
    expect(lowGroup.classes()).not.toContain('is-active')
    await lowGroup.find('.el-collapse-item__header').trigger('click')
    expect(wrapper.get('[data-testid="resume-risk-LOW"]').classes()).toContain('is-active')
    wrapper.unmount()
  })

  it('空数组显示空态而不是空白面板', () => {
    const wrapper = mount(ResumeSuggestionGroup, { props: { suggestions: [] } })

    expect(wrapper.get('[data-testid="resume-suggestions-empty"]').text()).toContain('暂无改进建议')
    expect(wrapper.findAll('.el-collapse-item')).toHaveLength(0)
    wrapper.unmount()
  })
})
