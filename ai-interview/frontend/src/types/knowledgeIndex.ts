export type IndexJobStatus = 'QUEUED' | 'RUNNING' | 'SUCCEEDED' | 'FAILED' | 'CANCELLED'
export interface IndexJobAccepted {
  jobId: number
  jobType: string
  status: IndexJobStatus
  targetCollection: string
  indexVersion: string
}
export interface IndexJob extends IndexJobAccepted {
  scanCompleted: boolean
  total: number
  pending: number
  running: number
  retryWait: number
  succeeded: number
  failed: number
  skipped: number
  errorCode?: string | null
  errorSummary?: string | null
  manualRetryCount: number
  skippedSources?: Array<{ chunkId: number; sourceVersion: number; reason: string }>
}
