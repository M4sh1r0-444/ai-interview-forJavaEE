// 合成响应仅供本地浏览器验收，真实后端检查使用 e2e.sh。
import { readFileSync, mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { chromium, expect } from '@playwright/test'
import { build } from 'vite'
import { positions, skills } from '../ng3/samples.mjs'
import { dashboard, interview, recommendations } from '../ng5/samples.mjs'
import { contrast } from '../ng1/contrast.mjs'

const origin = 'https://ng6.test'
const out = 'docs/screenshots/organic/ng6/admin'
const logs = 'docs/organic/evidence/ng6'
mkdirSync(out, { recursive: true })
mkdirSync(logs, { recursive: true })
const bundle = await build({ logLevel: 'error', build: { write: false } })
const files = new Map(bundle.output.map((f) => [f.fileName, f]))
const createdAt = '2026-12-20T09:30:00'
const admin = { id: 1, role: 'ADMIN', username: 'admin', realName: '演示管理员', status: 1 }
const rows = positions.map((p, i) => ({
  ...p,
  skills: i ? [] : skills,
  enabled: 1 - i,
  updatedAt: createdAt,
}))
const users = [
  admin,
  ...Array.from({ length: 12 }, (_, i) => ({
    id: i + 2,
    username: 'student_' + (i + 1),
    role: 'STUDENT',
    status: i === 1 ? 0 : 1,
    realName: '练习同学 ' + (i + 1),
    major: '软件工程',
  })),
]
const questions = [
  '缓存过期时，如何避免大量并发请求直接到达数据库？',
  '请举例说明联合索引的最左前缀规则，并分析不同排序字段对查询计划的影响。'.repeat(3),
  '如何定位线程池中的阻塞？',
].map((content, i) => ({
  id: i + 1,
  content,
  positionId: 1,
  type: 'TECHNICAL',
  difficulty: i + 2,
  skillTags: [skills[i].skillCode],
  keyPoints: ['说明设计取舍'],
  deductionPoints: [],
  followupTemplates: [],
  status: i === 2 ? 'DISABLED' : 'ENABLED',
  version: 1,
  updatedAt: createdAt,
}))
const resources = [
  '并发集合的选择与迭代',
  '通过执行计划检查联合索引的使用情况',
  '热点缓存与失效策略',
].map((title, i) => ({
  id: i + 1,
  title,
  skillCode: skills[i].skillCode,
  positionId: 1,
  resourceType: 'ARTICLE',
  difficulty: i + 1,
  enabled: i === 2 ? 0 : 1,
  createdAt,
}))
const report = {
  source: '合成 API，无外部网络请求',
  screenshots: [],
  tables: [],
  contrast: [],
  errors: [],
}
const browser = await chromium.launch({ channel: 'chrome' })
report.browser = browser.version()
async function run(page, w) {
  const zoom = w === 'zoom'
  const cdp = zoom ? await page.context().newCDPSession(page) : null
  const wide = w === 1440
  const phone = w === 390
  const id = (n) => page.getByTestId(n),
    el = (s) => page.locator(s).first()
  page.setDefaultTimeout(4500)
  page.on('pageerror', (e) => report.errors.push(e.message))
  page.on('console', (m) => {
    if (m.type() === 'error') report.errors.push(m.text())
  })
  let conflict = false,
    configured = false,
    task = 0,
    failList = false
  const student = { ...admin, role: 'STUDENT', username: 'sample', realName: '练习同学' }
  await page.addInitScript(
    ({ admin, student }) => {
      const u = location.pathname.startsWith('/admin') ? admin : student
      if (/^\/(positions|admin|interview)/.test(location.pathname))
        localStorage.setItem(
          'ai-interview:auth',
          JSON.stringify({ user: u, token: 'fixture', expiresAt: Date.now() + 600000 }),
        )
    },
    { admin, student },
  )
  await page.routeWebSocket(/.*/, () => {})
  await page.route('**/*', async (r) => {
    const req = r.request(),
      url = new URL(req.url()),
      path = url.pathname
    if (url.origin !== origin) throw Error('意外网络请求')
    const reply = (data, code = 0, message = '') => r.fulfill({ json: { code, data, message } })
    const list = (data) => {
      const page = Number(url.searchParams.get('page') || 1),
        size = Number(url.searchParams.get('size') || 10)
      return reply({
        page,
        size,
        total: data.length,
        pages: Math.ceil(data.length / size),
        records: data.slice((page - 1) * size, page * size),
      })
    }
    if (path === '/api/users/me') return reply(page.url().includes('/admin/') ? admin : student)
    if (process.argv.includes('playback') && path.startsWith('/api/')) {
      if (path === '/api/interviews/7' || path.endsWith('/report')) return reply(interview('audio'))
      if (path.endsWith('/messages'))
        return reply([{ id: 9, roundNo: 0, speaker: 'USER', audioPath: 'fixture.wav' }])
      if (path.endsWith('/recommendations')) return reply(recommendations)
      if (path.endsWith('/messages/9/audio')) {
        // 两秒 8 kHz 单声道 PCM，交给浏览器实际解码并等待自然结束。
        const wav = Buffer.alloc(44 + 32000)
        wav.write('RIFF')
        wav.writeUInt32LE(wav.length - 8, 4)
        wav.write('WAVEfmt ', 8)
        wav.writeUInt32LE(16, 16)
        wav.writeUInt16LE(1, 20)
        wav.writeUInt16LE(1, 22)
        wav.writeUInt32LE(8000, 24)
        wav.writeUInt32LE(16000, 28)
        wav.writeUInt16LE(2, 32)
        wav.writeUInt16LE(16, 34)
        wav.write('data', 36)
        wav.writeUInt32LE(32000, 40)
        for (let i = 0; i < 16000; i++)
          wav.writeInt16LE(512 * Math.sin((i * Math.PI * 440) / 4000), 44 + i * 2)
        return r.fulfill({ contentType: 'audio/wav', body: wav })
      }
    }
    if (process.argv.includes('missing')) {
      if (path === '/api/positions') return reply(null, 50001, '服务暂时不可用，请重试。')
      if (path === '/api/positions/1') return reply(null, 40401, '岗位不存在')
    }
    if (path === '/api/positions') return reply(positions)
    if (path === '/api/positions/1') return reply(positions[0])
    if (path === '/api/positions/1/skills') return reply(skills)
    if (path.startsWith('/api/admin/')) {
      const key = path.slice(11)
      if (key === 'dashboard') return reply(dashboard)
      if (key === 'positions') return list(rows)
      if (key === 'positions/1') return reply(rows[0])
      if (key === 'questions/1') {
        conflict = true
        return reply(null, 40003, '数据已被他人修改')
      }
      if (key === 'questions')
        return list(
          conflict
            ? [{ ...questions[0], version: 2, content: '缓存过期后，如何限制数据库的并发读取？' }]
            : questions,
        )
      if (key === 'resources') return list(resources)
      if (key === 'users') return failList ? reply(null, 50001, '用户列表暂时不可用') : list(users)
      if (key === 'knowledge')
        return reply({
          ...req.postDataJSON(),
          id: 28,
          createdAt,
          indexJobId: configured ? 8 : null,
        })
      if (key === 'knowledge/vector/rebuild')
        return reply(null, 10012, '系统维护中，已有全量任务正在运行。请稍后再试。')
      if (key.endsWith('/retry')) {
        task = 4
        return reply({ jobId: 8, status: 'QUEUED' })
      }
      if (key.endsWith('/99')) return reply(null, 40401, '索引任务不存在')
      if (key.endsWith('/8'))
        return reply({
          jobId: 8,
          jobType: 'UPSERT',
          status: ['QUEUED', 'RUNNING', 'RUNNING', 'FAILED', 'SUCCEEDED'][task],
          scanCompleted: task >= 2,
          total: task === 0 ? 0 : 8,
          succeeded: [0, 1, 3, 7, 8][task],
          skipped: 0,
          failed: task === 3 ? 1 : 0,
          retryWait: 0,
          errorSummary: task === 3 ? '向量服务暂时不可用，请重试失败任务。' : null,
        })
    }
    if (path === '/favicon.svg')
      return r.fulfill({ contentType: 'image/svg+xml', body: readFileSync('public/favicon.svg') })
    const name = req.resourceType() === 'document' ? 'index.html' : path.slice(1)
    const f = files.get(name)
    if (!f) {
      report.errors.push(path)
      return r.abort()
    }
    return r.fulfill({
      body: f.type === 'chunk' ? f.code : f.source,
      contentType: name.endsWith('.html')
        ? 'text/html; charset=utf-8'
        : name.endsWith('.css')
          ? 'text/css'
          : 'application/javascript',
    })
  })
  async function open(path, ready) {
    await page.goto(origin + path)
    await expect(ready).toBeVisible()
    await page.waitForTimeout(380)
  }
  async function snap(name, target) {
    if (target) await target.evaluate((e) => e.scrollIntoView({ block: 'center' }))
    await page.waitForTimeout(250)
    const file = w + '-' + name + '.png'
    const m = await page.evaluate(() => {
      const excess = [
        document.documentElement,
        ...document.querySelectorAll(
          '.content,.page-container,.admin-page,.glass-panel,.admin-toolbar,.pagination-bar,.el-dialog,.el-overlay-dialog,.admin-row-actions,.el-form-item,.skill-weights-editor__row,.index-job,.knowledge-lookup,.admin-dialog-footer,.el-message-box',
        ),
      ]
        .filter((e) => e.clientWidth && e.scrollWidth > e.clientWidth + 1)
        .map((e) => [e.className, e.scrollWidth - e.clientWidth])
      return {
        width: innerWidth,
        height: innerHeight,
        dpr: devicePixelRatio,
        scroll: document.querySelector('.content')?.scrollTop,
        excess,
      }
    })
    if (m.excess.length) report.errors.push([file, m.excess])
    if (zoom) {
      expect(m.dpr).toBe(2)
      expect(m.width).toBe(720)
    }
    if (cdp) {
      // Chrome 页面缩放时 Playwright 的默认裁剪框只捕获左上角，直接读取整张合成画面。
      const { data } = await cdp.send('Page.captureScreenshot', { format: 'png' })
      const png = Buffer.from(data, 'base64')
      expect(png.readUInt32BE(16)).toBe(m.width * m.dpr)
      expect(Math.abs(png.readUInt32BE(20) - m.height * m.dpr)).toBeLessThanOrEqual(1)
      writeFileSync(out + '/' + file, png)
    } else await page.screenshot({ path: out + '/' + file, animations: 'disabled' })
    report.screenshots.push({
      file,
      ...m,
      route: page.url().slice(origin.length),
      at: new Date().toISOString(),
    })
  }
  async function sample(selector, label, mode = 'text') {
    const colors = await el(selector).evaluate((node, mode) => {
      const ctx = document.createElement('canvas').getContext('2d')
      const paint = (c) => {
        ctx.fillStyle = c
        ctx.fillRect(0, 0, 1, 1)
      }
      const rgb = () => [...ctx.getImageData(0, 0, 1, 1).data].slice(0, 3)
      const s = getComputedStyle(node),
        stack = []
      for (let p = mode === 'text' ? node : node.parentElement; p; p = p.parentElement)
        stack.unshift(getComputedStyle(p).backgroundColor)
      stack.forEach(paint)
      const bg = rgb()
      if (mode === 'focus' && s.outlineStyle === 'none') throw Error('缺少焦点')
      paint(
        mode === 'focus'
          ? s.outlineColor
          : mode === 'edge'
            ? s.boxShadow.match(/rgba?\([^)]+\)/)[0]
            : s.color,
      )
      return { bg, fg: rgb(), size: s.fontSize }
    }, mode)
    const ratio = contrast(colors.fg, colors.bg)
    report.contrast.push({ w, label, mode, ...colors, ratio })
    if (ratio < (mode === 'text' ? 4.5 : 3)) report.errors.push([w, label, ratio])
  }
  if (process.argv.includes('jobs')) return knowledge()
  if (process.argv.includes('playback')) {
    const replay = id('evidence-replay-0')
    await open('/interview/7/report', replay)
    await replay.click()
    await expect(replay).toContainText('回放中')
    await snap('playing', replay)
    await expect(replay).toHaveText('回放')
    await expect(page.getByRole('alert')).toHaveCount(0)
    await snap('ended', replay)
    return
  }
  if (process.argv.includes('missing')) {
    await open('/positions', page.getByText('岗位列表加载失败', { exact: true }))
    await snap('student-error')
    await open('/positions/1', page.getByText('岗位不存在或已停用'))
    await snap('student-missing')
    return
  }
  if (process.argv.includes('editor')) {
    await open('/admin/questions', id('question-edit-1'))
    await id('question-add').click()
    await snap('question-add', id('question-form-content'))
    await id('question-form-key-points-input').fill(Array(11).fill('示例得分点').join('\n'))
    await expect(el('.json-array-editor__error')).toBeVisible()
    await snap('array-error', id('question-form-key-points'))
    await page.keyboard.press('Escape')
    await expect(id('question-dialog')).not.toBeVisible()
    await id('question-edit-1').click()
    await snap('question-edit', id('question-form-content'))
    await snap('question-bottom', id('question-form-submit'))
    await id('question-form-submit').click()
    await expect(id('question-conflict-dialog')).toBeVisible()
    await snap('conflict', id('question-conflict-dialog'))
    return
  }
  if (phone || wide || zoom) {
    for (const route of ['login', 'register']) {
      await open('/' + route, el('form'))
      await el('form input').focus()
      await page.keyboard.press('Tab')
      await el('form button[type=submit]').press('Enter')
      await expect(el('.el-form-item__error')).toBeVisible()
      await snap(route + '-validation', el('form'))
    }
  }
  if (w === 768 || w === 1024 || zoom || w === 320) {
    await open('/positions', id('position-detail-1'))
    await snap('student-positions')
    await open('/positions/1', el('.weight-card'))
    await snap('student-detail', el('.weight-card'))
  }
  await open('/admin/dashboard', el('.dashboard-trend canvas'))
  await snap('dashboard')
  if (phone || zoom) await snap('trend', el('.dashboard-trend'))
  if (w === 320) {
    await page.context().setOffline(true)
    await page.addStyleTag({
      content: '* {font-family: "UnavailableFontNG6", system-ui, sans-serif !important}',
    })
    await snap('offline-fallback')
    await page.context().setOffline(false)
  }
  for (const name of ['positions', 'questions', 'resources', 'users']) {
    await open('/admin/' + name, el('tbody tr'))
    if (wide || phone || w === 1024 || name === 'positions') await snap(name)
    const wrap = el('.admin-table .el-scrollbar__wrap'),
      cell = el('tbody .el-table-fixed-column--right')
    const before = await cell.boundingBox()
    await wrap.focus()
    await page.keyboard.press('ArrowRight')
    await page.waitForTimeout(180)
    const keyboard = await wrap.evaluate((e) => e.scrollLeft)
    await wrap.evaluate((e) => {
      e.scrollLeft = e.scrollWidth
    })
    await page.waitForTimeout(140)
    const after = await cell.boundingBox()
    const metrics = await wrap.evaluate((e) => ({
      max: e.scrollWidth - e.clientWidth,
      scroll: e.scrollLeft,
    }))
    const bg = await cell.evaluate((e) => getComputedStyle(e).backgroundColor)
    report.tables.push({ w, name, keyboard, ...metrics, before, after, bg })
    if (
      metrics.max > 1 &&
      (!keyboard ||
        Math.abs(metrics.scroll - metrics.max) > 1 ||
        ((phone || w === 320) && Math.abs(before.x - after.x - metrics.max) > 1) ||
        ((w >= 768 || zoom) && Math.abs(before.x - after.x) > 1) ||
        after.x < 0 ||
        after.x + after.width > (zoom ? 720 : w) + 1 ||
        bg === 'rgba(0, 0, 0, 0)')
    )
      report.errors.push([w, name, '横滚或固定列'])
    if (metrics.max > 1 && (phone || name === 'positions' || name === 'questions'))
      await snap(name + '-right', cell)
    if (name === 'positions' && (phone || wide || w === 320 || zoom)) {
      await el('.admin-row-actions button:last-child').click()
      await snap('detail', id('position-view-dialog'))
      await page.keyboard.press('Escape')
      await expect(id('position-view-dialog')).not.toBeVisible()
      await id('position-edit-1').press('Enter')
      await expect(id('position-dialog')).toBeVisible()
      await expect
        .poll(() => id('position-dialog').evaluate((e) => e.contains(document.activeElement)))
        .toBe(true)
      await snap('edit', id('skill-row-0'))
      await id('skill-row-1-code').fill('JAVA')
      await expect(id('position-form-submit')).toBeDisabled()
      await snap('duplicate', id('position-form-submit'))
      await page.keyboard.press('Escape')
      await expect(id('position-dialog')).not.toBeVisible()
      await expect(id('position-edit-1')).toBeFocused()
      if (wide) {
        await id('position-add').click()
        await snap('add', id('position-dialog'))
      }
    }
    if (name === 'questions' && (phone || wide)) {
      await sample('thead th', '表头')
      await sample('tbody td', '单元格')
      await sample('tbody .el-tag', '难度')
      await sample('[data-testid=question-delete-1]', '删除')
      await id('question-filter-position').click()
      await expect(page.getByRole('option').first()).toBeVisible()
      await snap('filter')
      await page.keyboard.press('Escape')
      await id('question-delete-1').click()
      await snap('delete', el('.el-message-box'))
      await page.keyboard.press('Escape')
      await id('question-edit-1').click()
      await snap('question-edit', id('question-form-content'))
      await snap('question-bottom', id('question-form-submit'))
      await id('question-form-submit').click()
      await expect(id('question-conflict-dialog')).toBeVisible()
      await snap('conflict', id('question-conflict-dialog'))
    }
    if (name === 'resources' && (phone || wide)) {
      await id('resource-delete-1').click()
      await snap('unpublish', el('.el-message-box'))
      await page.keyboard.press('Escape')
      await id('resource-edit-1').click()
      await snap('resource-edit', id('resource-form-title'))
      await page.keyboard.press('Escape')
      await expect(id('resource-dialog')).not.toBeVisible()
      await id('resource-add').click()
      await id('resource-form-url').fill('invalid')
      await id('resource-form-submit').click()
      await expect(el('.el-form-item__error')).toBeVisible()
      await snap('resource-errors', id('resource-form-url'))
    }
    if (name === 'users' && (phone || wide)) {
      await expect(id('user-status-1')).toHaveClass(/is-disabled/)
      await id('user-status-2').click()
      await snap('disable', el('.el-message-box'))
      await page.keyboard.press('Escape')
      await el('.btn-next').click()
      await expect(id('user-status-12')).toBeVisible()
      await snap('page2', id('pagination'))
      failList = true
      await id('user-search').press('Enter')
      await expect(el('.error-state')).toBeVisible()
      await snap('error', el('.error-state'))
    }
  }
  await open('/admin/positions/1/weights', id('weights-save'))
  await snap('weights')
  const field = id('score-content-technical').locator('input')
  await field.fill('0.88')
  await field.press('Tab')
  await expect(id('weights-save')).toBeDisabled()
  await snap('weights-invalid', id('score-sum-content'))
  await snap('weights-bottom', id('weights-save'))
  if (wide || phone) {
    await sample('.score-weight-group__error', '合计错误')
    await sample('[data-testid=weights-save]', '禁用保存')
  }
  await knowledge()
  async function knowledge() {
    await open('/admin/knowledge', id('knowledge-submit'))
    await snap('knowledge')
    await id('knowledge-submit').click()
    await expect(el('.el-form-item__error')).toBeVisible()
    await snap('validation', el('.knowledge-keyword-preview'))
    if (!wide && !phone) return
    await sample('.knowledge-panel-head p', '正文')
    await sample('.el-form-item__error', '表单错误')
    await sample('.knowledge-form .el-input__wrapper', '输入边界', 'edge')
    await id('knowledge-form-title').focus()
    await page.waitForTimeout(300)
    await sample('.knowledge-form .el-input__wrapper', '输入焦点', 'focus')
    await snap('focus', id('knowledge-form-title'))
    await id('knowledge-rebuild').click()
    await snap('rebuild', el('.el-message-box'))
    await page.keyboard.press('Escape')
    for (const enabled of [false, true]) {
      configured = enabled
      await id('knowledge-form-title').fill('缓存一致性')
      await id('knowledge-form-content').fill(
        '缓存更新应考虑并发写入、事务回滚以及缓存失效的时机。',
      )
      await id('knowledge-form-keywords').fill('缓存,事务')
      await id('knowledge-form-skills').click()
      await page.getByRole('option').first().click()
      await page.keyboard.press('Escape')
      await id('knowledge-submit').click()
      await expect(
        id(enabled ? 'knowledge-index-job' : 'knowledge-index-not-configured'),
      ).toBeVisible()
      if (!enabled) {
        await snap('unconfigured', id('knowledge-success'))
        await expect(el('.el-message')).not.toBeVisible()
      }
    }
    const job = id('knowledge-index-job')
    for (const [index, label] of ['排队', '正在扫描', '37%', '索引失败'].entries()) {
      task = index
      await expect(job).toContainText(label)
      if (index === 3) {
        await expect(job.getByRole('heading')).toContainText('索引失败')
        await expect(id('knowledge-index-retry')).toBeVisible()
      }
      if (index < 2) await expect(job).not.toContainText('%')
      await snap('job-' + index, job)
    }
    await id('knowledge-index-retry').click()
    await expect(job).toContainText('索引完成')
    await snap('retried', job)
    await id('knowledge-vector-rebuild').click()
    await expect(el('.knowledge-vector-card')).toContainText('维护')
    await el('#index-job-id').fill('99')
    await id('knowledge-vector-lookup').click()
    await expect(el('.knowledge-vector-card')).toContainText('索引任务不存在')
    await snap('maintenance', el('.knowledge-vector-card'))
  }
}
const profile = mkdtempSync(tmpdir() + '/ng6-zoom-')
try {
  mkdirSync(profile + '/Default')
  writeFileSync(
    profile + '/Default/Preferences',
    JSON.stringify({ partition: { default_zoom_level: { x: Math.log(2) / Math.log(1.2) } } }),
  )
  for (const [w, h] of [
    [1440, 900],
    [390, 844],
    [1024, 768],
    [320, 720],
    [768, 1024],
    ['zoom', 0],
  ]) {
    if (process.argv.length > 2 && !process.argv.slice(2).includes(String(w))) continue
    const ctx =
      w === 'zoom'
        ? await chromium.launchPersistentContext(profile, {
            channel: 'chrome',
            viewport: null,
            args: ['--window-size=1440,990'],
          })
        : await browser.newContext({
            viewport: { width: w, height: h },
            reducedMotion: w === 390 ? 'reduce' : 'no-preference',
          })
    const page = ctx.pages()[0] ?? (await ctx.newPage())
    try {
      await run(page, w)
      console.log(w, '完成')
    } catch (e) {
      console.error(w, e)
      report.errors.push([w, String(e)])
      await page.screenshot({ path: tmpdir() + '/ng6-fail-' + w + '.png' })
    } finally {
      await ctx.close()
    }
  }
} finally {
  await browser.close()
  rmSync(profile, { recursive: true, force: true })
  const scope =
    ['playback', 'missing', 'editor', 'jobs', 'zoom'].find((name) => process.argv.includes(name)) ??
    'browser'
  writeFileSync(logs + '/' + scope + '.json', JSON.stringify(report, null, 2) + '\n')
  console.log(report.screenshots.length, '截图', report.errors)
  if (report.errors.length) process.exitCode = 1
}
