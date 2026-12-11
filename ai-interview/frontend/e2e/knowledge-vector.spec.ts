import { expect, test } from '@playwright/test'
import { adminAuthHeaders, authHeaders } from './helpers'
const API = process.env.E2E_BACKEND_URL || 'http://127.0.0.1:18080'
const CONTROL = process.env.E2E_RAG_STUB_CONTROL_URL
const enabled = process.env.E2E_RAG_CHECKS === 'true'

test.describe('第三阶段真实后台任务（本地 Stub Embedding，仅验证协议）', () => {
  test.skip(!enabled, '需显式 E2E_RAG_CHECKS=true 与隔离向量测试栈；跳过不代表通过')
  test.use({ storageState: './e2e/.auth/admin.json' })
  test('原文保存、索引失败、任务重试、全量构建与学生权限', async ({ page }) => {
    test.skip(!CONTROL, '失败恢复需要 E2E_RAG_STUB_CONTROL_URL 指向本地测试 Stub')
    let sourceCreates = 0
    page.on('request', (request) => {
      if (request.method() === 'POST' && request.url().endsWith('/api/admin/knowledge'))
        sourceCreates++
    })
    const errors: string[] = []
    page.on('pageerror', (e) => errors.push(e.message))
    const run = `E2E-P3-${Date.now()}`
    await fetch(CONTROL!, { method: 'POST', body: JSON.stringify({ fail: true }) })
    try {
      await page.goto('/admin/knowledge')
      await page.getByTestId('knowledge-form-title').fill(run)
      await page
        .getByTestId('knowledge-form-content')
        .fill('缓存击穿可用互斥锁重建，逻辑过期保证服务可用性，避免热点并发请求直接进入数据库。')
      await page.getByTestId('knowledge-form-keywords').fill('缓存击穿,互斥锁,逻辑过期')
      await page.getByTestId('knowledge-form-skills').click()
      await page.getByRole('option').first().click()
      const saved = page.waitForResponse(
        (r) => r.url().endsWith('/api/admin/knowledge') && r.request().method() === 'POST',
      )
      await page.getByTestId('knowledge-submit').click()
      const created = (await (await saved).json()).data
      expect(created.indexStatus).toBe('PENDING')
      expect(created.indexJobId).toBeGreaterThan(0)
      const success = page.getByTestId('knowledge-success')
      await expect(success).toContainText('原文已保存')
      await expect(success.getByRole('heading', { name: /索引失败 · 任务/ })).toBeVisible({
        timeout: 30000,
      })
      await fetch(CONTROL!, { method: 'POST', body: JSON.stringify({ fail: false }) })
      await success.getByTestId('knowledge-index-retry').click()
      await expect(success.getByRole('heading', { name: /索引完成 · 任务/ })).toBeVisible({
        timeout: 30000,
      })
      expect(
        (
          await (
            await fetch(`${API}/api/admin/knowledge/index-jobs/${created.indexJobId}`, {
              headers: adminAuthHeaders(),
            })
          ).json()
        ).data.manualRetryCount,
      ).toBe(1)
      const rebuild = page.waitForResponse((r) => r.url().endsWith('/knowledge/vector/rebuild'))
      await page.getByTestId('knowledge-vector-rebuild').click()
      const accepted = (await (await rebuild).json()).data
      expect(accepted.status).toBe('QUEUED')
      expect(accepted.targetCollection).toContain(`_j${accepted.jobId}`)
      await expect(page.locator('.knowledge-vector-card')).toContainText('索引完成', {
        timeout: 60000,
      })
      for (const [method, path] of [
        ['POST', '/vector/rebuild'],
        ['GET', `/index-jobs/${created.indexJobId}`],
        ['POST', `/index-jobs/${created.indexJobId}/retry`],
      ]) {
        const response = await fetch(`${API}/api/admin/knowledge${path}`, {
          method,
          headers: authHeaders(),
        })
        expect(response.status).toBe(403)
        expect((await response.json()).code).toBe(40301)
      }
      expect(sourceCreates).toBe(1)
      await page
        .locator('.knowledge-vector-card')
        .screenshot({ path: 'artifacts/p3-knowledge-desktop.png' })
      await page.setViewportSize({ width: 390, height: 844 })
      await expect(page.locator('.sidebar')).not.toBeInViewport()
      await page.locator('.knowledge-vector-card').scrollIntoViewIfNeeded()
      await expect(
        page.locator('.knowledge-vector-card').getByRole('heading', { name: /索引完成 · 任务/ }),
      ).toBeVisible()
      expect(
        await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth),
      ).toBe(true)
      await page.screenshot({ path: 'artifacts/p3-knowledge-mobile.png', fullPage: true })
      expect(errors).toEqual([])
    } finally {
      await fetch(CONTROL!, { method: 'POST', body: JSON.stringify({ fail: false }) })
    }
  })
})
