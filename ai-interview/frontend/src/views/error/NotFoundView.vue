<script setup lang="ts">
import { useRouter } from 'vue-router'
import { Compass } from '@element-plus/icons-vue'

import GlassPanel from '@/components/common/GlassPanel.vue'

import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const auth = useAuthStore()

async function goHome(): Promise<void> {
  await router.replace(auth.isAuthenticated ? auth.homePath : { name: 'login' })
}
</script>

<template>
  <main class="error-page">
    <GlassPanel tone="strong" class="error-page__card" :padded="false">
      <div class="error-page__icon" aria-hidden="true">
        <el-icon :size="34"><Compass /></el-icon>
      </div>
      <p class="error-page__code">404</p>
      <h1 class="error-page__title">页面或面试记录不存在</h1>
      <p class="error-page__description">
        你访问的地址可能已被移除、拼写有误，或该记录不属于当前账号。请检查链接后重试。
      </p>
      <div class="error-page__actions">
        <el-button type="primary" size="large" @click="goHome">返回首页</el-button>
        <el-button size="large" @click="router.back()">返回上一页</el-button>
      </div>
      <p class="error-page__footer">AI 模拟面试与能力提升平台 · 404 Not Found</p>
    </GlassPanel>
  </main>
</template>

<style scoped src="./error-page.css"></style>
