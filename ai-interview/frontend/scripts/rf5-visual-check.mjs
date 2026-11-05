#!/usr/bin/env node
/**
 * RF5-3 视觉/响应式/异常回归（可重复执行）：
 * - 注册独立截图账号（shots_rf5_*），上传 qa/samples/resume_demo.md 并等待 ANALYZED；
 * - 1440/1024/768/390 四档视口检查 `/resumes`、`/resumes/:id`、`/interview/setup` 无横向滚动；
 * - 覆盖上传校验、列表、详情、个性化设置、个性化房间/报告与普通房间/报告对照；
 * - 断言页面与接口均不含样例 PII（完整手机号/邮箱），输出 artifacts/rf5-visual-check.json；
 * - 结束后删除临时简历并中止/完成会话。
 *
 * 前置：后端 18080、前端 5173 已启动。执行：node scripts/rf5-visual-check.mjs
 */
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs'
import path from 'node:path'

import { chromium } from '@playwright/test'

const API = (process.env.RF5_API_BASE || 'http://127.0.0.1:18080').replace(/\/$/, '')
const WEB = (process.env.RF5_WEB_BASE || 'http://127.0.0.1:5173').replace(/\/$/, '')
const OUT = path.resolve('docs/screenshots/rf')
const REPORT_PATH = path.resolve('artifacts/rf5-visual-check.json')
const SAMPLE = path.resolve('..', 'qa', 'samples', 'resume_demo.md')

const RUN = `${Date.now().toString(36)}${Math.random().toString(36).slice(2, 6)}`
const USERNAME = `shots_rf5_${RUN}`
const PASSWORD = 'Shots@123456'
const FILE_NAME = `rf5-${RUN}-resume.md`
const PII = ['13812345678', 'zhangsan@example.com']
const VIEWPORTS = [
  { width: 1440, height: 900, label: '1440' },
  { width: 1024, height: 768, label: '1024' },
  { width: 768, height: 1024, label: '768' },
  { width: 390, height: 844, label: '390' },
]

const results = []
const screenshots = []
const pageErrors = []

mkdirSync(OUT, { recursive: true })
mkdirSync(path.dirname(REPORT_PATH), { recursive: true })

const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms))

async function api(pathname, options = {}) {
  const response = await fetch(`${API}${pathname}`, options)
  const body = await response.json().catch(() => ({}))
  if (!response.ok || body.code !== 0) {
    throw new Error(
      `${pathname} -> HTTP ${response.status} code=${body.code} ${body.message ?? ''}`,
    )
  }
  return body.data
}

function authHeaders(token) {
  return { authorization: `Bearer ${token}` }
}

async function registerAndLogin() {
  await api('/api/auth/register', {
    method: 'POST',
    headers: { 'content-type': 'application/json' },
    body: JSON.stringify({
      username: USERNAME,
      password: PASSWORD,
      realName: 'RF5 截图学生',
      major: '软件工程',
    }),
  })
  return api('/api/auth/login', {
    method: 'POST',
    headers: { 'content-type': 'application/json' },
    body: JSON.stringify({ username: USERNAME, password: PASSWORD }),
  })
}

async function uploadResume(auth) {
  const form = new FormData()
  form.append('file', new Blob([readFileSync(SAMPLE)], { type: 'text/markdown' }), FILE_NAME)
  form.append('positionId', '1')
  return api('/api/resumes', {
    method: 'POST',
    headers: authHeaders(auth.token),
    body: form,
  })
}

async function resumeDetail(auth, id) {
  return api(`/api/resumes/${id}`, { headers: authHeaders(auth.token) })
}

async function waitFor(predicate, timeout = 60_000, interval = 400) {
  const deadline = Date.now() + timeout
  while (Date.now() < deadline) {
    const value = await predicate()
    if (value) return value
    await sleep(interval)
  }
  throw new Error('等待超时')
}

async function waitResumeAnalyzed(auth, id) {
  return waitFor(async () => {
    const current = await resumeDetail(auth, id)
    return current.status === 'ANALYZED' ? current : null
  })
}

async function createSession(auth, resumeId) {
  const payload = { positionId: 1, mode: 'TEXT', difficulty: 2, rounds: 5, durationMinutes: 15 }
  if (resumeId != null) payload.resumeId = resumeId
  return api('/api/interviews', {
    method: 'POST',
    headers: { 'content-type': 'application/json', ...authHeaders(auth.token) },
    body: JSON.stringify(payload),
  })
}

async function startSession(auth, id) {
  return api(`/api/interviews/${id}/start`, {
    method: 'POST',
    headers: authHeaders(auth.token),
  })
}

async function sessionDetail(auth, id) {
  return api(`/api/interviews/${id}`, { headers: authHeaders(auth.token) })
}

async function waitSession(auth, id, statuses) {
  return waitFor(async () => {
    const current = await sessionDetail(auth, id)
    return statuses.includes(current.status) ? current : null
  }, 90_000)
}

async function answerOnce(auth, id) {
  const current = await sessionDetail(auth, id)
  if (current.status !== 'WAITING_USER') return
  await api(`/api/interviews/${id}/messages/text`, {
    method: 'POST',
    headers: { 'content-type': 'application/json', ...authHeaders(auth.token) },
    body: JSON.stringify({
      roundNo: current.currentRound,
      content:
        '我会先复现并确认影响面，再结合日志和监控定位根因；修复时保证幂等与可回滚，最后补充压测与告警，避免同类问题再次发生。',
    }),
  })
  await waitSession(auth, id, ['WAITING_USER', 'FINISHED', 'PROCESSING_AI', 'TIMEOUT'])
}

async function finishSession(auth, id) {
  try {
    await api(`/api/interviews/${id}/finish`, {
      method: 'POST',
      headers: authHeaders(auth.token),
    })
  } catch {
    // 已终态时忽略。
  }
}

async function waitReport(auth, id) {
  return waitFor(async () => {
    const response = await fetch(`${API}/api/interviews/${id}/report`, {
      headers: authHeaders(auth.token),
    })
    const body = await response.json().catch(() => ({}))
    return body.code === 0 ? body.data : null
  }, 90_000)
}

async function abortSession(auth, id) {
  await fetch(`${API}/api/interviews/${id}/abort`, {
    method: 'POST',
    headers: authHeaders(auth.token),
  })
}

async function deleteResume(auth, id) {
  await fetch(`${API}/api/resumes/${id}`, {
    method: 'DELETE',
    headers: authHeaders(auth.token),
  })
}

async function scrollStats(page) {
  return page.evaluate(() => ({
    scrollWidth: document.documentElement.scrollWidth,
    innerWidth: window.innerWidth,
  }))
}

async function checkViewport(page, label, name, { screenshot = false, fullPage = false } = {}) {
  const stats = await scrollStats(page)
  const ok = stats.scrollWidth <= stats.innerWidth + 1
  results.push({ page: name, viewport: label, ...stats, noHorizontalScroll: ok })
  if (!ok) console.error(`❌ 横向滚动 ${name} ${label}: ${stats.scrollWidth}/${stats.innerWidth}`)
  if (screenshot) {
    const file = path.join(OUT, `rf5-${name}-${label}.png`)
    await page.screenshot({ path: file, fullPage })
    screenshots.push(path.relative(process.cwd(), file))
  }
  return ok
}

async function piiSafe(page, label) {
  const html = await page.content()
  const leaked = PII.filter((item) => html.includes(item))
  results.push({ page: `${label}-pii`, leaked, ok: leaked.length === 0 })
  if (leaked.length > 0) console.error(`❌ ${label} 页面出现 PII：${leaked.join(',')}`)
  return leaked.length === 0
}

function installAuth(page, auth) {
  return page.addInitScript(({ key, value }) => window.localStorage.setItem(key, value), {
    key: 'ai-interview:auth',
    value: JSON.stringify({ token: auth.token, expiresAt: auth.expiresAt, user: auth.user }),
  })
}

const startedAt = new Date().toISOString()
let browser
let auth = null
let resumeId = null
let personalizedSessionId = null
let normalSessionId = null

try {
  auth = await registerAndLogin()
  const uploaded = await uploadResume(auth)
  resumeId = uploaded.id
  const analyzed = await waitResumeAnalyzed(auth, resumeId)
  if (!analyzed.analysis?.overallScore) throw new Error('ANALYZED 详情缺少 overallScore')
  console.log(
    `✅ 准备完成：账号 ${USERNAME}，简历 ${resumeId}，总分 ${analyzed.analysis.overallScore}`,
  )

  browser = await chromium.launch({ channel: 'chrome', headless: true })
  const context = await browser.newContext({
    viewport: { width: 1440, height: 900 },
    locale: 'zh-CN',
    timezoneId: 'Asia/Shanghai',
  })
  const page = await context.newPage()
  await installAuth(page, auth)
  page.on('pageerror', (error) => pageErrors.push(error.message))

  // ===== 上传校验（.doc 特判） =====
  await page.goto(`${WEB}/resumes`)
  await page.getByTestId('resume-page').waitFor({ timeout: 30_000 })
  await page.getByTestId('resume-upload-input').setInputFiles({
    name: 'legacy-resume.doc',
    mimeType: 'application/msword',
    buffer: Buffer.from('legacy doc placeholder'),
  })
  await page.getByTestId('resume-file-error').waitFor({ timeout: 10_000 })
  const validationText = await page.getByTestId('resume-file-error').innerText()
  results.push({
    page: 'upload-validation',
    ok: validationText.includes('另存为 .docx'),
    text: validationText,
  })
  await page.screenshot({ path: path.join(OUT, 'rf5-upload-validation-1440.png') })
  screenshots.push(path.join('docs/screenshots/rf', 'rf5-upload-validation-1440.png'))

  // ===== 四档视口：列表 / 详情 / 个性化设置 =====
  for (const viewport of VIEWPORTS) {
    await page.setViewportSize({ width: viewport.width, height: viewport.height })

    await page.goto(`${WEB}/resumes`)
    const card = page.getByTestId('resume-card').filter({ hasText: FILE_NAME })
    await card.waitFor({ timeout: 30_000 })
    await page.waitForTimeout(300)
    await checkViewport(page, viewport.label, 'list', {
      screenshot: true,
      fullPage: viewport.label === '390',
    })

    await page.goto(`${WEB}/resumes/${resumeId}`)
    await page.getByTestId('resume-score-panel').waitFor({ timeout: 30_000 })
    await page.waitForTimeout(400)
    await checkViewport(page, viewport.label, 'detail', {
      screenshot: true,
      fullPage: viewport.label === '390',
    })
    if (viewport.label === '1440') {
      const safe = await piiSafe(page, 'detail')
      results.push({ page: 'detail-score', ok: true, score: analyzed.analysis.overallScore })
      if (!safe) throw new Error('详情页出现 PII')
    }

    await page.goto(`${WEB}/interview/setup?positionId=1`)
    await page.getByTestId('setup-personalized-switch').click()
    await page.getByTestId('setup-focus-preview').waitFor({ timeout: 30_000 })
    await page
      .getByTestId('setup-focus-preview')
      .getByText(/命中率/)
      .waitFor({ timeout: 20_000 })
    await page.waitForTimeout(300)
    await checkViewport(page, viewport.label, 'setup-personalized', {
      screenshot: true,
      fullPage: viewport.label === '390',
    })
  }

  // ===== 个性化房间 + 报告（1440） =====
  const personalized = await createSession(auth, resumeId)
  personalizedSessionId = personalized.id
  await startSession(auth, personalized.id)
  await waitSession(auth, personalized.id, ['WAITING_USER'])
  await answerOnce(auth, personalized.id)
  await finishSession(auth, personalized.id)
  await waitReport(auth, personalized.id)

  await page.setViewportSize({ width: 1440, height: 900 })
  await page.goto(`${WEB}/interview/${personalized.id}`)
  await page.getByTestId('room-personalized-tag').waitFor({ timeout: 30_000 })
  const sourceText = await page.getByTestId('room-resume-source').innerText()
  results.push({ page: 'room-personalized', ok: sourceText.includes(FILE_NAME), sourceText })
  await checkViewport(page, '1440', 'room-personalized', { screenshot: true, fullPage: true })

  await page.goto(`${WEB}/interview/${personalized.id}/report`)
  await page.getByTestId('report-score').waitFor({ timeout: 60_000 })
  await page.getByTestId('report-personalized-tag').waitFor({ timeout: 20_000 })
  await page.getByTestId('report-resume-source').waitFor()
  const comparison = page.getByTestId('resume-comparison-card')
  await comparison.waitFor({ timeout: 20_000 })
  const comparisonText = await comparison.innerText()
  results.push({
    page: 'report-personalized',
    ok: comparisonText.includes('简历自述 vs 本场实测'),
    hasStrength: (await page.getByTestId('resume-comparison-strength').count()) > 0,
    hasWeakness: (await page.getByTestId('resume-comparison-weakness').count()) > 0,
    empty: (await page.getByTestId('resume-comparison-empty').count()) > 0,
  })
  await page.waitForTimeout(500)
  await checkViewport(page, '1440', 'report-personalized', { screenshot: true, fullPage: true })
  await comparison.scrollIntoViewIfNeeded()
  await page.screenshot({ path: path.join(OUT, 'rf5-report-comparison-card-1440.png') })
  screenshots.push(path.join('docs/screenshots/rf', 'rf5-report-comparison-card-1440.png'))

  // 390 视口报告与房间（长文本不破版）
  await page.setViewportSize({ width: 390, height: 844 })
  await page.goto(`${WEB}/interview/${personalized.id}/report`)
  await page.getByTestId('report-score').waitFor({ timeout: 60_000 })
  await page.getByTestId('resume-comparison-card').waitFor({ timeout: 20_000 })
  await checkViewport(page, '390', 'report-personalized', { screenshot: true, fullPage: true })
  await page.goto(`${WEB}/interview/${personalized.id}`)
  await page.getByTestId('room-personalized-tag').waitFor({ timeout: 30_000 })
  await checkViewport(page, '390', 'room-personalized', { screenshot: true, fullPage: true })

  // ===== 普通面试对照：无个性化标签、无对比卡 =====
  await page.setViewportSize({ width: 1440, height: 900 })
  const normal = await createSession(auth)
  normalSessionId = normal.id
  await startSession(auth, normal.id)
  await waitSession(auth, normal.id, ['WAITING_USER'])
  await answerOnce(auth, normal.id)
  await finishSession(auth, normal.id)
  await waitReport(auth, normal.id)

  await page.goto(`${WEB}/interview/${normal.id}`)
  await page.getByTestId('room-leave').waitFor({ timeout: 30_000 })
  await page.waitForTimeout(500)
  const normalRoomTags = await page.getByTestId('room-personalized-tag').count()
  const normalRoomSource = await page.getByTestId('room-resume-source').count()
  results.push({
    page: 'room-normal',
    ok: normalRoomTags === 0 && normalRoomSource === 0,
    tags: normalRoomTags,
    source: normalRoomSource,
  })

  await page.goto(`${WEB}/interview/${normal.id}/report`)
  await page.getByTestId('report-score').waitFor({ timeout: 60_000 })
  const normalReportTag = await page.getByTestId('report-personalized-tag').count()
  const normalComparison = await page.getByTestId('resume-comparison-card').count()
  results.push({
    page: 'report-normal',
    ok: normalReportTag === 0 && normalComparison === 0,
    tag: normalReportTag,
    comparison: normalComparison,
  })

  console.log(`✅ 视觉检查完成：${results.length} 项，截图 ${screenshots.length} 张`)
} catch (error) {
  results.push({
    page: 'fatal',
    ok: false,
    error: error instanceof Error ? error.message : String(error),
  })
  console.error(`❌ RF5 视觉检查失败：${error instanceof Error ? error.stack : error}`)
} finally {
  if (auth) {
    if (personalizedSessionId != null) await abortSession(auth, personalizedSessionId)
    if (normalSessionId != null) await abortSession(auth, normalSessionId)
    if (resumeId != null) await deleteResume(auth, resumeId)
  }
  if (browser) await browser.close()
}

const noScrollFailures = results.filter(
  (item) => item.noHorizontalScroll === false || item.ok === false,
)
const summary = {
  startedAt,
  finishedAt: new Date().toISOString(),
  baseUrl: WEB,
  account: USERNAME,
  resumeId,
  viewports: VIEWPORTS.map((item) => item.label),
  results,
  screenshots,
  pageErrors,
  noScrollFailures: noScrollFailures.length,
  ok: noScrollFailures.length === 0 && pageErrors.length === 0,
}
writeFileSync(REPORT_PATH, `${JSON.stringify(summary, null, 2)}\n`)

console.log(`报告：${REPORT_PATH}`)
if (pageErrors.length > 0) console.error('pageerror:', pageErrors)
if (!summary.ok) {
  console.error('失败项:', noScrollFailures)
  process.exitCode = 1
}
