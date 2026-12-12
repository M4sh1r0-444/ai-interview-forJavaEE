// 在前端目录运行 node scripts/ng2/browser.mjs。Vite 内存构建 + Playwright，完全隔离业务服务。
import assert from 'node:assert/strict'
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs'
import { chromium, expect } from '@playwright/test'
import { build } from 'vite'
import { sampleData } from './samples.mjs'

const origin = 'http://ng2.test'
const out = 'docs/screenshots/organic/ng2'
const bundle = await build({ logLevel: 'error', build: { write: false } })
const files = new Map(bundle.output.map((file) => [file.fileName, file]))
const browser = await chromium.launch({ channel: 'chrome' })
const report = {
  browser: browser.version(),
  source: 'NG2 合成 GET 数据，无外部请求。推荐失败由夹具返回业务错误。',
  screenshots: [],
  checks: [],
  errors: [],
}
mkdirSync(out, { recursive: true })

async function run(width, height) {
  const viewport = { width, height }
  const page = await browser.newPage({
    viewport,
    locale: 'zh-CN',
    timezoneId: 'Asia/Shanghai',
    serviceWorkers: 'block',
  })
  page.setDefaultTimeout(6000)
  page.on('pageerror', (e) => report.errors.push(width + ' ' + e.message))
  page.on('console', (msg) => {
    if (msg.type() === 'error') report.errors.push(width + ' ' + msg.text())
  })
  let state = 'ready'
  let releaseHistory
  const pending = new Promise((resolve) => {
    releaseHistory = resolve
  })
  await page.addInitScript(
    ({ student, admin }) => {
      if (['/login', '/register'].includes(location.pathname)) return
      const user = location.pathname.startsWith('/admin') ? admin : student
      localStorage.setItem(
        'ai-interview:auth',
        JSON.stringify({ user, token: 'ng2-test-only', expiresAt: Date.now() + 600000 }),
      )
    },
    { student: sampleData('ready').user, admin: sampleData('admin').user },
  )
  await page.route('**/*', async (route) => {
    const req = route.request()
    const url = new URL(req.url())
    const path = url.pathname
    if (url.origin === origin && req.method() === 'GET') {
      if (path.startsWith('/api/')) {
        const { responses } = sampleData(state)
        if (state === 'loading' && path.endsWith('/history')) await pending
        if (state === 'error' && path.endsWith('/recommendations')) {
          return route.fulfill({ json: { code: 50001, message: '学习推荐暂时不可用，请重试' } })
        }
        if (path in responses) return route.fulfill({ json: { code: 0, data: responses[path] } })
      }
      if (path === '/favicon.svg')
        return route.fulfill({
          contentType: 'image/svg+xml',
          body: readFileSync('public/favicon.svg'),
        })
      const name = req.resourceType() === 'document' ? 'index.html' : path.slice(1)
      const file = files.get(name)
      if (file) {
        const contentType = name.endsWith('.css')
          ? 'text/css'
          : name.endsWith('.html')
            ? 'text/html; charset=utf-8'
            : 'application/javascript'
        return route.fulfill({ body: file.type === 'chunk' ? file.code : file.source, contentType })
      }
    }
    report.errors.push('意外请求 ' + path)
    return route.abort()
  })
  const key = (name) => page.keyboard.press(name)
  const toggle = page.locator('.topbar__toggle')
  const sidebar = page.locator('.sidebar')
  const trigger = page.getByTestId('user-trigger')
  const content = page.locator('.content')
  async function open(path, ready, next = 'ready') {
    state = next
    await page.goto(origin + path, { waitUntil: 'domcontentloaded' })
    await page.locator(ready).first().waitFor()
  }
  async function shot(label, fullPage = false) {
    const file = width + '-' + label + '.png'
    // Vue 会在下一帧才移除 *-enter-from。仅等待 visible/焦点可能截到透明的浮层。
    await page.locator('.route-progress').waitFor({ state: 'hidden' })
    await page.waitForFunction(
      () => !document.querySelector('[class*="-enter-active"],[class*="-leave-active"]'),
    )
    if (label === 'logout') {
      await expect(page.locator('.el-overlay.is-message-box')).toHaveCSS('opacity', '1')
      await expect(page.locator('.el-message-box')).toHaveCSS('opacity', '1')
      await expect(page.locator('.el-dropdown-menu')).toBeHidden()
    }
    if (label === 'offline') await expect(page.locator('.offline-bar')).toHaveCSS('opacity', '1')
    await page.screenshot({ path: out + '/' + file, animations: 'disabled', fullPage })
    const metrics = await page.evaluate(() => {
      const area = document.querySelector('.content') ?? document.scrollingElement
      const targets = [
        document.documentElement,
        ...document.querySelectorAll(
          '.content,.hero,.position-card,.panel,.quick-card,.topbar,.auth-form,.error-page__card,.el-message-box,button',
        ),
      ]
      const overflow = targets
        .filter((el) => el.scrollWidth > el.clientWidth + 1)
        .map((el) => [el.className, el.scrollWidth - el.clientWidth])
      return {
        overflow,
        top: area.scrollTop,
        height: area.scrollHeight,
        visible: area.clientHeight,
        focus: document.activeElement.getAttribute('aria-label') ?? document.activeElement.tagName,
      }
    })
    report.screenshots.push({
      file,
      viewport,
      path: page.url().slice(origin.length),
      state: label,
      source: report.source,
      at: new Date().toISOString(),
      ...metrics,
    })
    if (metrics.overflow.length)
      report.errors.push(file + ' 横溢 ' + JSON.stringify(metrics.overflow))
  }
  async function check(name, fn) {
    try {
      await fn()
      report.checks.push({ width, name })
    } catch (e) {
      report.errors.push(width + ' ' + name + ' ' + e.message)
      await shot('failure-' + name)
    }
  }
  async function bottom(label) {
    await content.evaluate((el) => {
      el.scrollTop = el.scrollHeight
    })
    await shot(label)
    expect(
      await content.evaluate((el) => el.scrollHeight - el.scrollTop - el.clientHeight),
    ).toBeLessThanOrEqual(1)
  }
  await check('auth', async () => {
    await open('/login', '[data-testid="login-submit"]')
    await shot('login', true)
    await page.locator('.demo-account').first().click()
    await expect(page.getByTestId('login-username')).toHaveValue('demo01')
    await page.getByRole('link', { name: '立即注册' }).click()
    await expect(page.locator('h2')).toHaveText('创建学生账号')
    await shot('register', true)
  })
  await check('navigation', async () => {
    await open('/home', '.recommend__skill')
    await expect(page.getByTestId('home-start')).toBeInViewport()
    await shot('home')
    const before = await toggle.boundingBox()
    await bottom('home-bottom')
    expect(await toggle.boundingBox()).toEqual(before)
    await expect(page.locator('.position-card__actions').last()).toBeInViewport()
    await toggle.focus()
    await key('Enter')
    if (width < 900) {
      const close = sidebar.getByRole('button', { name: '关闭导航' })
      await expect(close).toBeFocused()
      await shot('drawer')
      await key('Shift+Tab')
      await expect(sidebar.getByRole('link')).toBeFocused()
      await key('Shift+Tab')
      await expect(sidebar.getByRole('menuitem').last()).toBeFocused()
      await key('Tab')
      await expect(sidebar.getByRole('link')).toBeFocused()
      await key('Escape')
      await expect(toggle).toBeFocused()
      await expect(toggle).toHaveAttribute('aria-expanded', 'false')
      await key('Enter')
      await expect(close).toBeFocused()
    } else {
      await expect(toggle).toHaveAttribute('aria-label', '展开侧栏')
      await expect.poll(() => sidebar.evaluate((el) => el.offsetWidth)).toBe(64)
      await shot('collapsed')
      const delta = await sidebar.evaluate((el) => {
        const center = (node) => {
          const r = node.getBoundingClientRect()
          return r.left + r.width / 2
        }
        return Math.max(
          ...Array.from(el.querySelectorAll('.el-menu-item .el-icon'), (icon) =>
            Math.abs(center(icon) - center(el)),
          ),
        )
      })
      expect(delta).toBeLessThanOrEqual(1)
      await toggle.click()
    }
    await sidebar.getByRole('menuitem', { name: '首页' }).focus()
    await key('ArrowDown')
    await expect(sidebar.getByRole('menuitem', { name: '岗位选择' })).toBeFocused()
    await key('Enter')
    await page.getByTestId('position-card-1').waitFor()
    await expect.poll(() => content.evaluate((el) => el.scrollTop)).toBe(0)
  })
  await check('logout', async () => {
    await open('/home', '.recommend__skill')
    await trigger.focus()
    await key('ArrowDown')
    const logout = page.getByRole('menuitem', { name: '退出登录' })
    await expect(logout).toBeVisible()
    await expect(page.getByRole('menuitem', { name: '个人中心' }).last()).toBeFocused()
    await key('End')
    await expect(logout).toBeFocused()
    await shot('dropdown')
    await key('Enter')
    const box = page.locator('.el-message-box')
    await expect(box.getByRole('button', { name: '退出登录', exact: true })).toBeFocused()
    await shot('logout')
    await key('Escape')
    await expect(box).toBeHidden()
    await expect(trigger).toBeFocused()
    await expect(page.getByTestId('home-start')).toBeVisible()
  })
  await check('states', async () => {
    await open('/home', '.skeleton--card', 'loading')
    await shot('loading')
    releaseHistory()
    await page.locator('.recommend__skill').waitFor()
    await open('/home', '.recent--empty', 'empty')
    await page.locator('.recent--empty').scrollIntoViewIfNeeded()
    await shot('empty')
    await open('/home', '.panel--recommend .panel__error', 'error')
    const retry = page.locator('.panel--recommend').getByRole('button', { name: '重试' })
    await retry.scrollIntoViewIfNeeded()
    await shot('recommend-error')
    state = 'ready'
    await retry.click()
    await expect(page.locator('.recommend__skill')).toBeVisible()
    await open('/home', '.recommend__skill', 'long')
    await shot('long')
    await bottom('long-bottom')
    await page.context().setOffline(true)
    await expect(page.locator('.offline-bar')).toBeVisible()
    await shot('offline')
    await page.context().setOffline(false)
    await expect(page.locator('.offline-bar')).toBeHidden()
  })
  await check('errors', async () => {
    await open('/403', '.error-page__title')
    await shot('403')
    await page.getByRole('button', { name: '返回首页' }).click()
    await page.getByTestId('home-start').waitFor()
    await open('/missing', '.error-page__title')
    await shot('404')
  })
  await check('admin', async () => {
    await open('/admin/evaluation', '.app-layout--admin', 'admin')
    if (width < 900) await toggle.click()
    await expect(sidebar.locator('[aria-current="page"]')).toHaveAccessibleName('评分权重')
    await expect(sidebar.getByRole('menuitem')).toHaveCount(7)
    await shot('admin')
  })
  await page.close()
}
try {
  for (const [width, height] of [
    [390, 844],
    [768, 1024],
    [1024, 768],
    [1440, 900],
    [320, 844],
  ])
    await run(width, height)
} finally {
  await browser.close()
  writeFileSync(out + '/manifest.json', JSON.stringify(report, null, 2) + '\n')
}
console.log({
  browser: report.browser,
  screenshots: report.screenshots.length,
  checks: report.checks.length,
  errors: report.errors,
})
assert.equal(report.errors.length, 0)
