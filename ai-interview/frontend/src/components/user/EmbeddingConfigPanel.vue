<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  deleteEmbeddingConfig,
  getEmbeddingConfig,
  saveEmbeddingConfig,
  testEmbeddingConfig,
} from '@/api/aiConfig'
import { errorMessage } from '@/api/http'
import GlassPanel from '@/components/common/GlassPanel.vue'
import type { AiConfigTestVO, EmbeddingConfigVO } from '@/types/aiConfig'

const config = ref<EmbeddingConfigVO | null>(null)
const loading = ref(true)
const saving = ref(false)
const testing = ref(false)
const error = ref('')
const testResult = ref<AiConfigTestVO | null>(null)
const form = reactive({ apiUrl: '', apiKey: '', model: '', dimensions: 1024 })
const busy = computed(() => loading.value || saving.value || testing.value)
const keyBroken = computed(() => !!config.value?.hasApiKey && !config.value.apiKeyMasked)
const statusText = computed(() => {
  if (keyBroken.value) return '密钥不可用'
  if (!config.value?.hasApiKey || !config.value.apiUrl) return '未配置'
  return config.value.source === 'DATABASE' ? '已保存平台配置' : '使用环境配置'
})
const validUrl = computed(() => {
  try {
    const url = new URL(form.apiUrl.trim())
    return (
      ['http:', 'https:'].includes(url.protocol) &&
      !url.username &&
      !url.password &&
      !url.search &&
      !url.hash &&
      url.pathname.replace(/\/+$/, '').endsWith('/embeddings') &&
      form.apiUrl.trim().length <= 500
    )
  } catch {
    return false
  }
})
const valid = computed(
  () =>
    validUrl.value &&
    form.model.trim().length > 0 &&
    form.model.trim().length <= 100 &&
    form.apiKey.length <= 200 &&
    (form.apiKey.trim() !== '' || (!!config.value?.hasApiKey && !keyBroken.value)) &&
    Number.isInteger(form.dimensions) &&
    form.dimensions >= 1 &&
    form.dimensions <= 8192,
)
const dirty = computed(
  () =>
    form.apiUrl.trim() !== config.value?.apiUrl ||
    form.model.trim() !== config.value?.model ||
    form.dimensions !== config.value?.dimensions ||
    form.apiKey.trim() !== '',
)

function reset(): void {
  form.apiUrl = config.value?.apiUrl ?? ''
  form.model = config.value?.model ?? 'text-embedding-v4'
  form.dimensions = config.value?.dimensions ?? 1024
  form.apiKey = ''
  error.value = ''
  testResult.value = null
}

function payload() {
  return {
    apiUrl: form.apiUrl.trim(),
    apiKey: form.apiKey.trim() || undefined,
    model: form.model.trim(),
    dimensions: form.dimensions,
  }
}

async function load(): Promise<void> {
  loading.value = true
  error.value = ''
  try {
    config.value = await getEmbeddingConfig()
    reset()
  } catch (cause) {
    error.value = errorMessage(cause, 'Embedding 配置加载失败')
  } finally {
    loading.value = false
  }
}

async function save(): Promise<void> {
  if (!valid.value || busy.value) return
  saving.value = true
  error.value = ''
  testResult.value = null
  try {
    config.value = await saveEmbeddingConfig(payload())
    reset()
    ElMessage.success('Embedding 配置已保存')
  } catch (cause) {
    error.value = errorMessage(cause, 'Embedding 配置保存失败')
  } finally {
    saving.value = false
  }
}

async function runTest(): Promise<void> {
  if (!valid.value || busy.value) return
  testing.value = true
  error.value = ''
  testResult.value = null
  try {
    testResult.value = await testEmbeddingConfig(payload())
  } catch (cause) {
    error.value = errorMessage(cause, 'Embedding 测试请求失败')
  } finally {
    testing.value = false
  }
}

async function restoreEnvironment(): Promise<void> {
  try {
    await ElMessageBox.confirm(
      '清除页面保存的 Embedding 配置后，将使用服务启动时加载的环境配置。模型或维度变化时需要重新构建匹配的索引。',
      '恢复环境配置',
      { confirmButtonText: '恢复', cancelButtonText: '取消', type: 'warning' },
    )
  } catch {
    return
  }
  saving.value = true
  error.value = ''
  try {
    await deleteEmbeddingConfig()
    config.value = await getEmbeddingConfig()
    reset()
    ElMessage.success('已恢复环境配置')
  } catch (cause) {
    error.value = errorMessage(cause, '恢复环境配置失败')
  } finally {
    saving.value = false
  }
}

watch(form, () => {
  testResult.value = null
})
onMounted(load)
</script>

<template>
  <GlassPanel
    class="embedding-config"
    :padded="false"
    v-loading="loading"
    data-testid="embedding-config"
  >
    <header class="embedding-config__header">
      <div>
        <h2>Embedding 向量服务</h2>
        <p>全平台知识库共用，用于知识索引和面试检索，由管理员维护。</p>
      </div>
      <el-tag v-if="config" :type="keyBroken ? 'warning' : 'info'" effect="plain" round>
        {{ statusText }}
      </el-tag>
    </header>

    <el-form v-if="config" label-width="88px" class="embedding-config__form" @submit.prevent>
      <el-form-item label="接口地址">
        <el-input
          v-model="form.apiUrl"
          :disabled="busy"
          maxlength="500"
          placeholder="https://服务商地址/compatible-mode/v1/embeddings"
          data-testid="embedding-url"
        />
        <span class="embedding-config__hint">填写以 /embeddings 结尾的完整接口地址。</span>
      </el-form-item>
      <el-form-item label="API Key">
        <el-input
          v-model="form.apiKey"
          :disabled="busy"
          type="password"
          show-password
          autocomplete="new-password"
          maxlength="200"
          :placeholder="
            config.hasApiKey && !keyBroken ? '已配置，留空则保留' : '请输入 Embedding API Key'
          "
          data-testid="embedding-key"
        />
        <span v-if="config.apiKeyMasked" class="embedding-config__hint"
          >当前密钥 {{ config.apiKeyMasked }}</span
        >
        <span v-if="keyBroken" class="embedding-config__error"
          >密钥无法解密，请重新填写并保存。</span
        >
      </el-form-item>
      <el-form-item label="模型名称">
        <el-input
          v-model="form.model"
          :disabled="busy"
          maxlength="100"
          placeholder="text-embedding-v4"
          data-testid="embedding-model"
        />
      </el-form-item>
      <el-form-item label="向量维度">
        <el-input-number
          v-model="form.dimensions"
          :disabled="busy"
          :min="1"
          :max="8192"
          :precision="0"
          controls-position="right"
          data-testid="embedding-dimensions"
        />
      </el-form-item>

      <p class="embedding-config__notice">
        模型或维度变化后，需要重建并切换匹配的向量索引；索引不匹配期间面试检索会回退全文。
      </p>
      <p
        v-if="testResult"
        role="status"
        data-testid="embedding-test-result"
        :class="testResult.ok ? 'embedding-config__success' : 'embedding-config__error'"
      >
        {{ testResult.message
        }}{{ testResult.ok ? `，耗时 ${testResult.latencyMs ?? '—'} ms` : '' }}
      </p>
      <div class="embedding-config__actions">
        <el-button
          type="primary"
          :loading="saving"
          :disabled="!valid || (!dirty && config.source === 'DATABASE') || busy"
          data-testid="embedding-save"
          @click="save"
          >保存 Embedding 配置</el-button
        >
        <el-button
          :loading="testing"
          :disabled="!valid || busy"
          data-testid="embedding-test"
          @click="runTest"
          >测试连通性</el-button
        >
        <el-button :disabled="!dirty || busy" @click="reset">放弃修改</el-button>
        <el-button
          v-if="config.source === 'DATABASE'"
          :disabled="busy"
          data-testid="embedding-restore"
          @click="restoreEnvironment"
          >恢复环境配置</el-button
        >
      </div>
    </el-form>
    <div v-if="error" class="embedding-config__load-error" role="alert">
      <p class="embedding-config__error">{{ error }}</p>
      <el-button v-if="!config" :disabled="busy" @click="load">重新加载</el-button>
    </div>
  </GlassPanel>
</template>

<style scoped>
.embedding-config__header {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-3);
  padding: var(--space-4) var(--space-5);
  border-bottom: 1px solid rgba(255, 255, 255, 0.46);
}
.embedding-config__header h2 {
  font-size: var(--font-size-md);
  font-weight: 700;
}
.embedding-config__header p,
.embedding-config__hint {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  line-height: 1.6;
}
.embedding-config__form,
.embedding-config__load-error {
  padding: var(--space-4) var(--space-5);
}
.embedding-config__hint {
  display: block;
  width: 100%;
  margin-top: 4px;
}
.embedding-config__notice {
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
  line-height: 1.7;
  margin-bottom: var(--space-3);
}
.embedding-config__error {
  color: var(--color-danger);
  font-size: var(--font-size-xs);
}
.embedding-config__success {
  color: var(--color-success);
  font-size: var(--font-size-xs);
}
.embedding-config__actions {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
  margin-top: var(--space-3);
}
.embedding-config__actions :deep(.el-button + .el-button) {
  margin-left: 0;
}
@media (max-width: 640px) {
  .embedding-config__header,
  .embedding-config__form,
  .embedding-config__load-error {
    padding-left: var(--space-4);
    padding-right: var(--space-4);
  }
}
</style>
