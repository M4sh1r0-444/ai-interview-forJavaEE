// 从 frontend 运行 node scripts/ng4/browser.mjs。内存构建，所有请求就地响应，禁止外发。
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs'
import { chromium, expect } from '@playwright/test'
import { build } from 'vite'
import { positions, skills, records } from '../ng3/samples.mjs'

const origin = 'https://ng4.test'
const out = 'docs/screenshots/organic/ng4'
const bundle = await build({ logLevel: 'error', build: { write: false } })
const files = new Map(bundle.output.map((file) => [file.fileName, file]))
const browser = await chromium.launch({
  args: ['--autoplay-policy=no-user-gesture-required'],
  channel: 'chrome',
})
const report = { browser: browser.version(), screenshots: [], checks: [], errors: [] }
mkdirSync(out, { recursive: true })
async function run(width, height) {
  const viewport = { width, height }
  const page = await browser.newPage({
    viewport,
    isMobile: width < 900,
    hasTouch: width < 900,
    reducedMotion: width === 390 ? 'reduce' : 'no-preference',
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
    username: 'ng4_student',
  }

  const manual = '先检查慢查询日志，使用执行计划确认索引是否命中。'
  const longText =
    '我会比较缓存命中率和数据库负载，验证优化前后的变化。\n' +
    'TransactionSynchronizationManager.'.repeat(34)
  const question =
    '热点数据集中失效时，如何避免数据库负载突增？请结合一次项目经历说明你的判断依据和解决方案。'
  const message = (id, speaker, contentText, extra = {}) => ({
    id,
    speaker,
    contentText,
    roundNo: 0,
    sessionId: 7,
    createdAt: '2026-12-14T10:05:00',
    ...extra,
  })
  let detail, messages, audio, socket
  await page.addInitScript((user) => {
    localStorage.setItem(
      'ai-interview:auth',
      JSON.stringify({ user, token: 'synthetic', expiresAt: Date.now() + 600000 }),
    )
    // Chrome 自身的 MediaRecorder 录制 Web Audio 合成静音，永不请求系统麦克风。
    navigator.mediaDevices.getUserMedia = async () => {
      if (window.deny) throw new DOMException('denied', 'NotAllowedError')
      const ctx = new AudioContext(),
        dest = ctx.createMediaStreamDestination(),
        oscillator = ctx.createOscillator()
      const gain = ctx.createGain()
      gain.gain.value = 0
      oscillator.connect(gain).connect(dest)
      oscillator.start()
      return dest.stream
    }
    window.SpeechRecognition = class {
      start() {
        this.onstart?.()
        setTimeout(() => {
          if (window.asrOffline) {
            this.onerror?.({ error: 'network' })
            this.onend?.()
          } else
            this.onresult?.({
              resultIndex: 0,
              results: [
                Object.assign([{ transcript: '先分析缓存命中率，再检查热点数据的失效时间。' }], {
                  isFinal: true,
                }),
                [{ transcript: '再考虑加锁' }],
              ],
            })
        }, 100)
      }
      stop() {
        this.onend?.()
      }
      abort() {
        this.stop()
      }
    }
  }, student)
  await page.routeWebSocket(/.*/, (ws) => {
    socket = ws
    if (state === 'reconnect') ws.close({ code: 1006 })
  })
  await page.route('**/*', async (route) => {
    const req = route.request(),
      url = new URL(req.url()),
      path = url.pathname,
      method = req.method()
    if (url.origin === origin) {
      if (path.startsWith('/api/')) {
        const answer = (data) => route.fulfill({ json: { code: 0, data } })
        const fail = (code, message) => route.fulfill({ json: { code, message } })

        if (path === '/api/users/me') return answer(student)
        if (path === '/api/positions') return answer(positions)
        if (path === '/api/positions/1') return answer(positions[0])
        if (path.endsWith('/skills')) return answer(skills)
        if (path === '/api/resumes')
          return answer({
            records: state === 'invalid' ? records.slice(1, 4) : records.slice(0, 5),
          })
        if (path.endsWith('/focus-skills'))
          return answer({ matched: skills.slice(0, 2), gaps: skills.slice(2), hitRatio: 2 / 3 })
        if (path === '/api/interviews') {
          if (req.postDataJSON().resumeId !== 1) error('默认简历选择错误')
          state = 'invalid'
          return fail(10009, '分析状态变化')
        }
        if (path === '/api/interviews/7') return answer(detail)
        if (path.endsWith('/messages')) return answer(messages)
        if (path.endsWith('/messages/text')) {
          if (state === 'failure') {
            await gate.promise
            return fail(50001, '临时服务故障')
          }
          messages.push(message(4, 'USER', req.postDataJSON().content))
          detail.status = 'PROCESSING_AI'
          return answer({ accepted: true, roundNo: 0 })
        }
        if (path.endsWith('/messages/audio')) {
          const data = req.postDataBuffer()
          if (!data.includes(manual)) error('缺少手工转写')
          const start = data.indexOf(Buffer.from('1a45dfa3', 'hex'))
          audio = data.subarray(start, data.indexOf('\r\n--', start))
          messages.push(
            message(4, 'USER', manual, {
              inputType: 'AUDIO',
              audioDurationMs: 1500,
              audioPath: 'sample.webm',
            }),
          )
          detail.status = 'PROCESSING_AI'
          return answer({ accepted: true, roundNo: 0 })
        }
        if (path.endsWith('/4/audio')) {
          if (!req.headers().authorization) error('回放缺少鉴权')
          return route.fulfill({ body: audio, contentType: 'audio/webm' })
        }
        if (path.endsWith('/abort') || path.endsWith('/finish')) {
          detail.status = path.endsWith('/abort') ? 'ABORTED' : 'FINISHED'
          detail.finishedAt = '2026-12-14T10:12:00'
          return answer(
            detail.status === 'ABORTED'
              ? detail
              : { accepted: true, status: detail.status, reportId: null },
          )
        }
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
    const voice = mode === 'voice'
    detail = {
      id: 7,
      userId: 10,
      positionId: 1,
      positionName: positions[0].name,
      mode: voice ? 'AUDIO' : 'TEXT',
      difficulty: 3,
      plannedRounds: 6,
      currentRound: 0,
      status: mode === 'timeout' ? 'TIMEOUT' : 'WAITING_USER',
      personalized: mode === 'room',
      resumeFileName: records[0].fileName,
      remainSeconds: mode === 'reconnect' ? 45 : 735,
    }
    messages = [
      message(1, 'AI', question, { followupIndex: 0 }),
      message(2, 'USER', '先用监控识别热点键，再给过期时间增加随机偏移。'),
      message(3, 'AI', '如果所有请求都访问同一个键，你如何保证同一时间只有一个请求重建缓存？', {
        followupIndex: 1,
      }),
    ]
    if (mode === 'room')
      messages[2].contentText += '\n请结合以下接口说明。\n' + 'CacheRefreshCoordinator.'.repeat(9)

    await page.goto(origin + path, {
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
          '.content,.glass-panel,.el-dialog,.chat__list,.bubble__body,.room-header,.answer-panel__body,.round-progress,.audio-recorder,.audio-answer,.transcript,textarea,.setup__main,.mode-card,.summary,.el-slider,.el-radio-group,button,h1,h2,h3,h4,p,dd,.skill-chips li,.focus-chips li,.el-select-dropdown',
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
        '.content :is(h1,h2,h3,h4,p,span,dt,dd,strong,button,label,code,li,small,time,em,.bubble__content),.el-dialog :is(span,p,button,dt,dd),.el-select-dropdown__item span',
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
        visualHeight: visualViewport.height,
        motion: matchMedia('(prefers-reduced-motion: reduce)').matches ? 'reduce' : 'normal',
        chatScroll: document.querySelector('.chat__list')?.scrollTop,
        answerScroll: document.querySelector('.answer-panel')?.scrollTop,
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
      viewport: page.viewportSize(),
      state: label,
      source: 'NG4 合成数据与模拟响应',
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
  const input = id('answer-input'),
    list = el('.chat__list'),
    panel = el('.answer-panel')
  const bottom = async (locator) =>
    locator.evaluate((e) => {
      e.scrollTop = e.scrollHeight
    })
  const nearEnd = () =>
    expect
      .poll(() => list.evaluate((e) => e.scrollHeight - e.clientHeight - e.scrollTop))
      .toBeLessThan(2)
  async function dialog(mode, accept = true) {
    const trigger = id(mode + '-open')
    await trigger.focus()
    await key('Enter')
    const box = page.getByRole('dialog')
    await expect(box).toBeVisible()
    await expect.poll(() => box.evaluate((e) => e.contains(document.activeElement))).toBeTruthy()
    await shot((accept ? '' : 'audio-') + mode + '-confirm')
    await key('Escape')
    await expect(box).toBeHidden()
    await expect(trigger).toBeFocused()
    if (!accept) return
    await key('Enter')
    await id('finish-confirm').click()
    await expect(box).toBeHidden()
    await expect(el('.state-panel')).toContainText(mode === 'finish' ? '报告生成中' : '面试已中止')
    await expect(input).toHaveCount(0)
    await shot(mode === 'finish' ? 'finished' : 'aborted', width <= 900 ? 'bottom' : null)
  }
  if (width === 1440 || width === 390) {
    await check('设置、方向键、默认简历与 10009 校验', async () => {
      await open('/interview/setup?positionId=1', 'setup', id('setup-submit'))
      await expect(el('.summary')).toContainText('6 轮')
      await expect(el('.summary')).toContainText('15 分钟')
      await shot('setup')
      await id('mode-text').focus()
      await key('ArrowRight')
      await expect(id('mode-audio')).toBeFocused()
      await expect(id('mode-audio')).toHaveAttribute('aria-checked', 'true')
      await shot('options', el('.section').nth(2))
      if (width === 390) await shot('difficulty', el('.section').nth(3))
      await key('ArrowLeft')
      await id('setup-personalized-switch').click()
      await expect(id('setup-focus-preview')).toContainText('66.7%')
      await shot('personalized', id('setup-personalized'))
      await shot('summary', width === 390 ? el('.summary') : 'bottom')
      await id('setup-submit').click()
      await expect(el('.summary__error')).toContainText('尚未完成分析')
      await expect(id('setup-submit')).toBeDisabled()
      await shot('validation', width === 390 ? el('.summary') : id('setup-personalized'))
      await shot('no-resume', id('setup-personalized'))
      await page.addInitScript(() => {
        if (location.search.includes('unsupported')) window.MediaRecorder = undefined
      })
      await open('/interview/setup?positionId=1&unsupported', 'unsupported', id('mode-audio'))
      await expect(id('mode-audio')).toHaveAttribute('aria-disabled', 'true')
      await id('mode-text').focus()
      await key('ArrowRight')
      await expect(id('mode-text')).toBeFocused()
      await shot('unsupported', el('.section').nth(2))
    })
  }
  await check('长题干、单双栏、滚动与键盘聚焦', async () => {
    await open('/interview/7', 'room', input)
    await expect(input).toBeEnabled()
    await nearEnd()
    const left = await el('.chat').boundingBox(),
      right = await panel.boundingBox()
    expect(
      width <= 900 ? right.y >= left.y + left.height : right.x >= left.x + left.width,
    ).toBeTruthy()
    await shot('room')
    await input.focus()
    await page.keyboard.insertText(longText)
    await key('Enter')
    await expect(input).toHaveValue(longText + '\n')
    await shot('long-answer', width <= 900 ? 'bottom' : null)
    await expect(id('answer-submit')).toBeInViewport()
    if (width === 390) {
      // 聚焦不中断，动态改变布局视口高度和方向，记录真实 visualViewport。
      for (const [w, h, name] of [
        [390, 455, 'resized'],
        [844, 390, 'landscape'],
      ]) {
        await page.setViewportSize({ width: w, height: h })
        await expect(input).toBeFocused()
        await at(input)
        await expect(input).toBeInViewport({ ratio: 1 })
        await id('answer-submit').scrollIntoViewIfNeeded()
        await expect(id('answer-submit')).toBeInViewport({ ratio: 1 })
        await shot(name)
      }
      await page.setViewportSize(viewport)
      // 补测仅可视视口缩小的浏览器。模拟 resize 事件，不冒充真实系统键盘。
      await page.evaluate(() => {
        Object.defineProperty(visualViewport, 'height', { value: 440, configurable: true })
        visualViewport.dispatchEvent(new Event('resize'))
      })
      await at(input)
      await expect
        .poll(() => id('answer-submit').evaluate((b) => b.getBoundingClientRect().bottom))
        .toBeLessThan(440)
      await page.evaluate(() => {
        delete visualViewport.height
        visualViewport.dispatchEvent(new Event('resize'))
      })
    }
    await input.fill('')
  })
  if (width === 1440 || width === 390) {
    await check('发送锁、失败保留、快捷键重试、追问、结束确认与焦点', async () => {
      await open('/interview/7', 'failure', input)
      await input.focus()
      await page.keyboard.insertText(longText)
      await key('Control+Enter')
      await expect(id('answer-submit')).toBeDisabled()
      await expect(el('.bubble__status')).toContainText('发送中')
      await nearEnd()
      await shot('sending', width === 390 ? el('.chat') : null)
      if (width === 390) await shot('locked', 'bottom')
      gate.resolve()
      await expect(el('.bubble__status')).toContainText('内容已保留')
      await expect(input).toHaveValue(longText)
      await shot('failed', width === 390 ? el('.chat') : null)
      if (width === 390) await shot('retry', 'bottom')
      state = 'retry'
      await input.focus()
      await key('Meta+Enter')
      await expect(el('.typing')).toBeVisible()
      await expect(input).toHaveValue('')
      await nearEnd()
      await shot('thinking', width === 390 ? el('.chat') : null)
      await list.evaluate((e) => {
        e.scrollTop = 0
      })
      await page.waitForTimeout(100)
      detail.status = 'WAITING_USER'
      messages.push(message(5, 'AI', '如果重建超时，怎样保证锁会被释放？', { followupIndex: 2 }))
      socket.send(JSON.stringify({ type: 'FOLLOW_UP', payload: {} }))
      await expect(input).toBeEnabled()
      await expect(el('.chat__new')).toBeVisible()
      await shot('new-message', width === 390 ? el('.chat') : null)
      await el('.chat__new').click()
      await nearEnd()
      await shot('follow-up', width === 390 ? el('.chat') : null)
      await dialog('finish')
    })
    await check('倒计时、重连、轮询、离线、中止、超时', async () => {
      await open('/interview/7', 'reconnect', input)
      await expect(el('.sync-notice')).toContainText('轮询')
      await expect(id('timer-badge')).toContainText('即将结束')
      await shot('reconnect')
      if (width === 390) await shot('polling', panel)
      await page.context().setOffline(true)
      try {
        await expect(el('.sync-notice')).toContainText('网络已断开')
        await shot('offline', width === 390 ? panel : null)
      } finally {
        await page.context().setOffline(false)
      }
      state = 'online'
      await id('ws-reconnect').click()
      await expect(id('ws-status')).toContainText('实时连接')
      await dialog('abort')
      await open('/interview/7', 'timeout', el('.state-panel'))
      await shot('timeout', width === 390 ? 'bottom' : null)
    })
    await check('拒绝权限、录音、自动转写、取消结束、手工转写、提交与回放', async () => {
      await open('/interview/7', 'voice', id('audio-start'))
      await page.evaluate(() => {
        window.deny = true
      })
      await id('audio-start').click()
      await expect(id('audio-error')).toContainText('权限')
      await shot('denied', width === 390 ? panel : null)
      await page.evaluate(() => {
        window.deny = false
      })
      await id('audio-start').click()
      await expect(id('transcript-input')).toHaveValue(/缓存/)
      await page.waitForTimeout(1150)
      await shot('recording', width === 390 ? el('.audio-recorder') : null)
      await shot('transcript', el('.transcript'))
      await dialog('finish', false)
      await expect(id('audio-result')).toBeVisible()
      await expect(id('audio-preview')).toHaveAttribute('src', /^blob:/)
      await shot('preview', el('.audio-recorder'))
      await page.evaluate(() => {
        window.asrOffline = true
      })
      await id('audio-rerecord').click()
      await expect(id('transcript-error')).toBeVisible()
      await page.waitForTimeout(1500)
      await id('audio-stop').click()
      await expect(id('audio-preview')).toBeVisible()
      await expect(id('audio-submit')).toBeDisabled()
      await id('transcript-input').fill(manual)
      await shot('manual', el('.transcript'))
      await id('audio-submit').click()
      await expect(id('audio-start')).toBeVisible()
      await expect(id('audio-preview')).toHaveCount(0)
      const replay = id('message-replay-4')
      await replay.click()
      await expect(replay).toContainText('回放中')
      await shot('replay', width === 390 ? el('.chat') : null)
      await expect(replay).toContainText('回放录音')
      await expect(el('.chat__replay-error')).toHaveCount(0)
      await bottom(panel)
      await shot('audio-bottom', width === 390 ? 'bottom' : null)
    })
  }
  await page.close()
}
try {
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
