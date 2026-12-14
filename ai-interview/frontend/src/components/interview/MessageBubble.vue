<script setup lang="ts">
import { computed } from 'vue'
import { Headset, Microphone, UserFilled } from '@element-plus/icons-vue'

import type { OptimisticState } from '@/stores/interview'
import type { MessageVO } from '@/types/interview'
import { formatDurationMs, formatTime } from '@/utils/format'

const props = withDefaults(
  defineProps<{
    message: MessageVO
    optimisticState?: OptimisticState | null
    /** AUDIO 且服务端已有 audioPath 时可回放（F4-3） */
    replayable?: boolean
    playing?: boolean
    loading?: boolean
  }>(),
  { optimisticState: null, replayable: false, playing: false, loading: false },
)

defineEmits<{
  replay: []
}>()

const isAi = computed(() => props.message.speaker === 'AI')
const isAudio = computed(() => props.message.inputType === 'AUDIO')
const aiLabel = computed(() => {
  if (!isAi.value) return '我'
  const index = props.message.followupIndex
  if (index == null) return 'AI 面试官'
  return index > 0 ? `AI 面试官 · 追问 ${index}` : 'AI 面试官 · 主问题'
})

const statusText = computed(() => {
  if (props.optimisticState === 'pending') return '发送中…'
  if (props.optimisticState === 'sent') return '已送达'
  if (props.optimisticState === 'failed') return '发送失败，内容已保留'
  return ''
})
</script>

<template>
  <article
    class="bubble"
    :class="[
      isAi ? 'bubble--ai' : 'bubble--user',
      props.optimisticState === 'failed' ? 'bubble--failed' : '',
    ]"
    :data-testid="isAi ? 'message-ai' : 'message-user'"
  >
    <div class="bubble__avatar" aria-hidden="true">
      <span v-if="isAi" class="bubble__avatar-text">AI</span>
      <el-icon v-else :size="16"><UserFilled /></el-icon>
    </div>

    <div class="bubble__body">
      <header class="bubble__meta">
        <span class="bubble__speaker">{{ aiLabel }}</span>
        <span v-if="isAudio" class="bubble__audio-tag">
          <el-icon :size="12"><Microphone /></el-icon>
          语音
        </span>
        <span class="bubble__round">第 {{ message.roundNo + 1 }} 题</span>
        <time class="bubble__time" :datetime="message.createdAt">
          {{ formatTime(message.createdAt) }}
        </time>
      </header>

      <div class="bubble__content">{{ message.contentText }}</div>

      <p
        v-if="isAudio && message.asrText && message.asrText !== message.contentText"
        class="bubble__asr"
      >
        转写：{{ message.asrText }}
      </p>
      <p v-if="isAudio && message.audioDurationMs" class="bubble__audio-duration">
        录音时长 {{ formatDurationMs(message.audioDurationMs) }}
      </p>

      <div v-if="isAudio && replayable" class="bubble__replay">
        <el-button
          text
          size="small"
          :loading="loading"
          :data-testid="`message-replay-${message.id}`"
          @click="$emit('replay')"
        >
          <el-icon><Headset /></el-icon>
          {{ playing ? '回放中…' : '回放录音' }}
        </el-button>
      </div>

      <p
        role="status"
        v-if="statusText"
        class="bubble__status"
        :class="`bubble__status--${optimisticState}`"
      >
        {{ statusText }}
      </p>
    </div>
  </article>
</template>

<style scoped>
.bubble {
  display: flex;
  align-items: flex-start;
  gap: var(--space-3);
  flex: none;
  max-width: 100%;
  overflow-wrap: anywhere;
}

.bubble--user {
  flex-direction: row-reverse;
}

.bubble__avatar {
  display: grid;
  flex: none;
  place-items: center;
  width: 34px;
  height: 34px;
  margin-top: 2px;
  border: 1px solid var(--color-border);
  border-radius: 12px;
  background: var(--color-bark);
  color: var(--color-cream);
  font-size: var(--font-size-xs);
  font-weight: 700;
}

.bubble__avatar-text {
  font-size: var(--font-size-xs);
  font-weight: 800;
  letter-spacing: 0.02em;
}

.bubble--user .bubble__avatar {
  background: var(--color-success);
  color: var(--color-cream);
}

.bubble__body {
  min-width: 0;
  max-width: min(680px, calc(100% - 46px));
  padding: 12px 14px;
  border: 1px solid var(--color-border);
  border-radius: 16px 16px 16px 6px;
  background: var(--color-cream);
}

.bubble--user .bubble__body {
  border-color: var(--color-border);
  border-radius: 16px 16px 6px 16px;
  background: var(--color-success-light);
}

.bubble--failed .bubble__body {
  border-color: var(--color-danger);
  background: var(--color-danger-light);
}

.bubble__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
  font-size: var(--font-size-xs);
}

.bubble__speaker {
  color: var(--color-text);
  font-weight: 600;
}

.bubble__audio-tag {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  padding: 1px 7px;
  border-radius: var(--radius-pill);
  background: var(--color-success-light);
  color: var(--color-success);
  font-weight: 600;
}

.bubble__round,
.bubble__time {
  color: var(--color-text-tertiary);
}

.bubble__time {
  margin-left: auto;
  font-variant-numeric: tabular-nums;
}

.bubble__content {
  color: var(--color-text);
  line-height: 1.72;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.bubble__asr,
.bubble__audio-duration {
  margin-top: 8px;
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
}

.bubble__replay {
  margin-top: 4px;
}

.bubble__replay :deep(.el-button) {
  padding-left: 0;
  color: var(--color-primary);
  font-size: var(--font-size-xs);
}

.bubble__status {
  margin-top: 8px;
  font-size: var(--font-size-xs);
  font-weight: 600;
}

.bubble__status--pending,
.bubble__status--sent {
  color: var(--color-text-tertiary);
}

.bubble__status--failed {
  color: var(--color-danger);
}

@media (max-width: 640px) {
  .bubble {
    gap: 8px;
  }
  .bubble__meta {
    gap: 2px 8px;
  }
  .bubble__body {
    padding: 10px 12px;
    max-width: calc(100% - 42px);
  }
}
</style>
