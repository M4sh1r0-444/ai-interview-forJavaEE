import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { describe, expect, it, vi } from 'vitest'

import App from '@/App.vue'
import { http } from '@/api/http'
import appRouter from '@/router'
import { setupGuards } from '@/router/guards'
import { setSession } from '@/utils/authSession'
import data from '../../../../scripts/ng1/data.json'

// jsdom 没有 Canvas。浏览器夹具复用相同的 REST 样例，不替换 ECharts。
vi.mock('echarts/core', () => ({
  init: () => ({ setOption: vi.fn(), resize: vi.fn(), dispose: vi.fn() }),
}))
vi.mock('@/utils/echarts', () => ({ ensureEcharts: vi.fn() }))

describe('公共主题调用页挂载', () => {
  it.each(data.pages)('%s 可通过原守卫挂载到 %s', async (path, ready) => {
    const pinia = createPinia()
    setActivePinia(pinia)
    const router = createRouter({
      history: createMemoryHistory(),
      routes: appRouter.options.routes,
    })
    setupGuards(router)
    const role = path.startsWith('/admin') ? 'ADMIN' : 'STUDENT'
    const user = { ...(role === 'ADMIN' ? data.admin : data.student), role } as const
    if (path !== '/login') {
      setSession({ token: 'ng1-test-only', user, expiresAt: Date.now() + 60000 })
    }
    const responses: Record<string, unknown> = { ...data.responses, '/api/users/me': user }
    const unexpected: string[] = []
    const original = http.defaults.adapter
    http.defaults.adapter = async (config) => {
      const url = config.url ?? ''
      if (config.method !== 'get' || !(url in responses)) unexpected.push(url)
      return {
        data: { code: 0, data: responses[url] },
        config,
        headers: {},
        status: 200,
        statusText: 'OK',
      }
    }
    const wrapper = mount(App, { attachTo: document.body, global: { plugins: [pinia, router] } })
    try {
      await router.push(path)
      await router.isReady()
      await flushPromises()
      await vi.waitFor(() => expect(wrapper.find(`[data-testid="${ready}"]`).exists()).toBe(true))
      expect(wrapper.find('.error-boundary').exists()).toBe(false)
      expect(unexpected).toEqual([])
    } finally {
      wrapper.unmount()
      http.defaults.adapter = original
    }
  })
})
