// 在 frontend 执行 node scripts/ng5/browser.mjs。构建当前源码，所有 API/WS 使用本地脱敏夹具。
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs'
import { chromium, expect } from '@playwright/test'
import { build } from 'vite'
import { positions, skills, detail } from '../ng3/samples.mjs'
import { growth, recommendations, history, dashboard, interview } from './samples.mjs'

const origin = 'https://ng5.test',
  out = 'docs/screenshots/organic/ng5'
mkdirSync(out, { recursive: true })
const bundle = await build({ logLevel: 'error', build: { write: false } })
const files = new Map(bundle.output.map((f) => [f.fileName, f]))
const browser = await chromium.launch({ channel: 'chrome' })
const manifest = {
  browser: browser.version(),
  source: '本地合成 API、WS，真实 Vue 与 ECharts Canvas',
  screenshots: [],
  checks: [],
  errors: [],
}
async function run(width, height) {
  const viewport = { width, height },
    reducedMotion = width === 390 ? 'reduce' : 'no-preference'
  const page = await browser.newPage({
    viewport,
    reducedMotion,
    locale: 'zh-CN',
    timezoneId: 'Asia/Shanghai',
    serviceWorkers: 'block',
  })
  page.setDefaultTimeout(5000)
  let state,
    pending = false
  const error = (message) => manifest.errors.push([width, state, message])
  page.on('pageerror', (e) => error(e.message))
  page.on('console', (m) => {
    if (m.type() === 'error' || m.text().includes('[echart]')) error(m.text())
  })
  const user = { id: 10, role: 'STUDENT', status: 1, realName: '练习同学', username: 'ng5_student' }
  await page.addInitScript((u) => {
    u.role = location.pathname.startsWith('/admin') ? 'ADMIN' : 'STUDENT'
    localStorage.setItem(
      'ai-interview:auth',
      JSON.stringify({ user: u, token: 'synthetic', expiresAt: Date.now() + 600000 }),
    )
  }, user)
  await page.routeWebSocket(/.*/, () => {})
  await page.route('**/*', async (route) => {
    const req = route.request(),
      url = new URL(req.url()),
      path = url.pathname
    if (url.origin === origin) {
      if (path.startsWith('/api/')) {
        const answer = (data) => route.fulfill({ json: { code: 0, data } })
        if (path === '/api/users/me')
          return answer({ ...user, role: state === 'dashboard' ? 'ADMIN' : 'STUDENT' })
        if (path === '/api/positions') return answer(positions)
        if (path.endsWith('/skills')) return answer(skills)
        if (path === '/api/interviews/7') return answer(interview(state))
        if (path.endsWith('/report')) {
          if (pending) return route.fulfill({ json: { code: 10004, message: '报告准备中' } })
          if (state === 'error')
            return route.fulfill({
              json: { code: 50001, message: '报告暂时不可用，请稍后重试。', traceId: 'ng5-sample' },
            })
          return answer(interview(state))
        }
        if (path.endsWith('/messages'))
          return answer([{ id: 9, roundNo: 0, speaker: 'USER', audioPath: 'sample.webm' }])
        if (path.endsWith('/growth'))
          return answer(state === 'growth-empty' ? [] : growth(state === 'single'))
        if (path.endsWith('/recommendations'))
          return answer(state === 'rec-empty' ? [] : recommendations)
        if (path.endsWith('/history')) {
          const n = Number(url.searchParams.get('page')),
            rows = state === 'history-empty' ? [] : history
          return answer({
            total: rows.length,
            pages: Math.ceil(rows.length / 10),
            page: n,
            size: 10,
            records: rows.slice((n - 1) * 10, n * 10),
          })
        }
        if (path === '/api/admin/dashboard') return answer(dashboard)
        if (path === '/api/resumes/1') return answer(detail('ready'))
        if (path.endsWith('/analysis')) return answer(detail('ready').analysis)
      }
      if (path === '/favicon.svg')
        return route.fulfill({
          contentType: 'image/svg+xml',
          body: readFileSync('public/favicon.svg'),
        })
      const name = req.resourceType() === 'document' ? 'index.html' : path.slice(1),
        file = files.get(name)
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
    error('意外请求 ' + path)
    return route.abort()
  })
  const id = (name) => page.getByTestId(name),
    el = (selector) => page.locator(selector)
  const center = (locator) => locator.evaluate((e) => e.scrollIntoView({ block: 'center' }))
  const settle = () => page.waitForTimeout(450)
  async function open(mode, path, ready) {
    state = mode
    pending = mode === 'pending'
    await page.goto(origin + path)
    await expect(ready).toBeVisible()
    await settle()
  }
  async function snap(name, locator) {
    if (locator) {
      await center(locator)
      await page.waitForTimeout(100)
    }
    const metrics = await page.evaluate(() => {
      const content = document.querySelector('.content')
      const excess = [
        ...document.querySelectorAll(
          '.content,.page-container,.glass-panel,.pagination-bar,.el-collapse-item__header,.rec-card__section,.history-table,.evidence__block',
        ),
      ]
        .filter((e) => e.clientWidth && e.scrollWidth > e.clientWidth + 1)
        .map((e) => [e.className, e.scrollWidth - e.clientWidth])
      return { scroll: content.scrollTop, excess }
    })
    if (metrics.excess.length) error(metrics.excess)
    const file = width + '-' + name + '.png'
    await page.screenshot({ path: out + '/' + file })
    manifest.screenshots.push({
      file,
      viewport,
      reducedMotion,
      route: page.url().slice(origin.length),
      state,
      time: new Date().toISOString(),
      ...metrics,
    })
  }
  const report = '/interview/7/report'
  if (width === 390 || width === 1440) {
    await open('pending', report, id('report-pending'))
    await snap('pending')
    pending = false
    await expect(id('evidence-replay-0')).toBeAttached()
    await expect(id('report-recommendation')).toHaveCount(2)
    await settle()
    state = 'audio'
    await snap('audio')
    await expect(id('score-ring-value')).toHaveCSS('color', 'rgb(72, 104, 94)')
    await expect(el('.dimension-row')).toHaveCount(6)
    await snap('radar', id('radar-chart'))
    await snap('evidence', id('evidence-0'))
    await snap('comparison', id('resume-comparison-card'))
    await snap('report-end', id('report-actions'))
    if (width === 1440) {
      await expect(el('.el-collapse-item.is-active')).toHaveCount(1)
      await page.pdf({
        path: out + '/report-a4.pdf',
        format: 'A4',
        printBackground: true,
        preferCSSPageSize: true,
      })
      await expect(el('.el-collapse-item.is-active')).toHaveCount(1)
      await expect
        .poll(() =>
          el('.radar-chart__canvas').evaluate(
            (e) => e.clientWidth === e.querySelector('canvas').clientWidth,
          ),
        )
        .toBe(true)
    }
    await el('.el-collapse-item__header').nth(1).focus()
    await page.keyboard.press('Enter')
    await expect(el('.el-collapse-item.is-active')).toHaveCount(2)
    await open('error', report, page.getByText('面试报告加载失败', { exact: true }))
    await snap('error')
    await open('sparse', report, page.getByText('暂无可展示的维度', { exact: true }))
    await expect(id('score-ring-value')).toHaveText('—')
    await snap('sparse', id('radar-chart'))
  }
  await open('text', report, el('.radar-chart canvas'))
  await expect(el('.dimension-row')).toHaveCount(5)
  await snap('text')
  if (width !== 1440) await snap('text-radar', id('radar-chart'))
  await open('history', '/history?page=1&size=10', id('history-action-31'))
  await snap('history')
  await snap('pagination', id('pagination'))
  await el('.btn-next').click()
  await expect(id('history-action-21')).toBeVisible()
  await expect(page).toHaveURL(/page=2/)
  await open('growth', '/growth?positionId=1', el('.growth-chart canvas'))
  await snap('growth', el('.growth-chart-panel'))
  const canvas = el('.growth-chart canvas'),
    box = await canvas.boundingBox()
  await page.mouse.move(box.x + box.width * 0.55, box.y + box.height * 0.55)
  await settle()
  const tip = await el('.growth-chart__canvas').innerText()
  for (const value of [
    '2026-12-11 10:05:00',
    'Java 基础',
    '26.0 分',
    '35.0 分',
    '44.0 分',
    '53.0 分',
    '62.0 分',
    '71.0 分',
    '80.0 分',
  ])
    expect(tip).toContain(value)
  manifest.checks.push({ width, tooltip: tip })
  await snap('tooltip')
  await page.mouse.move(0, 0)
  await settle()
  if (width === 390) {
    // 窄屏点击 ECharts 图例下一页，确认翻页后仍可读。
    await page.mouse.click(box.x + box.width / 2 + 120, box.y + 21)
    await settle()
    await snap('legend-page')
  }
  await snap('skills', id('growth-skill-S6'))
  if (width === 1440) {
    await page.setViewportSize({ width: 768, height: 1024 })
    await expect
      .poll(() =>
        canvas.evaluate(
          (e) => e.clientWidth === e.closest('.growth-chart').clientWidth && e.clientWidth < 768,
        ),
      )
      .toBe(true)
    await page.setViewportSize(viewport)
    await expect.poll(() => canvas.evaluate((e) => e.clientWidth)).toBe(box.width)
  }
  if (width === 390 || width === 1440) {
    await open('single', '/growth?positionId=1', canvas)
    await snap('single', el('.growth-chart-panel'))
    for (const [name, path] of [
      ['growth-empty', '/growth?positionId=1'],
      ['history-empty', '/history'],
      ['rec-empty', '/recommendations?positionId=1'],
    ]) {
      await open(name, path, id(name))
      await snap(name)
    }
  }
  await open('recommendations', '/recommendations?positionId=1', id('rec-card-JAVA'))
  await expect(el('.rec-card')).toHaveCount(3)
  await expect(el('.rec-resource__title[href]')).toHaveCount(3)
  await snap('recommendations')
  await el('.rec-retry summary').first().press('Enter')
  await snap('retry', el('.rec-retry').first())
  await snap('next', id('rec-actions'))
  if (width === 390 || width === 1440) {
    await open('resume', '/resumes/1', el('.resume-radar canvas'))
    await snap('resume', id('resume-radar'))
    await open('dashboard', '/admin/dashboard', el('.dashboard-trend canvas'))
    await snap('dashboard', id('dashboard-trend'))
  }
  console.log(width, '完成')
  await page.close()
}
try {
  const results = await Promise.allSettled(
    [
      [1440, 900],
      [390, 844],
      [768, 1024],
      [1024, 768],
    ].map((v) => run(...v)),
  )
  for (const r of results)
    if (r.status === 'rejected') manifest.errors.push(String(r.reason) + ' ' + r.reason.stack)
} finally {
  await browser.close()
  writeFileSync(out + '/manifest.json', JSON.stringify(manifest, null, 2) + '\n')
  console.log(manifest.browser, manifest.screenshots.length, manifest.checks, manifest.errors)
  if (manifest.errors.length) process.exitCode = 1
}
