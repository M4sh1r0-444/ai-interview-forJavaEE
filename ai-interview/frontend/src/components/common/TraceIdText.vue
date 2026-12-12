<script setup lang="ts">
import { onBeforeUnmount, ref } from 'vue'
import { CopyDocument } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'

const props = defineProps<{
  traceId: string
  label?: string
}>()

const copied = ref(false)
let resetTimer: number | undefined
onBeforeUnmount(() => window.clearTimeout(resetTimer))

async function writeClipboard(text: string): Promise<boolean> {
  try {
    if (navigator.clipboard?.writeText) {
      await navigator.clipboard.writeText(text)
      return true
    }
  } catch {
    // 剪贴板权限被拒时走兜底
  }
  const previous = document.activeElement
  const textarea = document.createElement('textarea')
  try {
    textarea.value = text
    textarea.setAttribute('readonly', '')
    textarea.style.position = 'fixed'
    textarea.style.opacity = '0'
    document.body.appendChild(textarea)
    textarea.select()
    return document.execCommand('copy')
  } catch {
    return false
  } finally {
    textarea.remove()
    if (previous instanceof HTMLElement) previous.focus({ preventScroll: true })
  }
}

async function copyTraceId(): Promise<void> {
  const ok = await writeClipboard(props.traceId)
  if (!ok) {
    ElMessage.warning('复制失败，请手动选中 traceId')
    return
  }
  copied.value = true
  ElMessage.success('traceId 已复制，可反馈给管理员排查')
  window.clearTimeout(resetTimer)
  resetTimer = window.setTimeout(() => {
    copied.value = false
  }, 2000)
}
</script>

<template>
  <span class="trace-id" :title="traceId">
    <span class="trace-id__label">{{ label ?? 'traceId' }}</span>
    <code class="trace-id__value">{{ traceId }}</code>
    <el-button
      link
      type="primary"
      size="small"
      class="trace-id__copy"
      aria-label="复制 traceId"
      @click.stop="copyTraceId"
    >
      <el-icon><CopyDocument /></el-icon>
      {{ copied ? '已复制' : '复制' }}
    </el-button>
  </span>
</template>

<style scoped>
.trace-id {
  display: inline-flex;
  align-items: center;
  gap: var(--space-2);
  max-width: 100%;
  min-width: 0;
  padding: var(--space-1) var(--space-3);
  border: 1px dashed var(--color-border-strong);
  border-radius: var(--radius-md);
  background: var(--color-cream);
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
  line-height: 1.7;
}

.trace-id__label {
  flex: none;
  font-weight: 600;
}

.trace-id__value {
  min-width: 0;
  overflow-wrap: anywhere;
  user-select: all;
  color: var(--color-text);
}

.trace-id__copy {
  flex: none;
  font-size: inherit;
}
</style>
