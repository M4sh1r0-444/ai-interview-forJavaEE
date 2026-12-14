<script setup lang="ts">
import { computed, ref } from 'vue'
import { Document, UploadFilled } from '@element-plus/icons-vue'

import GlassPanel from '@/components/common/GlassPanel.vue'
import ResumeNotice from '@/components/resume/ResumeNotice.vue'
import type { PositionVO } from '@/types/position'
import {
  RESUME_ACCEPT,
  RESUME_MAX_FILE_SIZE,
  formatFileSize,
  validateResumeFile,
} from '@/utils/resume'

/**
 * 简历上传面板：只做文件选择/拖拽、客户端预校验与提示，
 * 不直接调用 API；提交由页面统一编排（计划 §5.6）。
 */
const props = withDefaults(
  defineProps<{
    positions?: PositionVO[]
    positionsLoading?: boolean
    positionsError?: string
    submitting?: boolean
    progress?: number
    errorText?: string
    errorCode?: number | null
    traceId?: string
    quotaExceeded?: boolean
  }>(),
  {
    positions: () => [],
    positionsLoading: false,
    positionsError: '',
    submitting: false,
    progress: 0,
    errorText: '',
    errorCode: null,
    traceId: '',
    quotaExceeded: false,
  },
)

const emit = defineEmits<{
  submit: [file: File, positionId?: number]
  'quota-action': []
  'retry-positions': []
  'clear-error': []
}>()

const fileInput = ref<HTMLInputElement | null>(null)
const dropZone = ref<HTMLElement | null>(null)
const selectedFile = ref<File | null>(null)
const positionId = ref<number | null>(null)
const fileError = ref('')
const dragging = ref(false)

const progressValue = computed(() =>
  Math.max(0, Math.min(100, Math.round(Number(props.progress) || 0))),
)
const submitLabel = computed(() => {
  if (!props.submitting) return '上传并开始分析'
  return progressValue.value > 0 ? `上传中 ${progressValue.value}%` : '上传中…'
})
const maxSizeLabel = computed(() => formatFileSize(RESUME_MAX_FILE_SIZE))

function openPicker(): void {
  if (props.submitting) return
  fileInput.value?.click()
}

function clearFile(): void {
  selectedFile.value = null
  fileError.value = ''
  if (fileInput.value) fileInput.value.value = ''
  emit('clear-error')
}

function selectFile(file: File): void {
  emit('clear-error')
  const result = validateResumeFile(file)
  if (!result.ok) {
    selectedFile.value = null
    fileError.value = result.message
    return
  }
  fileError.value = ''
  selectedFile.value = file
}

function handleInputChange(event: Event): void {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  // 立即清空 input，保证同一个文件移除后可再次选择
  input.value = ''
  if (file) selectFile(file)
}

function handleDragEnter(event: DragEvent): void {
  event.preventDefault()
  if (props.submitting) return
  dragging.value = true
}

function handleDragOver(event: DragEvent): void {
  event.preventDefault()
  if (!props.submitting) dragging.value = true
}

function handleDragLeave(event: DragEvent): void {
  const current = event.currentTarget as HTMLElement | null
  const next = event.relatedTarget as Node | null
  if (current && next && current.contains(next)) return
  dragging.value = false
}

function handleDrop(event: DragEvent): void {
  event.preventDefault()
  dragging.value = false
  if (props.submitting) return
  const file = event.dataTransfer?.files?.[0]
  if (file) selectFile(file)
}

function submit(): void {
  if (props.submitting) return
  const file = selectedFile.value
  if (!file) {
    fileError.value = '请选择要上传的简历文件'
    return
  }
  const result = validateResumeFile(file)
  if (!result.ok) {
    fileError.value = result.message
    selectedFile.value = null
    return
  }
  emit('submit', file, positionId.value ?? undefined)
}

defineExpose({
  /** 上传成功后由页面调用，保留岗位选择避免连续上传时重复选择 */
  reset(): void {
    selectedFile.value = null
    fileError.value = ''
    if (fileInput.value) fileInput.value.value = ''
  },
  /** 失败简历“重新上传”时滚动并聚焦上传区 */
  focus(): void {
    dropZone.value?.scrollIntoView({ block: 'center' })
    dropZone.value?.focus({ preventScroll: true })
  },
})
</script>

<template>
  <GlassPanel tone="strong" class="upload-panel" data-testid="resume-upload">
    <header class="upload-panel__head">
      <h2 class="upload-panel__title">上传简历</h2>
      <p class="upload-panel__subtitle">系统会先隐藏联系方式，再解析简历并生成六维分析。</p>
    </header>

    <div class="upload-panel__field">
      <label class="upload-panel__label" for="resume-position">分析对照岗位（可选）</label>
      <el-select
        id="resume-position"
        v-model="positionId"
        class="upload-panel__select"
        placeholder="通用分析（不绑定岗位）"
        size="large"
        clearable
        :loading="positionsLoading"
        :disabled="submitting"
        data-testid="resume-position"
      >
        <el-option
          v-for="position in positions"
          :key="position.id"
          :label="position.name"
          :value="position.id"
        />
      </el-select>
      <p class="upload-panel__hint">不选岗位时使用通用技能词典。所选岗位只影响技能匹配得分。</p>
      <p v-if="positionsError" class="upload-panel__warn" role="alert">
        岗位列表加载失败：{{ positionsError }}
        <el-button link type="primary" size="small" @click="$emit('retry-positions')">
          重试
        </el-button>
      </p>
    </div>

    <div
      ref="dropZone"
      class="drop-zone"
      :class="{ 'drop-zone--dragging': dragging, 'drop-zone--disabled': submitting }"
      role="button"
      :tabindex="submitting ? -1 : 0"
      :aria-disabled="submitting"
      aria-label="拖拽或点击选择简历文件"
      @click="openPicker"
      @keydown.enter.prevent="openPicker"
      @keydown.space.prevent="openPicker"
      @dragenter="handleDragEnter"
      @dragover="handleDragOver"
      @dragleave="handleDragLeave"
      @drop="handleDrop"
    >
      <input
        ref="fileInput"
        type="file"
        class="drop-zone__input"
        :accept="RESUME_ACCEPT"
        :disabled="submitting"
        data-testid="resume-upload-input"
        @click.stop
        @change="handleInputChange"
      />
      <span class="drop-zone__icon" aria-hidden="true">
        <el-icon :size="28"><UploadFilled /></el-icon>
      </span>
      <p v-if="dragging" class="drop-zone__title"><strong>松开即可选择文件</strong></p>
      <p v-else class="drop-zone__title"><strong>拖拽简历到这里</strong>，或点击选择文件</p>
      <p class="drop-zone__hint">
        支持 PDF / DOCX / MD / TXT，单个文件 ≤ {{ maxSizeLabel }}；扫描件/图片型 PDF 无法解析
      </p>
      <p class="drop-zone__hint">.doc 老格式请先另存为 .docx 再上传</p>
    </div>

    <div v-if="selectedFile" class="file-chip" data-testid="resume-selected-file">
      <span class="file-chip__icon" aria-hidden="true">
        <el-icon><Document /></el-icon>
      </span>
      <span class="file-chip__name" :title="selectedFile.name">{{ selectedFile.name }}</span>
      <span class="file-chip__size">{{ formatFileSize(selectedFile.size) }}</span>
      <el-button link type="danger" size="small" :disabled="submitting" @click.stop="clearFile">
        移除
      </el-button>
    </div>

    <p v-if="fileError" class="upload-panel__error" role="alert" data-testid="resume-file-error">
      {{ fileError }}
    </p>

    <ResumeNotice
      v-if="errorText"
      :type="quotaExceeded ? 'warning' : 'error'"
      :title="errorText"
      :closable="!submitting"
      :data-testid="quotaExceeded ? 'resume-quota-error' : 'resume-upload-error'"
      @close="$emit('clear-error')"
    >
      <span v-if="errorCode != null" class="upload-panel__error-meta">错误码：{{ errorCode }}</span>
      <span v-if="traceId" class="upload-panel__error-meta">
        traceId：<code>{{ traceId }}</code>
      </span>
      <el-button
        v-if="quotaExceeded"
        link
        type="primary"
        size="small"
        data-testid="resume-quota-action"
        @click="$emit('quota-action')"
      >
        去清理旧简历
      </el-button>
    </ResumeNotice>

    <div v-if="submitting" class="upload-panel__progress" role="status">
      <el-progress
        aria-label="简历上传进度"
        :percentage="progressValue"
        :stroke-width="8"
        :show-text="false"
      />
      <p>正在上传并校验文件，请勿重复提交。</p>
    </div>

    <el-button
      type="primary"
      size="large"
      class="upload-panel__submit"
      :loading="submitting"
      :disabled="!selectedFile || submitting"
      data-testid="resume-upload-submit"
      @click="submit"
    >
      {{ submitLabel }}
    </el-button>

    <p class="upload-panel__policy">
      每个账号的简历保留数量和每日上传次数均有限制。删除旧简历可释放保留额度。
    </p>
  </GlassPanel>
</template>

<style scoped>
.upload-panel {
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
}

.upload-panel__head {
  display: flex;
  flex-direction: column;
  gap: var(--space-1);
}

.upload-panel__title {
  font-family: var(--font-serif);
  font-size: var(--font-size-section);
  font-weight: 500;
  color: var(--color-text);
}

.upload-panel__subtitle {
  color: var(--color-text-secondary);
  font-size: var(--font-size-base);
  line-height: 1.6;
}

.upload-panel__field {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
}

.upload-panel__label {
  color: var(--color-text-secondary);
  font-size: var(--font-size-base);
  font-weight: 600;
}

.upload-panel__select {
  width: 100%;
}

.upload-panel__hint {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  line-height: 1.6;
}

.upload-panel__warn {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--space-1);
  color: var(--color-warning);
  font-size: var(--font-size-xs);
}

.drop-zone {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: var(--space-2);
  padding: var(--space-5) var(--space-4);
  border: 2px dashed var(--color-border-strong);
  border-radius: var(--radius-lg);
  background: var(--color-cream);
  text-align: center;
  cursor: pointer;
  transition:
    border-color var(--transition-fast),
    background-color var(--transition-fast);
}

.drop-zone:not(.drop-zone--disabled):hover,
.drop-zone:focus-visible {
  border-color: var(--color-primary);
  background: var(--color-primary-soft);
}

.drop-zone--dragging {
  border-color: var(--color-primary);
  background: var(--color-primary-soft);
  border-style: solid;
  outline: 2px solid var(--color-focus);
  outline-offset: 2px;
}

.drop-zone--disabled {
  cursor: not-allowed;
  background: var(--color-disabled-bg);
}

.drop-zone__input {
  display: none;
}

.drop-zone__icon {
  display: grid;
  place-items: center;
  width: 52px;
  height: 52px;
  border-radius: var(--radius-lg);
  background: var(--color-success-light);
  color: var(--color-success);
}

.drop-zone__title {
  color: var(--color-text-secondary);
  font-size: var(--font-size-base);
}

.drop-zone__title strong {
  color: var(--color-text);
}

.drop-zone__hint {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  line-height: 1.6;
}

.file-chip {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  min-width: 0;
  padding: var(--space-2) var(--space-3);
  border: 1px solid var(--glass-border);
  border-radius: var(--radius-md);
  background: var(--color-cream);
}

.file-chip__icon {
  display: inline-flex;
  flex: none;
  color: var(--color-primary);
}

.file-chip__name {
  flex: 1;
  min-width: 0;
  overflow-wrap: anywhere;
  color: var(--color-text);
  font-size: var(--font-size-base);
  font-weight: 600;
}

.file-chip__size {
  flex: none;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  font-variant-numeric: tabular-nums;
}

.upload-panel__error {
  color: var(--color-danger);
  font-size: var(--font-size-base);
  line-height: 1.6;
}

.upload-panel__error-meta {
  display: block;
  margin-top: 2px;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  overflow-wrap: anywhere;
}

.upload-panel__progress {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
}

.upload-panel__progress p {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.upload-panel__submit {
  width: 100%;
}

.upload-panel__policy {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  line-height: 1.6;
  text-align: center;
}

@media (max-width: 640px) {
  .drop-zone {
    padding: var(--space-5) var(--space-3);
  }

  .file-chip {
    flex-wrap: wrap;
  }

  .file-chip__name {
    flex-basis: calc(100% - 28px);
  }
}
</style>
