import { flushPromises, mount } from '@vue/test-utils'
import { ElMessage, ElMessageBox, ElNotification } from 'element-plus'
import { createMemoryHistory, createRouter } from 'vue-router'
import { describe, expect, it, vi } from 'vitest'
import ThemeFixture from '../../../../scripts/ng1/ThemeFixture.vue'

async function renderControls() {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/', component: ThemeFixture }],
  })
  await router.push('/')
  return mount(ThemeFixture, { attachTo: document.body, global: { plugins: [router] } })
}

describe('公共控件的操作契约', () => {
  it('禁用和加载中的按钮不会触发操作，普通按钮仍可用', async () => {
    const wrapper = await renderControls()
    try {
      for (const state of ['disabled', 'loading']) {
        const buttons = wrapper.get(`[data-state="${state}"]`).findAll('button')
        expect(buttons.length).toBeGreaterThan(0)
        for (const button of buttons) {
          expect(button.element.disabled).toBe(true)
          button.element.click()
        }
      }
      await flushPromises()
      expect(wrapper.get('output').text()).toBe('已操作 0 次')
      await wrapper.get('[data-state="ready"] button').trigger('click')
      expect(wrapper.get('output').text()).toBe('已操作 1 次')
    } finally {
      wrapper.unmount()
    }
  })

  it('打开表单选项和对话框，返回后已选值仍可用', async () => {
    const wrapper = await renderControls()
    try {
      await wrapper.get('.el-select__wrapper').trigger('click')
      await vi.waitFor(() => expect(document.querySelector('[role="option"]')).not.toBeNull())
      document.querySelector<HTMLElement>('[role="option"]')!.click()
      await flushPromises()
      expect(wrapper.get('.el-select').text()).toContain('后端开发')
      const open = wrapper.findAll('button').find((button) => button.text() === '对话框')
      await open!.trigger('click')
      await vi.waitFor(() =>
        expect(document.querySelector('[role="dialog"]')?.textContent).toContain(
          '查看本周复盘内容',
        ),
      )
      document.querySelector<HTMLButtonElement>('.el-dialog__footer button')!.click()
      await vi.waitFor(() => {
        const overlay = document.querySelector<HTMLElement>('.el-overlay')
        expect(!overlay || overlay.style.display === 'none').toBe(true)
      })
      expect(wrapper.get('.el-select').text()).toContain('后端开发')
    } finally {
      wrapper.unmount()
    }
  })

  it.each([
    ['菜单', '个人中心'],
    ['提示', '查看练习详情'],
    ['计划', '下次练习计划'],
    ['确认框', '确定要离开本次练习吗？'],
    ['消息', '保存成功'],
    ['通知', '复盘时间到了'],
  ])('点击%s可打开挂载在 body 上的内容', async (label, text) => {
    const wrapper = await renderControls()
    const opened = () =>
      Array.from(
        document.querySelectorAll<HTMLElement>(
          '.el-popper, .el-message-box, .el-message, .el-notification',
        ),
      ).some(
        (node) =>
          node.textContent?.includes(text) &&
          !node.closest('[aria-hidden="true"]') &&
          node.style.display !== 'none',
      )
    try {
      expect(opened()).toBe(false)
      const button = wrapper.findAll('button').find((candidate) => candidate.text() === label)
      await button!.trigger('click')
      await vi.waitFor(() => expect(opened()).toBe(true))
    } finally {
      ElMessageBox.close()
      ElMessage.closeAll()
      ElNotification.closeAll()
      wrapper.unmount()
    }
  })
})
