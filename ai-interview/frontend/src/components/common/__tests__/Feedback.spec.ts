import { flushPromises, mount } from '@vue/test-utils'
import { ElMessage } from 'element-plus'
import { h } from 'vue'
import { describe, expect, it, vi } from 'vitest'

import AppErrorBoundary from '@/components/common/AppErrorBoundary.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import ErrorState from '@/components/common/ErrorState.vue'
import GlassPanel from '@/components/common/GlassPanel.vue'
import LoadingSkeleton from '@/components/common/LoadingSkeleton.vue'

describe('公共面板与反馈', () => {
  it('切换材质和内边距时保留插槽表单内容和焦点', async () => {
    const panel = mount(GlassPanel, {
      attachTo: document.body,
      slots: { default: '<input aria-label="回答" />' },
    })
    const input = panel.get('input')
    try {
      input.element.focus()
      await input.setValue('未提交的回答')
      for (const tone of ['brand', 'subtle', 'strong', 'default'] as const) {
        await panel.setProps({ tone, padded: tone !== 'brand', hoverable: true })
        expect(panel.get('input').element.value).toBe('未提交的回答')
        expect(document.activeElement).toBe(input.element)
      }
    } finally {
      panel.unmount()
    }
  })

  it('空态保留主操作事件，隐藏主操作时不影响自定义操作', async () => {
    const empty = mount(EmptyState, {
      props: { title: '暂无记录', actionText: '开始练习' },
      slots: { actions: '<a href="/home">返回首页</a>' },
    })
    await empty.get('button').trigger('click')
    expect(empty.emitted('action')).toEqual([[]])
    await empty.setProps({ showAction: false })
    expect(empty.find('button').exists()).toBe(false)
    expect(empty.get('a').text()).toBe('返回首页')
  })

  it('复制失败后保留完整 trace、原焦点和重试操作，不遗留临时输入框', async () => {
    const warning = vi.spyOn(ElMessage, 'warning').mockImplementation(() => ({ close: vi.fn() }))
    const traceId = 'ng1-example-123456789012345678901234567890'
    const error = mount(ErrorState, {
      attachTo: document.body,
      props: { message: '连接超时', code: 0, traceId },
    })
    try {
      const copy = error.get<HTMLButtonElement>('[aria-label="复制 traceId"]')
      copy.element.focus()
      await copy.trigger('click')
      await flushPromises()
      expect(warning).toHaveBeenCalledOnce()
      expect(document.activeElement).toBe(copy.element)
      expect(document.body.querySelector('textarea')).toBeNull()
      expect(error.get('code').text()).toBe(traceId)
      expect(error.get('[role="alert"]').text()).toContain('错误码：0')
      expect(error.emitted('retry')).toBeUndefined()
      const retry = error.get('.error-state__actions button')
      expect(retry.text()).toBe('重试')
      await retry.trigger('click')
      expect(error.emitted('retry')).toEqual([[]])
      await error.setProps({ showRetry: false })
      expect(error.text()).not.toContain('重试')
    } finally {
      error.unmount()
    }
  })

  it('子组件渲染异常时仍提供可访问的刷新操作', async () => {
    const broken = () => {
      throw new Error('渲染失败')
    }
    const boundary = mount(AppErrorBoundary, { slots: { default: () => h(broken) } })
    await flushPromises()
    expect(boundary.get('[role="alert"]').text()).toContain('渲染失败')
    expect(boundary.get('button').text()).toBe('刷新页面')
  })

  it.each(['list', 'chart', 'card'] as const)('为 %s 加载状态保留可访问名称', (type) => {
    const skeleton = mount(LoadingSkeleton, { props: { type } })
    const status = skeleton.get('[role="status"]')
    expect(status.attributes('aria-label')).toBe('加载中')
    expect(status.attributes('aria-busy')).toBe('true')
  })
})
