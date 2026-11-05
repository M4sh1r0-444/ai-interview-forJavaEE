import { mount, type VueWrapper } from '@vue/test-utils'
import { afterEach, describe, expect, it } from 'vitest'

import ResumeComparisonCard from '@/components/report/ResumeComparisonCard.vue'

const wrappers: VueWrapper[] = []

function mountCard(props: Record<string, unknown> = {}): VueWrapper {
  const wrapper = mount(ResumeComparisonCard, {
    props: {
      personalized: true,
      resumeFileName: 'resume_demo.md',
      strengths: [],
      weaknesses: [],
      ...props,
    },
  })
  wrappers.push(wrapper)
  return wrapper
}

afterEach(() => {
  while (wrappers.length > 0) wrappers.pop()?.unmount()
})

describe('ResumeComparisonCard', () => {
  it('普通面试（personalized=false）不渲染对比卡', () => {
    const wrapper = mountCard({ personalized: false })
    expect(wrapper.find('[data-testid="resume-comparison-card"]').exists()).toBe(false)
  })

  it('按固定前缀拆分强/弱条目，普通条目留在原卡片', () => {
    const wrapper = mountCard({
      strengths: ['表达清晰', '简历中的 Redis 经受住了追问验证（相关题目平均 86 分）'],
      weaknesses: ['简历中自述掌握 MySQL，但相关题目表现偏弱（52 分），建议重点巩固', '深度不足'],
    })

    const strength = wrapper.get('[data-testid="resume-comparison-strength"]')
    expect(strength.text()).toContain('简历中的 Redis 经受住了追问验证')
    expect(strength.text()).not.toContain('表达清晰')

    const weakness = wrapper.get('[data-testid="resume-comparison-weakness"]')
    expect(weakness.text()).toContain('简历中自述掌握 MySQL')
    expect(weakness.text()).not.toContain('深度不足')

    expect(wrapper.get('[data-testid="resume-comparison-source"]').text()).toBe(
      '来源：resume_demo.md',
    )
  })

  it('来源简历缺失时降级展示，不报错', () => {
    const wrapper = mountCard({
      resumeFileName: null,
      strengths: ['简历中的 Java 经受住了追问验证（相关题目平均 91 分）'],
    })
    expect(wrapper.get('[data-testid="resume-comparison-source"]').text()).toBe(
      '来源简历已删除或不可用',
    )
  })

  it('两类对比条目都为空时展示稳定空态', () => {
    const wrapper = mountCard({ strengths: [], weaknesses: [] })
    expect(wrapper.get('[data-testid="resume-comparison-empty"]').text()).toContain(
      '本场未考察到可与简历技能对比的题目',
    )
    expect(wrapper.find('[data-testid="resume-comparison-strength"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="resume-comparison-weakness"]').exists()).toBe(false)
  })

  it('仅弱项有对比条目时仍展示两列，强项列给空文案', () => {
    const wrapper = mountCard({
      weaknesses: ['简历中自述掌握 Redis，但相关题目表现偏弱（48 分），建议重点巩固'],
    })
    expect(wrapper.get('[data-testid="resume-comparison-strength"]').text()).toContain(
      '暂无验证通过的简历技能',
    )
    expect(wrapper.get('[data-testid="resume-comparison-weakness"]').text()).toContain(
      '简历中自述掌握 Redis',
    )
  })
})
