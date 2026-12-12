import { flushPromises, mount } from '@vue/test-utils'
import { ElMessage } from 'element-plus'
import { createPinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { afterEach, describe, expect, it, vi } from 'vitest'

import * as api from '@/api/auth'
import { BizError } from '@/api/http'
import AuthLayout from '@/layouts/AuthLayout.vue'
import { STORAGE_KEYS } from '@/utils/constants'
import { readRaw, writeRaw } from '@/utils/storage'
import LoginView from '@/views/auth/LoginView.vue'
import RegisterView from '@/views/auth/RegisterView.vue'

// Node 下 async-validator 的 CJS 默认导出多包一层。使用同版本 Element Plus 的
// CJS 入口，保留真实表单规则、异步校验和错误渲染，仅替换下方的业务 API。
vi.mock('element-plus/es', async () => {
  const { createRequire } = await import('node:module')
  return createRequire(import.meta.url)('element-plus')
})

let unmount: (() => void) | undefined
const student = { id: 7, role: 'STUDENT' as const, username: 'ng2_student', status: 1 }

afterEach(() => {
  unmount?.()
  unmount = undefined
  vi.useRealTimers()
  ElMessage.closeAll()
})

async function show(path = '/login') {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/login', name: 'login', component: LoginView },
      { path: '/register', name: 'register', component: RegisterView },
      { path: '/home', component: { template: '<p>首页</p>' } },
      { path: '/admin/dashboard', component: { template: '<p>管理员</p>' } },
    ],
  })
  await router.push(path)
  const wrapper = mount(AuthLayout, {
    attachTo: document.body,
    global: { plugins: [createPinia(), router] },
  })
  unmount = () => wrapper.unmount()
  await flushPromises()
  return { wrapper, router }
}

describe('认证表单', () => {
  it('注册先校验确认密码，成功后只把用户名带回登录页', async () => {
    const register = vi.spyOn(api, 'register').mockResolvedValue(student)
    const { wrapper, router } = await show('/register')
    await wrapper.get('input[autocomplete="username"]').setValue(student.username)
    const [password, repeat] = wrapper.findAll('input[autocomplete="new-password"]')
    await password.setValue('pass-for-test')
    await repeat.setValue('mismatch')
    await wrapper.get('form').trigger('submit')
    await flushPromises()
    await vi.waitFor(() => expect(wrapper.text()).toContain('两次输入的密码不一致'))
    expect(register).not.toHaveBeenCalled()
    await repeat.setValue('pass-for-test')
    await wrapper.get('form').trigger('submit')
    await flushPromises()
    expect(register).toHaveBeenCalledOnce()
    expect(router.currentRoute.value.name).toBe('login')
    expect(router.currentRoute.value.query).toEqual({ username: student.username })
    expect(wrapper.get<HTMLInputElement>('[data-testid="login-username"]').element.value).toBe(
      student.username,
    )
    expect(wrapper.get<HTMLInputElement>('[data-testid="login-password"]').element.value).toBe('')
  })

  it.each([
    { index: 0, role: 'STUDENT', username: 'demo01', target: '/home', remember: true },
    { index: 1, role: 'ADMIN', username: 'admin', target: '/admin/dashboard', remember: false },
  ] as const)(
    '演示账号 $role 只填表，提交后按角色跳转并尊重记住用户名选项',
    async ({ index, role, username, target, remember }) => {
      const login = vi.spyOn(api, 'login').mockResolvedValue({
        user: { ...student, username, role },
        token: 'ng2-test-only',
        expiresAt: Date.now() + 60000,
      })
      writeRaw(STORAGE_KEYS.rememberUsername, 'previous')
      const { wrapper, router } = await show()
      const account = wrapper.get<HTMLInputElement>('[data-testid="login-username"]')
      const password = wrapper.get<HTMLInputElement>('[data-testid="login-password"]')
      expect(account.element.value).toBe('previous')
      await wrapper.findAll('.demo-account')[index].trigger('click')
      expect(account.element.value).toBe(username)
      expect(password.element.value.length).toBeGreaterThan(0)
      expect(wrapper.text()).not.toContain(password.element.value)
      expect(login).not.toHaveBeenCalled()
      await wrapper.get('input[type="checkbox"]').setValue(remember)
      await wrapper.get('form').trigger('submit')
      await flushPromises()
      expect(login).toHaveBeenCalledOnce()
      expect(router.currentRoute.value.path).toBe(target)
      expect(readRaw(STORAGE_KEYS.rememberUsername)).toBe(remember ? username : null)
    },
  )

  it('登录被限流时阻止重复提交，60 秒后可重试并显示新的账号错误', async () => {
    const login = vi
      .spyOn(api, 'login')
      .mockRejectedValueOnce(new BizError(42901, '限流'))
      .mockRejectedValueOnce(new BizError(10002, '错误'))
    const { wrapper } = await show()
    vi.useFakeTimers({ toFake: ['setInterval', 'clearInterval'] })
    await wrapper.findAll('.demo-account')[0].trigger('click')
    const form = wrapper.get('form')
    const button = wrapper.get<HTMLButtonElement>('[data-testid="login-submit"]')
    await form.trigger('submit')
    await flushPromises()
    expect(button.element.disabled).toBe(true)
    await vi.advanceTimersByTimeAsync(59000)
    expect(button.text()).toContain('1s')
    await form.trigger('submit')
    expect(login).toHaveBeenCalledOnce()
    await vi.advanceTimersByTimeAsync(1000)
    expect(button.element.disabled).toBe(false)
    await form.trigger('submit')
    await flushPromises()
    expect(login).toHaveBeenCalledTimes(2)
    expect(wrapper.get('[role="alert"]').text()).toContain('用户名或密码错误')
  })
})
