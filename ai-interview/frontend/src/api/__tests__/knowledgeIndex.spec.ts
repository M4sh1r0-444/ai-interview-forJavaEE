import { expect, it, vi } from 'vitest'
import {
  adminGetKnowledgeIndexJob,
  adminRebuildVectorKnowledge,
  adminRetryKnowledgeIndexJob,
} from '@/api/admin'
import { request } from '@/api/http'
vi.mock('@/api/http', () => ({ request: vi.fn(), cleanParams: (v: unknown) => v }))
it('uses the three ADMIN task contracts and forwards AbortSignal', async () => {
  const signal = new AbortController().signal
  await adminRebuildVectorKnowledge()
  expect(request).toHaveBeenLastCalledWith({
    url: '/api/admin/knowledge/vector/rebuild',
    method: 'POST',
  })
  await adminGetKnowledgeIndexJob(11, signal)
  expect(request).toHaveBeenLastCalledWith({
    url: '/api/admin/knowledge/index-jobs/11',
    method: 'GET',
    signal,
  })
  await adminRetryKnowledgeIndexJob(11)
  expect(request).toHaveBeenLastCalledWith({
    url: '/api/admin/knowledge/index-jobs/11/retry',
    method: 'POST',
  })
})
