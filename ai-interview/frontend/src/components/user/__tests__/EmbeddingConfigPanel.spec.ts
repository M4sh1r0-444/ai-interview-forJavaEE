import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import {
  deleteEmbeddingConfig,
  getEmbeddingConfig,
  saveEmbeddingConfig,
  testEmbeddingConfig,
} from '@/api/aiConfig'
import EmbeddingConfigPanel from '@/components/user/EmbeddingConfigPanel.vue'
import type { EmbeddingConfigVO } from '@/types/aiConfig'

const confirm = vi.hoisted(() => vi.fn())

vi.mock('@/api/aiConfig', () => ({
  getEmbeddingConfig: vi.fn(),
  saveEmbeddingConfig: vi.fn(),
  testEmbeddingConfig: vi.fn(),
  deleteEmbeddingConfig: vi.fn(),
}))
vi.mock('element-plus', async (importOriginal) => ({
  ...(await importOriginal<typeof import('element-plus')>()),
  ElMessage: { success: vi.fn() },
  ElMessageBox: { confirm },
}))

const initial: EmbeddingConfigVO = {
  apiUrl: 'https://example.com/v1/embeddings',
  model: 'text-embedding-v4',
  dimensions: 1024,
  hasApiKey: true,
  apiKeyMasked: 'sk-1****1234',
  source: 'ENVIRONMENT',
  fingerprint: 'initial-profile',
}
const wrappers: ReturnType<typeof mount>[] = []
async function panel() {
  const wrapper = mount(EmbeddingConfigPanel, { attachTo: document.body })
  wrappers.push(wrapper)
  await flushPromises()
  return wrapper
}

beforeEach(() => {
  vi.mocked(getEmbeddingConfig).mockResolvedValue({ ...initial })
})
afterEach(() => {
  wrappers.forEach((wrapper) => wrapper.unmount())
  wrappers.length = 0
  vi.clearAllMocks()
})

it('loads effective environment configuration and tests with the retained key', async () => {
  vi.mocked(testEmbeddingConfig).mockResolvedValue({
    ok: true,
    message: '连通正常，向量维度 1024',
    latencyMs: 120,
  })
  const wrapper = await panel()
  expect(wrapper.text()).toContain('使用环境配置')
  expect(wrapper.text()).toContain('全平台知识库共用')
  await wrapper.get('[data-testid="embedding-test"]').trigger('click')
  await flushPromises()
  expect(testEmbeddingConfig).toHaveBeenCalledWith({
    apiUrl: initial.apiUrl,
    model: initial.model,
    dimensions: 1024,
    apiKey: undefined,
  })
  expect(wrapper.get('[data-testid="embedding-test-result"]').text()).toContain('120 ms')
})

it('saves the new key and clears the input only after a successful save', async () => {
  vi.mocked(saveEmbeddingConfig).mockResolvedValue({ ...initial, source: 'DATABASE' })
  const wrapper = await panel()
  await wrapper.get('[data-testid="embedding-key"]').setValue('new-secret')
  await wrapper.get('[data-testid="embedding-save"]').trigger('click')
  await flushPromises()
  expect(saveEmbeddingConfig).toHaveBeenCalledWith(
    expect.objectContaining({ apiKey: 'new-secret' }),
  )
  expect((wrapper.get('[data-testid="embedding-key"]').element as HTMLInputElement).value).toBe('')
  expect(wrapper.text()).toContain('已保存平台配置')
})

it('rejects an incomplete endpoint and a broken retained key', async () => {
  vi.mocked(getEmbeddingConfig).mockResolvedValue({
    ...initial,
    apiKeyMasked: null,
    source: 'DATABASE',
  })
  const wrapper = await panel()
  expect(wrapper.text()).toContain('密钥无法解密')
  expect(wrapper.get('[data-testid="embedding-test"]').attributes('disabled')).toBeDefined()
  await wrapper.get('[data-testid="embedding-key"]').setValue('replacement-key')
  await wrapper.get('[data-testid="embedding-url"]').setValue('https://example.com/v1')
  expect(wrapper.get('[data-testid="embedding-save"]').attributes('disabled')).toBeDefined()
})

it('shows dimension-test failures and preserves edits when saving fails', async () => {
  vi.mocked(testEmbeddingConfig).mockResolvedValue({
    ok: false,
    message: '服务返回维度与配置不一致',
  })
  vi.mocked(saveEmbeddingConfig).mockRejectedValue(new Error('保存失败'))
  const wrapper = await panel()
  await wrapper.get('[data-testid="embedding-test"]').trigger('click')
  await flushPromises()
  expect(wrapper.text()).toContain('服务返回维度与配置不一致')
  await wrapper.get('[data-testid="embedding-key"]').setValue('keep-for-retry')
  expect(wrapper.find('[data-testid="embedding-test-result"]').exists()).toBe(false)
  await wrapper.get('[data-testid="embedding-save"]').trigger('click')
  await flushPromises()
  expect((wrapper.get('[data-testid="embedding-key"]').element as HTMLInputElement).value).toBe(
    'keep-for-retry',
  )
  expect(wrapper.get('[role="alert"]').text()).toContain('保存失败')
})

it('restores environment settings after confirmation', async () => {
  vi.mocked(getEmbeddingConfig)
    .mockResolvedValueOnce({ ...initial, source: 'DATABASE' })
    .mockResolvedValue({ ...initial })
  confirm.mockResolvedValue('confirm')
  vi.mocked(deleteEmbeddingConfig).mockResolvedValue({ deleted: true })
  const wrapper = await panel()
  await wrapper.get('[data-testid="embedding-restore"]').trigger('click')
  await flushPromises()
  expect(deleteEmbeddingConfig).toHaveBeenCalledOnce()
  expect(wrapper.text()).toContain('使用环境配置')
})
