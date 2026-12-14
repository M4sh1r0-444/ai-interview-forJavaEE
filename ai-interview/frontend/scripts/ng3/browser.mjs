// 从 frontend 运行 node scripts/ng3/browser.mjs。内存构建，所有请求就地响应，禁止外发。
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs'
import { chromium, expect } from '@playwright/test'
import { build } from 'vite'
import { positions, skills, records, fileName, detail, chat, vector } from './samples.mjs'

const origin = 'http://ng3.test'
const out = 'docs/screenshots/organic/ng3'
const bundle = await build({ logLevel: 'error', build: { write: false } })
const files = new Map(bundle.output.map((file) => [file.fileName, file]))
const browser = await chromium.launch({ channel: 'chrome' })
const report = { browser: browser.version(), screenshots: [], checks: [], errors: [] }
mkdirSync(out, { recursive: true })
async function run(width, height) {
  const viewport = { width, height }
  const page = await browser.newPage({
    viewport,
    locale: 'zh-CN',
    timezoneId: 'Asia/Shanghai',
    serviceWorkers: 'block',
  })
  page.setDefaultTimeout(4500)
  let state, gate
  const error = (message) => report.errors.push([width, state, message])
  page.on('pageerror', (e) => error(e.message))
  page.on('console', (msg) => {
    if (msg.type() === 'error') error(msg.text())
  })
  const student = {
    id: 10,
    role: 'STUDENT',
    status: 1,
    realName: '练习同学',
    major: '软件工程',
    username: 'ng3_student',
  }
  const admin = { ...student, id: 11, role: 'ADMIN', realName: '测试管理员', username: 'ng3_admin' }
  const user = () => (state.startsWith('admin') ? admin : student)
  await page.addInitScript(
    ({ student, admin }) => {
      const user = location.search.includes('admin') ? admin : student
      localStorage.setItem(
        'ai-interview:auth',
        JSON.stringify({ user, token: 'synthetic', expiresAt: Date.now() + 600000 }),
      )
    },
    { student, admin },
  )
  await page.route('**/*', async (route) => {
    const req = route.request(),
      url = new URL(req.url()),
      path = url.pathname,
      method = req.method()
    if (url.origin === origin) {
      if (path.startsWith('/api/')) {
        const answer = (data) => route.fulfill({ json: { code: 0, data } })
        const fail = (code, message) => route.fulfill({ json: { code, message } })
        if (path === '/api/positions') {
          if (state === 'loading') await gate.promise
          return answer(state === 'no-positions' ? [] : positions)
        }
        if (path.match(/^\/api\/positions\/[12]$/))
          return answer(positions[Number(path.at(-1)) - 1])
        if (path.endsWith('/skills')) return answer(path.includes('/1/') ? skills : [])
        if (path === '/api/resumes' && method === 'POST') {
          if (!req.postDataBuffer().includes('name="positionId"')) error('缺少岗位')
          await gate.promise
          return fail(10010, '简历保留数量已达上限，请清理旧简历后再试。')
        }
        if (path === '/api/resumes') {
          const page = Number(url.searchParams.get('page')),
            list = state === 'empty' ? [] : records
          return answer({
            records: list.slice((page - 1) * 10, page * 10),
            total: list.length,
            current: page,
            size: 10,
            pages: Math.ceil(list.length / 10),
          })
        }
        if (path === '/api/resumes/1') return answer(detail(state))
        if (path === '/api/resumes/1/reanalyze') {
          state = 'processing'
          return answer(detail(state))
        }
        if (path === '/api/users/me') {
          if (method === 'GET') return answer(user())
          if (state === 'save-error') return fail(40002, '保存失败，请稍后重试。')
          return answer({ ...user(), ...req.postDataJSON() })
        }
        if (path.endsWith('/test')) {
          await gate.promise
          return answer({
            ok: false,
            message: path.includes('embedding')
              ? '服务返回维度与配置不一致'
              : '连接超时，请检查接口地址。',
          })
        }
        if (path === '/api/users/me/ai-config' && state === 'load-error')
          return fail(50001, '个人配置加载失败，请刷新重试。')
        if (path === '/api/users/me/ai-config' && method === 'GET')
          return answer(state === 'empty' ? undefined : chat)
        if (path === '/api/admin/ai-config/embedding' && method === 'GET')
          return answer(
            state === 'admin-empty'
              ? {
                  ...vector,
                  apiUrl: '',
                  hasApiKey: false,
                  apiKeyMasked: null,
                  source: 'ENVIRONMENT',
                }
              : vector,
          )
      }
      if (path === '/favicon.svg')
        return route.fulfill({
          contentType: 'image/svg+xml',
          body: readFileSync('public/favicon.svg'),
        })
      const name = req.resourceType() === 'document' ? 'index.html' : path.slice(1)
      const file = files.get(name)
      if (file)
        return route.fulfill({
          body: file.type === 'chunk' ? file.code : file.source,
          contentType: name.endsWith('.html')
            ? 'text/html; charset=utf-8'
            : name.endsWith('.css')
              ? 'text/css'
              : 'application/javascript',
        })
    }
    error('意外请求 ' + method + ' ' + path)
    return route.abort()
  })
  const id = (name) => page.getByTestId(name)
  const el = (selector) => page.locator(selector)
  const key = (name) => page.keyboard.press(name)
  const content = el('.content')
  const at = async (locator) =>
    locator.evaluate((element) => element.scrollIntoView({ block: 'start' }))
  async function open(path, mode, ready) {
    state = mode
    gate = Promise.withResolvers()
    await page.goto(origin + path + (mode.startsWith('admin') ? '?admin' : ''), {
      waitUntil: 'domcontentloaded',
    })
    await ready.first().waitFor()
  }
  async function shot(label, anchor) {
    await el('.route-progress').waitFor({ state: 'hidden' })
    await page.waitForFunction(
      () => !document.querySelector('[class*="-enter-active"],[class*="-leave-active"]'),
    )
    if (anchor === 'bottom')
      await content.evaluate((area) => {
        area.scrollTop = area.scrollHeight
      })
    else if (anchor) await at(anchor)
    const file = width + '-' + label + '.png'
    // 等待独立滚动容器重新合成可见区域和折叠面板过渡完成。
    await page.evaluate(async () => {
      await new Promise((r) => requestAnimationFrame(() => requestAnimationFrame(r)))
      await Promise.allSettled(
        document
          .getAnimations()
          .filter((a) => a.effect.getTiming().iterations !== Infinity)
          .map((a) => a.finished),
      )
    })
    await page.waitForTimeout(80)
    const metrics = await page.evaluate(() => {
      const area = document.querySelector('.content')
      const elements = [
        document.documentElement,
        ...document.querySelectorAll(
          '.content,.glass-panel,.resume-card,.el-message-box,.el-message-box__message,.el-tag,.file-chip,.el-collapse-item,.el-form-item,.pagination-bar,button,h1,h2,h3,h4,p,dd,li,.skill-row__head,.el-alert,.settings-actions,.el-select-dropdown',
        ),
      ]
      const overflow = elements
        .filter((e) => e.clientWidth && e.scrollWidth > e.clientWidth + 1)
        .map((e) => [e.className || e.tagName, e.scrollWidth - e.clientWidth])
      // 采样可见 DOM 的不透明实色文本，Canvas 和非实色表面交由截图复核。
      function luminance(rgb) {
        const [r, g, b] = rgb.match(/\d+/g).map((channel) => {
          const x = Number(channel) / 255
          return x <= 0.04045 ? x / 12.92 : ((x + 0.055) / 1.055) ** 2.4
        })
        return r * 0.2126 + g * 0.7152 + b * 0.0722
      }
      const contrasts = new Map()
      for (const node of document.querySelectorAll(
        '.content :is(h1,h2,h3,h4,p,span,dt,dd,strong,button,label,code),.el-message-box span,.el-select-dropdown__item span',
      )) {
        const rect = node.getBoundingClientRect()
        if (
          !rect.width ||
          !rect.height ||
          rect.top >= innerHeight ||
          rect.bottom <= 0 ||
          !Array.from(node.childNodes).some((n) => n.nodeType === 3 && n.textContent.trim())
        )
          continue
        let bg = 'rgba(0, 0, 0, 0)'
        for (let parent = node; parent && bg === 'rgba(0, 0, 0, 0)'; parent = parent.parentElement)
          bg = getComputedStyle(parent).backgroundColor
        const fg = getComputedStyle(node).color
        if (!bg.startsWith('rgb(') || !fg.startsWith('rgb(')) continue
        const a = luminance(fg),
          b = luminance(bg)
        contrasts.set(
          [fg, bg].join('/'),
          Number(((Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05)).toFixed(3)),
        )
      }
      return {
        contrast: Object.fromEntries(contrasts),
        overflow,
        scroll: area.scrollTop,
        visible: area.clientHeight,
        height: area.scrollHeight,
        focus: document.activeElement.tagName,
      }
    })
    for (const [pair, value] of Object.entries(metrics.contrast))
      if (value < 4.5) error([file, pair, value])
    if (metrics.overflow.length) error([file, metrics.overflow])
    if (anchor === 'bottom')
      expect(metrics.height - metrics.scroll - metrics.visible).toBeLessThanOrEqual(1)
    await page.screenshot({ path: out + '/' + file, animations: 'disabled', fullPage: true })
    report.screenshots.push({
      file,
      path: page.url().slice(origin.length),
      viewport,
      state: label,
      source: 'NG3 合成数据与模拟响应',
      at: new Date().toISOString(),
      ...metrics,
    })
  }
  async function check(name, fn) {
    try {
      await fn()
      report.checks.push([width, name])
    } catch (e) {
      error([name, e.message])
      console.error(width, name, e.message)
    } finally {
      gate?.resolve()
    }
  }
  async function confirm(trigger, label, accept) {
    await trigger.focus()
    await key('Enter')
    const dialog = el('.el-message-box')
    await expect(dialog).toHaveCSS('opacity', '1')
    await expect(dialog.locator(':focus')).toHaveCount(1)
    await shot(label)
    if (accept) await dialog.getByRole('button', { name: accept }).click()
    else await key('Escape')
    await expect(dialog).toBeHidden()
    if (!accept) await expect(trigger).toBeFocused()
  }
  if (width === 390 || width === 1440) {
    await check('岗位列表与技能', async () => {
      await open('/positions', 'loading', el('.skeleton'))
      await shot('positions-loading')
      gate.resolve()
      const first = id('position-detail-1')
      await first.waitFor()
      await first.hover()
      await shot('positions')
      await first.click()
      await expect(el('.skill-row')).toHaveCount(3)
      await expect(el('.skill-row').first()).toContainText('权重 45.0%')
      await shot('position-detail')
      await shot('position-skills', el('.weight-card'))
      await shot('position-end', 'bottom')
      await id('detail-start').click()
      await expect(page).toHaveURL(/setup\?positionId=1/)
      await expect(id('setup-submit')).toBeEnabled()
    })
    await check('岗位空态和禁用', async () => {
      await open('/positions', 'no-positions', page.getByText('暂无可面试岗位'))
      await shot('positions-empty')
      await open('/positions/2', 'ready', el('.weight-card__empty'))
      await expect(el('.explain-card__cta')).toBeDisabled()
      await shot('position-disabled', 'bottom')
    })
    await check('选择岗位、拖放、上传锁与配额', async () => {
      await open('/resumes', 'empty', id('resume-empty'))
      const zone = el('.drop-zone')
      await expect(id('resume-upload-submit')).toBeDisabled()
      await shot('upload')
      await shot('resumes-empty', 'bottom')
      await page.getByRole('button', { name: '上传第一份简历' }).click()
      await expect(zone).toBeFocused()
      await el('.upload-panel__select').click()
      await page.getByRole('option').first().click()
      await expect(el('.el-select-dropdown')).toBeHidden()
      await el('.upload-panel__select').click()
      await expect(page.getByRole('option').first()).toHaveAttribute('aria-selected', 'true')
      await shot('position-select')
      await key('Escape')
      await expect(el('.el-select-dropdown')).toBeHidden()
      await el('#resume-position').focus()
      await key('Tab')
      await expect(zone).toBeFocused()
      await expect(zone).toHaveCSS('outline-style', 'solid')
      const [chooser] = await Promise.all([page.waitForEvent('filechooser'), zone.press('Enter')])
      await chooser.setFiles({
        name: '旧格式.doc',
        mimeType: 'application/msword',
        buffer: Buffer.from('test'),
      })
      await expect(id('resume-file-error')).toContainText('.docx')
      await shot('format-error', zone)
      const dataTransfer = await page.evaluateHandle((name) => {
        const transfer = new DataTransfer()
        transfer.items.add(new File(['合成示例'], name, { type: 'text/markdown' }))
        return transfer
      }, fileName)
      await zone.dispatchEvent('dragenter', { dataTransfer })
      await zone.dispatchEvent('dragover', { dataTransfer })
      await expect(zone).toContainText('松开')
      await shot('drag')
      await zone.dispatchEvent('drop', { dataTransfer })
      await expect(id('resume-selected-file')).toContainText(fileName)
      await id('resume-upload-submit').click()
      await expect(id('resume-upload-input')).toBeDisabled()
      await expect(id('resume-upload-submit')).toBeDisabled()
      await shot('uploading', zone)
      gate.resolve()
      await id('resume-quota-error').waitFor()
      await shot('quota', zone)
      const close = id('resume-quota-error').getByRole('button', { name: '关闭提示' })
      const title = await id('resume-quota-error')
        .getByText('简历保留数量已达上限', { exact: false })
        .boundingBox()
      expect(title.x + title.width).toBeLessThan((await close.boundingBox()).x)
      await id('resume-quota-action').click()
      await expect(id('resume-list')).toBeInViewport()
      await close.focus()
      await key('Enter')
      await expect(id('resume-quota-error')).toBeHidden()
    })
    await check('默认、删除取消和分页', async () => {
      await open('/resumes', 'ready', id('resume-card'))
      const card = id('resume-card').first()
      await expect(card.getByTestId('resume-action-active')).toBeDisabled()
      await shot('resumes', id('resume-list'))
      await shot('resumes-states', id('resume-card').nth(1))
      await confirm(card.getByTestId('resume-action-delete'), 'delete')
      await shot('pagination', 'bottom')
      await el('.btn-next').click()
      await expect(page).toHaveURL(/page=2/)
      await expect(id('resume-card')).toHaveCount(1)
      await shot('page-two', 'bottom')
    })
    await check('失败分类与重分析', async () => {
      await open('/resumes/1', 'parse', id('resume-failure'))
      await expect(id('resume-reupload')).toContainText('文本型文件')
      await shot('parse-failed', 'bottom')
      await open('/resumes/1', 'ai', id('resume-failure'))
      await expect(id('resume-failure')).toContainText('[AI]')
      await shot('ai-failed', 'bottom')
      await confirm(id('resume-reanalyze'), 'reanalyze', '重新分析')
      await id('resume-analysis-progress').waitFor()
      await shot('processing', 'bottom')
    })
    await check('资料编辑、恢复、失败与保存', async () => {
      await open('/profile', 'ready', id('profile-realname'))
      await shot('profile')
      await id('profile-realname').fill('修改示例')
      await shot('editing', id('profile-form'))
      await id('profile-reset').click()
      await expect(id('profile-realname')).toHaveValue(student.realName)
      state = 'save-error'
      await id('profile-major').fill('计算机科学')
      await id('profile-save-bottom').click()
      await el('.settings-feedback').waitFor()
      await shot('save-error', 'bottom')
      state = 'saved'
      await id('profile-save').click()
      await expect(id('profile-account')).toContainText('计算机科学')
      await expect(id('profile-save')).toBeDisabled()
      await shot('saved', id('profile-account'))
    })
    await check('聊天服务、校验和清除', async () => {
      await open('/profile/ai-config', 'empty', id('ai-config-status'))
      await expect(id('embedding-config')).toHaveCount(0)
      await shot('chat-empty')
      await id('ai-config-url').fill('invalid')
      await el('.el-form-item__error').waitFor()
      await expect(id('ai-config-save')).toBeDisabled()
      await shot('validation')
      await open('/profile/ai-config', 'load-error', id('ai-config-status'))
      await expect(id('ai-config-status')).toContainText('加载失败')
      await shot('chat-load-error', 'bottom')
      await open('/profile/ai-config', 'ready', id('ai-config-summary'))
      await expect(id('ai-config-summary')).toContainText(chat.apiKeyMasked)
      await expect(id('ai-config-key')).toHaveValue('')
      await expect(id('ai-config-key')).toHaveAttribute('type', 'password')
      await shot('chat')
      await id('ai-config-test').click()
      await expect(id('ai-config-test')).toBeDisabled()
      await shot('chat-testing', id('ai-config-form'))
      gate.resolve()
      await expect(id('ai-config-test-result')).toContainText('连接超时')
      await shot('chat-failed', 'bottom')
      await confirm(id('ai-config-delete'), 'clear')
    })
    await check('管理员向量配置与恢复', async () => {
      await open('/profile/ai-config', 'admin-empty', id('embedding-url'))
      await expect(id('embedding-test')).toBeDisabled()
      await shot('embedding-empty', id('embedding-config'))
      await open('/profile/ai-config', 'admin', id('embedding-url'))
      await expect(id('embedding-config')).toContainText(vector.apiKeyMasked)
      await expect(id('embedding-key')).toHaveValue('')
      await expect(id('embedding-key')).toHaveAttribute('type', 'password')
      await shot('embedding', id('embedding-config'))
      await id('embedding-test').click()
      await expect(id('embedding-test')).toBeDisabled()
      await shot('embedding-testing', 'bottom')
      gate.resolve()
      await expect(id('embedding-test-result')).toContainText('维度')
      await shot('embedding-failed', 'bottom')
      await confirm(id('embedding-restore'), 'restore')
    })
  }
  await check('评分、图表、分级折叠与摘要', async () => {
    await open('/resumes/1', 'ready', id('resume-radar').locator('canvas'))
    await page.waitForTimeout(450) // 等待雷达图首次绘制结束
    await shot('overview')
    await shot('score', id('resume-score-panel'))
    await shot('radar', id('resume-radar-panel'))
    const high = id('resume-risk-HIGH').getByRole('button').first()
    await expect(high).toHaveAttribute('aria-expanded', 'true')
    await shot('suggestions', id('resume-suggestions'))
    await high.focus()
    await key('Enter')
    await expect(high).toHaveAttribute('aria-expanded', 'false')
    const low = id('resume-risk-LOW').getByRole('button').first()
    await low.focus()
    await key('Enter')
    await expect(low).toHaveAttribute('aria-expanded', 'true')
    await shot('expanded', low)
    await id('resume-digest').getByRole('button').first().click()
    await expect(el('.digest__project')).toBeVisible()
    await shot('digest', 'bottom')
  })
  await page.close()
}
try {
  // 浏览器文件选择框需要活动页面，按视口依次采集。
  await run(390, 844)
  await run(1440, 900)
  await run(768, 1024)
  await run(1024, 768)
} finally {
  await browser.close()
  writeFileSync(out + '/manifest.json', JSON.stringify(report, null, 2) + '\n')
  console.log(
    report.browser,
    report.screenshots.length,
    'screenshots',
    report.checks.length,
    'checks',
    JSON.stringify(report.errors),
  )
  if (report.errors.length) process.exitCode = 1
}
