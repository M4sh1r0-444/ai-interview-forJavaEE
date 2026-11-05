import { readFileSync } from 'node:fs'
import path from 'node:path'

import { expect, test, type APIRequestContext } from '@playwright/test'

import {
  abortAs,
  createStudent,
  deleteAllResumesAs,
  deleteResumeAs,
  installAuth,
  listResumesAs,
  RESUME_SAMPLES_DIR,
  trackPageErrors,
  uploadResumeAs,
  waitForInterviewStatus,
  waitForResumeStatus,
  type StudentAuth,
} from './helpers'

/**
 * RF5-1：简历前端正式 E2E（真实后端 + mock Provider）。
 *
 * - 本 spec 使用独立临时学生账号，避免 demo01 数据污染与 20 份保留配额；
 * - 上传文件名带时间戳，测试数据在 afterAll 中通过 R-07 兜底清理；
 * - 断言使用附录 B 约定的语义 testid，不依赖易变 CSS 类名。
 */
test.describe.configure({ mode: 'serial' })

const RUN = `${Date.now().toString(36)}${Math.random().toString(36).slice(2, 6)}`
const DEMO_SAMPLE = path.join(RESUME_SAMPLES_DIR, 'resume_demo.md')
const SHORT_SAMPLE = path.join(RESUME_SAMPLES_DIR, 'resume_short.txt')

let auth: StudentAuth
const createdIds: number[] = []

async function findResumeId(request: APIRequestContext, fileName: string): Promise<number> {
  const page = await listResumesAs(request, auth, 1, 50)
  const match = (page.records ?? []).find((item) => item.fileName === fileName)
  if (!match) throw new Error(`列表中未找到刚上传的简历：${fileName}`)
  return match.id
}

function sampleBuffer(file: string): Buffer {
  return readFileSync(file)
}

test.beforeAll(async ({ request }) => {
  auth = await createStudent(request)
})

test.afterAll(async ({ request }) => {
  for (const id of createdIds) {
    try {
      await deleteResumeAs(request, auth, id)
    } catch {
      // 已被用例删除或不可访问：交给 deleteAllResumesAs 兜底。
    }
  }
  await deleteAllResumesAs(request, auth)
})

test.describe('RF5 简历 E2E', () => {
  test('E2E-RF-01 上传 demo 简历 → 分析详情 → 设默认 → 删除', async ({ page, request }) => {
    const errors = trackPageErrors(page)
    await installAuth(page, auth)
    const fileName = `rf5-${RUN}-demo.md`

    await page.goto('/resumes')
    await expect(page.getByTestId('resume-page')).toBeVisible()
    await expect(page.getByTestId('resume-empty')).toBeVisible()

    await page.getByTestId('resume-upload-input').setInputFiles({
      name: fileName,
      mimeType: 'text/markdown',
      buffer: sampleBuffer(DEMO_SAMPLE),
    })
    await expect(page.getByTestId('resume-selected-file')).toContainText(fileName)
    await page.getByTestId('resume-upload-submit').click()

    await expect(page.getByTestId('resume-upload-notice')).toContainText('简历已上传', {
      timeout: 20_000,
    })
    await expect(page.getByTestId('resume-upload-notice')).toContainText('正在分析')

    const card = page.getByTestId('resume-card').filter({ hasText: fileName })
    await expect(card).toBeVisible({ timeout: 20_000 })
    // 列表每 2s 轮询，mock 分析通常 1~3s 完成。
    await expect(card.getByTestId('resume-status')).toContainText('已分析', {
      timeout: 60_000,
    })
    await expect(card.getByTestId('resume-score')).toContainText(/\d+/)

    const resumeId = await findResumeId(request, fileName)
    createdIds.push(resumeId)

    await card.getByTestId('resume-action-detail').click()
    await expect(page).toHaveURL(new RegExp(`/resumes/${resumeId}$`))
    await expect(page.getByTestId('resume-detail')).toBeVisible()
    await expect(page.getByTestId('resume-detail-status')).toContainText('已分析')

    // 总分（整数）、六维雷达/维度条、亮点、分级建议与原文证据。
    await expect(page.getByTestId('resume-score-panel')).toBeVisible()
    await expect(page.getByTestId('score-ring-value')).toHaveText(/^\d+$/)
    await expect(page.getByTestId('resume-radar').locator('canvas')).toBeVisible()
    await expect(page.locator('[data-testid^="resume-dimension-"]')).toHaveCount(6)
    await expect(page.getByTestId('resume-strengths')).toBeVisible()
    await expect(page.getByTestId('resume-suggestions')).toBeVisible()
    await expect(page.getByTestId('resume-suggestions')).toContainText('原文证据')
    await expect(page.locator('[data-testid^="resume-risk-"]').first()).toBeVisible()
    expect(await page.locator('.suggestion').count()).toBeGreaterThanOrEqual(3)

    // 设为默认后详情立即回显；返回列表能看到“默认”标记。
    await page.getByTestId('resume-active').click()
    await expect(page.getByTestId('resume-active')).toContainText('当前默认')
    await page.goto('/resumes')
    const defaultCard = page.getByTestId('resume-card').filter({ hasText: fileName })
    await expect(defaultCard.getByTestId('resume-active')).toContainText('默认')

    // 删除需二次确认，删除后列表不可见。
    await defaultCard.getByTestId('resume-action-delete').click()
    await page.locator('.el-message-box').getByRole('button', { name: '删除' }).click()
    await expect(defaultCard).toHaveCount(0, { timeout: 20_000 })

    const remaining = await listResumesAs(request, auth, 1, 50)
    expect(remaining.records.map((item) => item.fileName)).not.toContain(fileName)
    expect(errors).toEqual([])
  })

  test('E2E-RF-02 解析失败简历 → 失败原因与重传入口 → 清理', async ({ page, request }) => {
    const errors = trackPageErrors(page)
    await installAuth(page, auth)
    const fileName = `rf5-${RUN}-short.txt`

    await page.goto('/resumes')
    await expect(page.getByTestId('resume-page')).toBeVisible()

    await page.getByTestId('resume-upload-input').setInputFiles({
      name: fileName,
      mimeType: 'text/plain',
      buffer: sampleBuffer(SHORT_SAMPLE),
    })
    await page.getByTestId('resume-upload-submit').click()

    // 关键契约：HTTP 200 + code=0，但 status=FAILED，不能被提示为“正在分析”。
    await expect(page.getByTestId('resume-upload-notice')).toContainText('文件已收到，但解析失败', {
      timeout: 20_000,
    })
    await expect(page.getByTestId('resume-upload-notice')).not.toContainText('正在分析')

    const card = page.getByTestId('resume-card').filter({ hasText: fileName })
    await expect(card).toBeVisible({ timeout: 20_000 })
    await expect(card.getByTestId('resume-status')).toContainText('失败')
    await expect(card.getByTestId('resume-action-reupload')).toBeVisible()

    const resumeId = await findResumeId(request, fileName)
    createdIds.push(resumeId)

    await card.getByTestId('resume-action-detail').click()
    await expect(page).toHaveURL(new RegExp(`/resumes/${resumeId}$`))
    await expect(page.getByTestId('resume-failure')).toBeVisible()
    await expect(page.getByTestId('resume-fail-reason')).toContainText('未检测到可分析文本')
    await expect(page.getByTestId('resume-failure')).toContainText('[PARSE]')
    await expect(page.getByTestId('resume-reupload')).toContainText('重新上传文本型文件')

    // 主按钮回到简历列表并定位上传区（?focus=upload 由页面消费后清理）。
    await page.getByTestId('resume-reupload').click()
    await expect(page).toHaveURL(/\/resumes(\?.*)?$/)
    await expect(page.getByTestId('resume-upload')).toBeVisible()

    await deleteResumeAs(request, auth, resumeId)
    expect(errors).toEqual([])
  })

  test('E2E-RF-03 个性化设置 → 命中预览 → 房间标识', async ({ page, request }) => {
    const errors = trackPageErrors(page)
    const fileName = `rf5-${RUN}-personalized.md`
    const uploaded = await uploadResumeAs(request, auth, 'resume_demo.md', {
      fileName,
      positionId: 1,
    })
    createdIds.push(uploaded.id)
    structCheck(await waitForResumeStatus(request, auth, uploaded.id, ['ANALYZED']))

    await installAuth(page, auth)
    await page.goto('/interview/setup?positionId=1')
    await expect(page.getByTestId('setup-submit')).toBeEnabled()

    await page.getByTestId('setup-personalized-switch').click()
    await expect(page.getByTestId('setup-resume-select')).toBeVisible({ timeout: 20_000 })
    // 默认选中 isActive / 第一份 ANALYZED 简历，并自动拉取 R-08 预览。
    await expect(page.getByTestId('setup-focus-preview')).toBeVisible()
    await expect(page.getByTestId('setup-focus-preview')).toContainText('命中率', {
      timeout: 20_000,
    })
    await expect(page.getByTestId('setup-focus-preview')).toContainText(
      /命中技能|暂无交集|缺口技能/,
    )
    await expect(page.getByTestId('setup-submit')).toBeEnabled()

    await page.getByTestId('setup-submit').click()
    await expect(page).toHaveURL(/\/interview\/\d+$/, { timeout: 30_000 })

    await expect(page.getByTestId('room-personalized-tag')).toHaveText('个性化面试', {
      timeout: 30_000,
    })
    await expect(page.getByTestId('room-resume-source')).toContainText(fileName)

    const sessionId = Number(page.url().match(/\/interview\/(\d+)/)?.[1])
    expect(Number.isInteger(sessionId)).toBeTruthy()
    // 房间进入后 autoStart 仍在 CREATED→RUNNING→WAITING_USER 的异步转换中；
    // 先等到可中止的稳定态，避免与自动开始竞态触发 10005。
    await waitForInterviewStatus(request, auth, sessionId, ['WAITING_USER', 'PROCESSING_AI'])
    await abortAs(request, auth, sessionId)
    await deleteResumeAs(request, auth, uploaded.id)

    expect(errors).toEqual([])
  })
})

/** 局部断言：ANALYZED 详情必须内嵌六维 analysis 与脱敏 digest。 */
function structCheck(detail: {
  status: string
  analysis?: { overallScore?: number; suggestions?: unknown[] } | null
  digest?: unknown
}): void {
  expect(detail.status).toBe('ANALYZED')
  expect(detail.analysis).toBeTruthy()
  expect(Number.isFinite(detail.analysis?.overallScore)).toBeTruthy()
  expect(Array.isArray(detail.analysis?.suggestions)).toBeTruthy()
  expect(detail.digest).toBeTruthy()
}
