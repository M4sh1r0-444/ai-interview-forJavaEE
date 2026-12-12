// 从前端目录运行 node scripts/ng1/browser.mjs。只在内存里提供构建产物和固定的 GET 样例。
import assert from 'node:assert/strict'
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs'
import { chromium, expect } from '@playwright/test'
import { build } from 'vite'
import { contrast } from './contrast.mjs'

const data = JSON.parse(readFileSync('scripts/ng1/data.json', 'utf8'))
const out = 'docs/screenshots/organic/ng1'
const fixture = 'scripts/ng1/index.html'
const origin = 'http://ng1.test'
const bundle = await build({
  build: { write: false, rollupOptions: { input: ['index.html', fixture] } },
})
const files = new Map(bundle.output.map((file) => [file.fileName, file]))
assert(files.has(fixture) && files.has('index.html'))

const browser = await chromium.launch({ channel: 'chrome' })
const report = {
  browser: browser.version(),
  source: 'NG1 合成数据 · 仅模拟 GET',
  screenshots: [],
  checks: [],
  interactions: [],
  errors: [],
}
mkdirSync(out, { recursive: true })

// 由浏览器解析 color-mix、变量和透明背景。对实色表面上的半透明控件逐层合成。
function sampleStyle(el, mode) {
  const ctx = document.createElement('canvas').getContext('2d')
  const pixel = () => [...ctx.getImageData(0, 0, 1, 1).data].slice(0, 3)
  const draw = (color) => {
    ctx.fillStyle = color
    ctx.fillRect(0, 0, 1, 1)
  }
  const style = getComputedStyle(el)
  const layers = []
  for (
    let current = mode === 'text' ? el : el.parentElement;
    current;
    current = current.parentElement
  ) {
    const layer = getComputedStyle(current)
    if (layer.backgroundImage !== 'none') throw Error('非实色表面需另行检查')
    layers.unshift(layer.backgroundColor)
  }
  draw('white')
  layers.forEach(draw)
  const bg = pixel()
  if (mode === 'focus' && (style.outlineStyle === 'none' || !parseFloat(style.outlineWidth)))
    throw Error('键盘焦点缺失')
  if (mode === 'border' && !parseFloat(style.borderTopWidth)) throw Error('控件边框缺失')
  const color =
    mode === 'focus'
      ? style.outlineColor
      : mode === 'border'
        ? style.borderTopColor
        : mode === 'inset'
          ? style.boxShadow.match(/rgba?\([^)]+\)/)?.[0]
          : style.color
  if (!color) throw Error('控件边界缺失')
  draw(color)
  return { fg: pixel(), bg }
}

async function measure(locator, label, mode = 'text') {
  try {
    const { fg, bg } = await locator.evaluate(sampleStyle, mode)
    const ratio = contrast(fg, bg)
    report.checks.push({ label, mode, fg, bg, ratio })
    if (ratio < (mode === 'text' ? 4.5 : 3)) report.errors.push(label + ' ' + mode + ' ' + ratio)
  } catch (error) {
    report.errors.push(label + ' ' + mode + ' ' + error.message)
  }
}

async function run(viewport) {
  const page = await browser.newPage({
    viewport,
    locale: 'zh-CN',
    timezoneId: 'Asia/Shanghai',
    serviceWorkers: 'block',
  })
  const width = viewport.width
  page.setDefaultTimeout(10000)
  page.on('pageerror', (error) => report.errors.push(error.message))
  page.on('console', (msg) => {
    if (msg.type() === 'error') report.errors.push(msg.text())
  })
  await page.addInitScript(
    ({ admin, student }) => {
      const user = location.pathname.startsWith('/admin') ? admin : student
      if (location.pathname !== '/login')
        localStorage.setItem(
          'ai-interview:auth',
          JSON.stringify({ user, expiresAt: Date.now() + 600000, token: 'ng1-test-only' }),
        )
    },
    { admin: data.admin, student: data.student },
  )
  await page.route('**/*', (route) => {
    const request = route.request()
    const url = new URL(request.url())
    const path = url.pathname
    if (url.origin === origin && request.method() === 'GET') {
      const response =
        path === '/api/users/me'
          ? new URL(page.url()).pathname.startsWith('/admin')
            ? data.admin
            : data.student
          : data.responses[path]
      if (response) return route.fulfill({ json: { code: 0, data: response } })
      const name =
        request.resourceType() === 'document' && path !== '/' + fixture
          ? 'index.html'
          : path.slice(1)
      if (name === 'favicon.svg') return route.fulfill({ status: 204 })
      const file = files.get(name)
      if (file) {
        const contentType = name.endsWith('.html')
          ? 'text/html; charset=utf-8'
          : name.endsWith('.css')
            ? 'text/css'
            : 'application/javascript'
        return route.fulfill({ body: file.type === 'chunk' ? file.code : file.source, contentType })
      }
    }
    report.errors.push('意外请求 ' + path)
    return route.abort()
  })
  async function shot(state, fullPage = false) {
    const file = width + '-' + state + '.png'
    const scroll = await page.evaluate(() => {
      const area = document.querySelector('.content') ?? document.scrollingElement
      return { top: area.scrollTop, height: area.scrollHeight, visible: area.clientHeight }
    })
    const overflow = await page.evaluate(() =>
      [document.documentElement, ...document.querySelectorAll('.content')].map(
        (el) => el.scrollWidth - el.clientWidth,
      ),
    )
    await page.screenshot({ path: out + '/' + file, fullPage, animations: 'disabled' })
    report.screenshots.push({
      file,
      viewport,
      path: page.url().slice(origin.length),
      scroll,
      source: report.source,
      state,
      overflow,
      at: new Date().toISOString(),
    })
    if (overflow.some((value) => value > 1)) report.errors.push(file + ' 横向溢出')
    if (state.endsWith('-bottom') && scroll.top + scroll.visible < scroll.height - 1)
      report.errors.push(file + ' 未滚到底部')
  }

  async function check(state, fn) {
    try {
      await fn()
      report.interactions.push({ width, state })
    } catch (error) {
      report.errors.push(width + ' ' + state + ' ' + error.message)
      await shot('failure-' + state)
      await page.keyboard.press('Escape')
    }
  }
  for (const [path, ready] of data.pages) {
    await check(ready, async () => {
      await page.goto(origin + path)
      await page.getByTestId(ready).waitFor()
      await page.waitForLoadState('networkidle')
      await shot(ready)
      const scrolled = await page.evaluate(() => {
        const area = document.querySelector('.content') ?? document.scrollingElement
        if (area.scrollHeight <= area.clientHeight + 1) return false
        area.scrollTop = area.scrollHeight
        return true
      })
      if (scrolled) await shot(ready + '-bottom')
      if (ready === 'user-table') {
        const table = page.locator('.admin-table-wrap')
        const moved = await table.evaluate((el) => {
          el.scrollLeft = el.scrollWidth
          return el.scrollLeft > 0
        })
        if (moved) await shot('user-table-right')
      }
    })
  }

  await page.goto(origin + '/' + fixture)
  await page.locator('.page-header').waitFor()
  await check('validation', async () => {
    await expect(page.locator('.el-form-item__error')).toBeVisible()
    await expect(page.locator('.el-form-item__error')).toHaveCSS('opacity', '1')
  })
  await shot('controls', true)
  for (const selector of [
    '.glass-panel--brand strong',
    '.glass-panel--brand p',
    '.trace-id__value',
    '.error-state__message',
    '.el-form-item__error',
    '.el-input.is-disabled input',
    '.el-select__wrapper.is-disabled .el-select__placeholder',
    '.el-checkbox.is-disabled .el-checkbox__label',
    '.el-radio.is-disabled .el-radio__label',
    '.el-upload.is-disabled .el-upload-dragger',
    '.el-loading-text',
    '.el-pagination__total',
    '.el-pager .is-active',
  ]) {
    await measure(page.locator(selector).first(), width + ' ' + selector)
  }
  for (const tag of await page.locator('.controls .el-tag').all()) {
    await measure(tag, width + ' tag ' + (await tag.innerText()))
  }
  const brand = page.locator('.glass-panel--brand')
  await brand.hover()
  await brand.evaluate((el) =>
    Promise.all(el.getAnimations().map((animation) => animation.finished)),
  )
  for (const selector of ['strong', 'p', '.el-button', '.glass-panel .text-muted']) {
    await measure(brand.locator(selector), width + ' brand ' + selector)
  }
  for (const panel of await page.locator('.glass-panel--hoverable').all()) {
    await panel.scrollIntoViewIfNeeded()
    const before = await panel.boundingBox()
    await panel.hover()
    await expect(panel).toHaveCSS('transform', 'none')
    await expect(panel).toHaveCSS('backdrop-filter', 'none')
    assert.deepEqual(await panel.boundingBox(), before, '面板悬停发生位移')
  }
  await check('keyboard-focus', async () => {
    const primary = page.locator('[data-state="ready"] button').first()
    await brand.locator('button').focus()
    await page.keyboard.press('Tab')
    await expect(primary).toBeFocused()
    await measure(primary, width + ' 主操作正常动效', 'focus')
    await shot('keyboard-focus')
  })
  await page.emulateMedia({ reducedMotion: 'reduce' })
  await expect(page.locator('.skeleton__line').first()).toHaveCSS('animation-name', 'none')
  for (const button of await page.locator('[data-state] button').all()) {
    const label = [
      width,
      await button.locator('..').getAttribute('data-state'),
      await button.textContent(),
    ].join(' ')
    await page.mouse.move(0, 0)
    await measure(button, label + ' default')
    if (
      await button.evaluate(
        (el) => getComputedStyle(el).borderTopWidth !== '0px' && !el.classList.contains('is-link'),
      )
    )
      await measure(button, label, 'border')
    if (await button.isDisabled()) continue
    await page.keyboard.press('Tab')
    await button.focus()
    await expect(button).toBeFocused()
    await measure(button, label, 'focus')
    await button.hover()
    await measure(button, label + ' hover')
    await page.mouse.down()
    try {
      await measure(button, label + ' active')
      if ((await button.textContent()) === '主操作') await shot('active')
    } finally {
      await page.mouse.up()
    }
  }
  await check('focus-reduced', async () => {
    const input = page.locator('input[placeholder="请输入姓名"]')
    const wrapper = page.locator('.el-input__wrapper').first()
    await input.scrollIntoViewIfNeeded()
    const before = await wrapper.boundingBox()
    await input.focus()
    await expect(wrapper).toHaveClass(/is-focus/)
    const after = await wrapper.boundingBox()
    assert.equal(after.width, before.width)
    assert.equal(after.height, before.height)
    await measure(wrapper, width + ' input', 'focus')
    await shot('focus-reduced', true)
    await input.blur()
    await measure(wrapper, width + ' input', 'inset')
  })
  for (const [target, ring] of [
    ['textarea', '.el-textarea__inner'],
    ['.el-checkbox__original', '.el-checkbox__inner'],
    ['.el-radio__original', '.el-radio__inner'],
    ['.el-switch__input', '.el-switch__core'],
    ['.el-upload', '.el-upload'],
  ]) {
    await check('focus-' + target, async () => {
      await page.keyboard.press('Tab')
      const control = page.locator(target).first()
      await control.focus()
      await expect(control).toBeFocused()
      await measure(page.locator(ring).first(), width + ' ' + target, 'focus')
      if (target === 'textarea') {
        await measure(control, width + ' textarea error', 'inset')
        await shot('validation-focus')
      }
    })
  }
  for (const field of [
    '.el-checkbox__inner',
    '.el-radio__inner',
    '.el-switch__core',
    '.el-upload-dragger',
    '.el-checkbox.is-disabled .el-checkbox__inner',
    '.el-radio.is-disabled .el-radio__inner',
    '.el-switch.is-disabled .el-switch__core',
    '.el-upload.is-disabled .el-upload-dragger',
  ]) {
    await measure(page.locator(field).first(), width + ' ' + field, 'border')
  }
  await check('select', async () => {
    const select = page.locator('.el-form .el-select__wrapper:not(.is-disabled)')
    await measure(select, width + ' select', 'inset')
    await select.click()
    await page.getByRole('option', { name: '后端开发' }).waitFor()
    await measure(select, width + ' select', 'focus')
    for (const option of await page.getByRole('option').all()) {
      await measure(option, width + ' option ' + (await option.innerText()))
    }
    await shot('select')
    await page.getByRole('option', { name: '后端开发' }).click()
    await expect(select).toContainText('后端开发')
  })
  for (const [name, selector, state] of [
    ['菜单', '.el-dropdown-menu', 'dropdown'],
    ['提示', '.el-popper.is-dark', 'tooltip'],
    ['计划', '.el-popover', 'popover'],
    ['对话框', '.el-dialog', 'dialog'],
    ['确认框', '.el-message-box', 'confirm'],
    ['消息', '.el-message', 'message'],
    ['通知', '.el-notification', 'notification'],
  ]) {
    await check(state, async () => {
      const trigger = page.getByRole('button', { name, exact: true })
      await trigger.focus()
      await trigger.click()
      const layer = page.locator(selector + ':visible').first()
      await layer.waitFor()
      await expect(layer).toBeInViewport()
      await shot(state)
      const rect = await layer.boundingBox()
      assert(rect.x >= -1 && rect.x + rect.width <= width + 1, state + ' 浮层横向截断')
      const copy = {
        dropdown: '.el-dropdown-menu__item',
        dialog: '.el-dialog__body',
        confirm: '.el-message-box__message',
        message: '.el-message__content',
        notification: '.el-notification__content',
      }[state]
      await measure(copy ? layer.locator(copy).first() : layer, width + ' ' + state)
      if (['dialog', 'confirm'].includes(state)) {
        await expect
          .poll(() => layer.evaluate((el) => el.contains(document.activeElement)))
          .toBe(true)
        await page.keyboard.press('Escape')
        await expect(layer).toHaveCount(0)
        await expect(trigger).toBeFocused()
      } else if (state === 'message' || state === 'notification') {
        await page.mouse.move(0, 0)
        await expect(layer).toHaveCount(0, { timeout: 8000 })
      } else {
        await page.locator('output').click()
        await expect(layer).toHaveCount(0)
      }
    })
  }
  await page.getByRole('button', { name: '重试' }).click()
  await expect(page.getByRole('alert').filter({ hasText: '已重试 1 次' })).toBeVisible()
  report.interactions.push({ width, state: 'retry' })
  await page.close()
}
try {
  for (const viewport of [
    { width: 390, height: 844 },
    { width: 1440, height: 900 },
  ]) {
    try {
      await run(viewport)
    } catch (error) {
      report.errors.push(viewport.width + ' ' + error.message)
    }
  }
  console.log(
    'NG1 截图',
    report.screenshots.length,
    '对比度',
    report.checks.length,
    '错误',
    report.errors.length,
  )
  assert.deepEqual(report.errors, [])
} finally {
  await browser.close()
  writeFileSync(out + '/manifest.json', JSON.stringify(report, null, 2) + '\n')
}
