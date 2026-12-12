<script setup lang="ts">
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Lock } from '@element-plus/icons-vue'

import GlassPanel from '@/components/common/GlassPanel.vue'

import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const auth = useAuthStore()

async function goHome(): Promise<void> {
  await router.replace(auth.isAuthenticated ? auth.homePath : { name: 'login' })
}

async function logout(): Promise<void> {
  await auth.logout()
  ElMessage.success('已退出登录')
  await router.replace({ name: 'login' })
}
</script>

<template>
  <main class="error-page">
    <GlassPanel tone="strong" class="error-page__card" :padded="false">
      <div class="error-page__icon error-page__icon--warning" aria-hidden="true">
        <el-icon :size="34"><Lock /></el-icon>
      </div>
      <p class="error-page__code">403</p>
      <h1 class="error-page__title">当前账号无权访问该页面</h1>
      <p class="error-page__description">
        你的账号角色不具备此页面所需权限。若认为这是误判，请联系管理员确认账号权限。
      </p>
      <div class="error-page__actions">
        <el-button type="primary" size="large" @click="goHome">返回首页</el-button>
        <el-button size="large" @click="logout">退出登录</el-button>
      </div>
      <p class="error-page__footer">AI 模拟面试与能力提升平台 · 403 Forbidden</p>
    </GlassPanel>
  </main>
</template>

<style scoped src="./error-page.css"></style>
