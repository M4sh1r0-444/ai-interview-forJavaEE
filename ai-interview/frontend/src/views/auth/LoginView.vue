<script setup lang="ts">
import { onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Lock, User } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'

import { BizError } from '@/api/http'
import TraceIdText from '@/components/common/TraceIdText.vue'
import { useAuthStore } from '@/stores/auth'
import type { Role } from '@/types/auth'
import { ERROR_CODE_MESSAGES, STORAGE_KEYS } from '@/utils/constants'
import { resolveLoginTarget } from '@/utils/navigation'
import { readRaw, removeRaw, writeRaw } from '@/utils/storage'

interface LoginForm {
  username: string
  password: string
}

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()

const formRef = ref<FormInstance>()
const form = reactive<LoginForm>({ username: '', password: '' })
const remember = ref(false)
const loading = ref(false)
const formError = ref('')
const traceId = ref('')
const cooldown = ref(0)
let cooldownTimer: number | null = null

const rules: FormRules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
}

onMounted(() => {
  const remembered = readRaw(STORAGE_KEYS.rememberUsername)
  const presetUsername = typeof route.query.username === 'string' ? route.query.username : ''
  if (presetUsername) {
    form.username = presetUsername
    remember.value = true
  } else if (remembered) {
    form.username = remembered
    remember.value = true
  }
})

onBeforeUnmount(() => {
  if (cooldownTimer != null) {
    window.clearInterval(cooldownTimer)
    cooldownTimer = null
  }
})

function startCooldown(seconds: number): void {
  cooldown.value = seconds
  if (cooldownTimer != null) window.clearInterval(cooldownTimer)
  cooldownTimer = window.setInterval(() => {
    cooldown.value -= 1
    if (cooldown.value <= 0) {
      cooldown.value = 0
      if (cooldownTimer != null) {
        window.clearInterval(cooldownTimer)
        cooldownTimer = null
      }
    }
  }, 1000)
}

function fillDemo(username: string, password: string): void {
  form.username = username
  form.password = password
  formError.value = ''
}

function handleError(error: unknown): void {
  if (!(error instanceof BizError)) {
    formError.value = '登录失败，请稍后重试'
    return
  }
  traceId.value = error.traceId ?? ''
  switch (error.code) {
    case 10002:
      formError.value = '用户名或密码错误，请重新输入'
      break
    case 10003:
      formError.value = '账号已被禁用，请联系管理员'
      void ElMessageBox.alert('该账号已被管理员禁用，请联系管理员处理后再登录。', '无法登录', {
        type: 'warning',
        confirmButtonText: '我知道了',
      }).catch(() => undefined)
      break
    case 42901:
      startCooldown(60)
      formError.value = `登录尝试过于频繁，请 ${cooldown.value} 秒后再试`
      break
    case 40001:
      formError.value = error.message || ERROR_CODE_MESSAGES[40001]
      break
    case 50001:
      formError.value = '服务器暂时不可用，请稍后重试'
      break
    default:
      formError.value = error.message || ERROR_CODE_MESSAGES[-1]
  }
}

async function handleSubmit(): Promise<void> {
  if (loading.value || cooldown.value > 0) return
  formError.value = ''
  traceId.value = ''
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  loading.value = true
  try {
    const user = await auth.login({ username: form.username.trim(), password: form.password })
    if (remember.value) {
      writeRaw(STORAGE_KEYS.rememberUsername, form.username.trim())
    } else {
      removeRaw(STORAGE_KEYS.rememberUsername)
    }
    ElMessage.success(`欢迎回来，${user.realName || user.username}`)
    const target = resolveLoginTarget(route.query.redirect, user.role as Role)
    await router.replace(target)
  } catch (error) {
    handleError(error)
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="auth-form">
    <header class="auth-form__header">
      <h2 class="auth-form__title">欢迎回来</h2>
      <p class="auth-form__subtitle">登录后继续你的模拟面试与能力提升计划。</p>
    </header>

    <el-form
      ref="formRef"
      :model="form"
      :rules="rules"
      label-position="top"
      size="large"
      class="auth-form__body"
      @submit.prevent="handleSubmit"
    >
      <el-form-item label="用户名" prop="username">
        <el-input
          v-model="form.username"
          :prefix-icon="User"
          placeholder="请输入用户名"
          autocomplete="username"
          maxlength="50"
          clearable
          data-testid="login-username"
        />
      </el-form-item>

      <el-form-item label="密码" prop="password">
        <el-input
          v-model="form.password"
          :prefix-icon="Lock"
          type="password"
          show-password
          placeholder="请输入密码"
          autocomplete="current-password"
          maxlength="32"
          data-testid="login-password"
        />
      </el-form-item>

      <div class="auth-form__row">
        <el-checkbox v-model="remember">记住用户名</el-checkbox>
        <span class="auth-form__hint">此选项不会保存密码</span>
      </div>

      <div v-if="formError" class="auth-form__error" role="alert" data-testid="login-error">
        <span>{{ formError }}</span>
      </div>
      <TraceIdText v-if="traceId" :trace-id="traceId" class="auth-form__trace" />

      <el-button
        type="primary"
        native-type="submit"
        size="large"
        class="auth-form__submit"
        data-testid="login-submit"
        :loading="loading"
        :disabled="cooldown > 0"
      >
        {{ cooldown > 0 ? `请等待 ${cooldown}s` : loading ? '登录中…' : '登录' }}
      </el-button>
    </el-form>

    <div class="auth-form__switch">
      还没有账号？
      <router-link :to="{ name: 'register' }">立即注册</router-link>
    </div>

    <div class="auth-form__demo">
      <p class="auth-form__demo-title">演示账号</p>
      <div class="auth-form__demo-list">
        <button type="button" class="demo-account" @click="fillDemo('demo01', '123456')">
          <span class="demo-account__role">学生</span>
          <span class="demo-account__name">demo01</span>
        </button>
        <button type="button" class="demo-account" @click="fillDemo('admin', 'Admin@123456')">
          <span class="demo-account__role demo-account__role--admin">管理员</span>
          <span class="demo-account__name">admin</span>
        </button>
      </div>
      <p class="auth-form__demo-note">选择账号即可填入表单。确认后再点登录。</p>
    </div>
  </div>
</template>

<style scoped src="./auth-form.css"></style>
<style scoped>
.auth-form__row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 0 var(--space-2);
  margin: -4px 0 var(--space-2);
}

.auth-form__hint,
.auth-form__demo-note {
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
}

.auth-form__demo {
  padding-top: var(--space-4);
  border-top: 1px solid var(--color-border);
}

.auth-form__demo-title {
  font-weight: 600;
}

.auth-form__demo-list {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--space-2);
  margin-block: var(--space-2);
}

.demo-account {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: center;
  gap: 2px var(--space-2);
  min-height: 44px;
  padding: 6px 8px;
  border: 1px solid var(--color-border-strong);
  border-radius: var(--radius-lg);
  background: var(--color-bg);
  color: var(--color-text);
  font-size: var(--font-size-sm);
  cursor: pointer;
  transition: background-color var(--transition-fast);
}

.demo-account:hover {
  background: var(--color-primary-soft);
}

.demo-account__role {
  color: var(--color-success);
  font-weight: 600;
}

.demo-account__role--admin {
  color: var(--color-warning);
}

.demo-account__name {
  font-family: var(--font-mono);
}
</style>
