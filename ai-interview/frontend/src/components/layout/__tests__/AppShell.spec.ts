import { flushPromises, mount } from '@vue/test-utils'
import { ElMessage, ElMessageBox } from 'element-plus'
import { createPinia, setActivePinia } from 'pinia'
import { nextTick } from 'vue'
import { createMemoryHistory, createRouter } from 'vue-router'
import { afterEach, describe, expect, it, vi } from 'vitest'

import App from '@/App.vue'
import { http } from '@/api/http'
import appRouter from '@/router'
import { setupGuards } from '@/router/guards'
import { useAuthStore } from '@/stores/auth'
import { useUiStore } from '@/stores/ui'
import { setSession } from '@/utils/authSession'
import data from '../../../../scripts/ng1/data.json'

const originalAdapter = http.defaults.adapter
const originalWidth = window.innerWidth
let unmount: (() => void) | undefined

function resize(width: number) {
  window.innerWidth = width
  window.dispatchEvent(new Event('resize'))
}

afterEach(() => {
  unmount?.()
  unmount = undefined
  ElMessageBox.close()
  ElMessage.closeAll()
  http.defaults.adapter = originalAdapter
  window.innerWidth = originalWidth
})

async function render(path = '/home', width = 390, admin = false) {
  resize(width)
  const pinia = createPinia()
  setActivePinia(pinia)
  const router = createRouter({ history: createMemoryHistory(), routes: appRouter.options.routes })
  setupGuards(router)
  const user = admin
    ? { ...data.admin, role: 'ADMIN' as const }
    : { ...data.student, role: 'STUDENT' as const }
  setSession({ token: 'ng2-test-only', user, expiresAt: Date.now() + 60000 })
  const responses: Record<string, unknown> = {
    ...data.responses,
    '/api/users/me': user,
    '/api/admin/positions': { records: [], total: 0, current: 1, pages: 0, size: 10 },
    '/api/auth/logout': null,
  }
  const unexpected: string[] = []
  http.defaults.adapter = async (config) => {
    const url = config.url ?? ''
    if (!(url in responses)) unexpected.push(url)
    return {
      config,
      headers: {},
      status: 200,
      statusText: 'OK',
      data: { code: 0, data: responses[url] },
    }
  }
  await router.push(path)
  const wrapper = mount(App, { attachTo: document.body, global: { plugins: [pinia, router] } })
  unmount = () => {
    wrapper.unmount()
    expect(unexpected).toEqual([])
  }
  await flushPromises()
  return { wrapper, router, ui: useUiStore(), auth: useAuthStore() }
}

describe('学生和管理端共用导航', () => {
  it('关闭时抽屉不可聚焦，打开后 Tab 两端循环，Esc 和遮罩均恢复触发按钮', async () => {
    const { wrapper } = await render()
    const toggle = wrapper.get<HTMLButtonElement>('.topbar__toggle')
    const nav = wrapper.get('#app-sidebar')
    expect(toggle.attributes('aria-controls')).toBe(nav.attributes('id'))
    expect(toggle.attributes('aria-label')).toBe('展开侧栏')
    expect(toggle.attributes('aria-expanded')).toBe('false')
    expect(nav.attributes('inert')).toBeDefined()
    await toggle.trigger('click')
    expect(nav.attributes('role')).toBe('dialog')
    expect(nav.attributes('aria-modal')).toBe('true')
    expect(nav.attributes('inert')).toBeUndefined()
    expect(wrapper.get('.main').attributes('inert')).toBeDefined()
    expect(toggle.attributes('aria-expanded')).toBe('true')
    expect(document.activeElement).toBe(nav.get('button').element)
    const first = nav.get<HTMLAnchorElement>('a')
    const last = nav.findAll<HTMLElement>('[role="menuitem"]').at(-1)!
    first.element.focus()
    await first.trigger('keydown', { key: 'Tab', shiftKey: true })
    expect(document.activeElement).toBe(last.element)
    await last.trigger('keydown', { key: 'Tab' })
    expect(document.activeElement).toBe(first.element)
    await first.trigger('keydown', { key: 'Escape' })
    expect(document.activeElement).toBe(toggle.element)
    expect(wrapper.get('.main').attributes('inert')).toBeUndefined()
    await toggle.trigger('click')
    await wrapper.get('.sidebar-mask').trigger('click')
    expect(document.activeElement).toBe(toggle.element)
    expect(nav.attributes('inert')).toBeDefined()
  })

  it('方向键和回车选择岗位后抽屉关闭，路由变化将独立内容区滚回顶部', async () => {
    const { wrapper, router } = await render('/home', 768)
    const content = wrapper.get('.content').element
    content.scrollTop = 480
    const toggle = wrapper.get('.topbar__toggle')
    await toggle.trigger('click')
    const menu = wrapper.findAll<HTMLElement>('.sidebar [role="menuitem"]')
    expect(menu).toHaveLength(7)
    expect(menu[0].attributes('aria-current')).toBe('page')
    expect(menu.every((item) => item.element.tabIndex === 0)).toBe(true)
    menu[0].element.focus()
    await menu[0].trigger('keydown', { key: 'ArrowUp' })
    expect(document.activeElement).toBe(menu.at(-1)?.element)
    await menu[6].trigger('keydown', { key: 'Home' })
    await menu[0].trigger('keydown', { key: 'ArrowDown' })
    expect(document.activeElement).toBe(menu[1].element)
    await menu[1].trigger('keydown', { key: 'Enter' })
    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/positions'))
    expect(
      wrapper.get('.sidebar [role="menuitem"][aria-current="page"]').attributes('aria-label'),
    ).toBe('岗位选择')
    expect(content.scrollTop).toBe(0)
    expect(document.activeElement).toBe(toggle.element)
    expect(toggle.attributes('aria-expanded')).toBe('false')
  })

  it('跨越 900px 时保留桌面折叠状态，隐藏侧栏里的焦点移回切换按钮', async () => {
    const { wrapper, ui } = await render('/home', 900)
    const toggle = wrapper.get('.topbar__toggle')
    expect(toggle.attributes('aria-label')).toBe('收起侧栏')
    await toggle.trigger('click')
    expect(ui.sidebarCollapsed).toBe(true)
    expect(
      wrapper.get('.sidebar [role="menuitem"][aria-current="page"]').attributes('aria-label'),
    ).toBe('首页')
    wrapper.get<HTMLElement>('.sidebar [role="menuitem"][aria-current="page"]').element.focus()
    resize(899)
    await nextTick()
    expect(document.activeElement).toBe(toggle.element)
    await toggle.trigger('click')
    expect(wrapper.get('.sidebar').attributes('aria-modal')).toBe('true')
    resize(900)
    await nextTick()
    expect(ui.sidebarCollapsed).toBe(true)
    expect(toggle.attributes('aria-expanded')).toBe('false')
    expect(wrapper.get('.sidebar').attributes('inert')).toBeUndefined()
    expect(document.activeElement).toBe(toggle.element)
  })

  it('三个评分权重入口共用一个选中项，切回岗位列表后清除高亮', async () => {
    const { wrapper, router } = await render('/admin/evaluation', 1440, true)
    expect(router.currentRoute.value.fullPath).toBe('/admin/positions?tab=weights')
    const current = () =>
      wrapper.get('.sidebar [role="menuitem"][aria-current="page"]').attributes('aria-label')
    expect(wrapper.findAll('.sidebar [role="menuitem"]')).toHaveLength(7)
    expect(current()).toBe('评分权重')
    for (const path of [
      '/admin/positions',
      '/admin/positions?tab=weights&positionId=1',
      '/admin/positions/1/weights',
    ]) {
      await router.push(path)
      await flushPromises()
      const expected = path === '/admin/positions' ? '岗位与能力模型' : '评分权重'
      expect(current()).toBe(expected)
      expect(wrapper.get('.topbar__page').text()).toBe(expected)
      expect(wrapper.get('.sidebar .is-active').attributes('aria-label')).toBe(expected)
    }
  })

  it('学生越权到 403，可从错误页和 404 返回自己的首页', async () => {
    const { wrapper, router } = await render('/admin/users')
    expect(router.currentRoute.value.name).toBe('forbidden')
    for (const path of ['/403', '/missing']) {
      await router.push(path)
      await flushPromises()
      expect(wrapper.get('h1').text()).toContain(path === '/403' ? '无权' : '不存在')
      await wrapper.get('.error-page__actions button').trigger('click')
      await vi.waitFor(() => expect(router.currentRoute.value.name).toBe('home'))
    }
  })

  it.each([false, true])('真实下拉菜单和确认框，确认登出=%s', async (confirm) => {
    const { wrapper, router, auth } = await render()
    const trigger = wrapper.get<HTMLButtonElement>('[data-testid="user-trigger"]')
    const logout = vi.spyOn(auth, 'logout')
    await trigger.trigger('click')
    const option = () =>
      Array.from(document.querySelectorAll<HTMLElement>('.el-dropdown-menu__item')).find(
        (el) => el.textContent === '退出登录',
      )
    await vi.waitFor(() => expect(option()).toBeDefined())
    option()!.focus()
    option()!.click()
    const target = () =>
      Array.from(
        document.querySelectorAll<HTMLButtonElement>(
          '.el-overlay:not([style*="display: none"]) .el-message-box__btns button',
        ),
      )
        .reverse()
        .find((el) => el.textContent?.replace(/\s/g, '') === (confirm ? '退出登录' : '取消'))
    await vi.waitFor(() => expect(target()).toBeDefined())
    target()!.click()
    if (confirm) {
      await vi.waitFor(() => expect(router.currentRoute.value.name).toBe('login'))
      expect(logout).toHaveBeenCalledOnce()
      expect(auth.isAuthenticated).toBe(false)
    } else {
      await vi.waitFor(() => expect(document.activeElement).toBe(trigger.element))
      expect(logout).not.toHaveBeenCalled()
      expect(auth.isAuthenticated).toBe(true)
      expect(router.currentRoute.value.name).toBe('home')
    }
  })
})
