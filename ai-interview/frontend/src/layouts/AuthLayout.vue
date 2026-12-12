<script setup lang="ts">
import { ChatDotRound, DataAnalysis, TrendCharts } from '@element-plus/icons-vue'

import GlassPanel from '@/components/common/GlassPanel.vue'
import HandbookArt from '@/components/layout/HandbookArt.vue'

const features = [
  {
    icon: ChatDotRound,
    title: '多轮模拟',
    description: '用文字或语音作答，练习应对面试官的追问。',
  },
  { icon: DataAnalysis, title: '逐题复盘', description: '对照作答记录，了解每项评分的依据。' },
  { icon: TrendCharts, title: '跟踪成长', description: '查看能力变化，找到下一次练习的重点。' },
]
</script>

<template>
  <main class="auth-layout">
    <section class="auth-brand" aria-label="平台介绍">
      <div class="auth-brand__content">
        <div class="auth-brand__mark">
          <img src="/favicon.svg" width="44" height="44" alt="" />
          <span>Java EE 课程设计</span>
        </div>
        <h1 class="auth-brand__title">AI 模拟面试<br />与能力提升平台</h1>
        <HandbookArt class="auth-brand__art" />
        <ul class="auth-brand__features">
          <li v-for="feature in features" :key="feature.title">
            <el-icon :size="20" aria-hidden="true"><component :is="feature.icon" /></el-icon>
            <strong>{{ feature.title }}</strong>
            <span>{{ feature.description }}</span>
          </li>
        </ul>
      </div>
    </section>

    <section class="auth-panel">
      <GlassPanel tone="strong" :padded="false" class="auth-panel__card">
        <router-view />
      </GlassPanel>
      <p class="auth-panel__copyright">© 2026 AI 模拟面试与能力提升平台</p>
    </section>
  </main>
</template>

<style scoped>
.auth-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(460px, 1fr);
  min-height: calc(100vh - var(--offline-height, 0px));
  min-height: calc(100dvh - var(--offline-height, 0px));
}

.auth-brand {
  display: grid;
  place-items: center;
  padding: var(--space-7) clamp(32px, 5vw, 64px);
  background: var(--color-linen);
  border-right: 1px solid var(--color-border);
  border-radius: 0 var(--radius-2xl) var(--radius-2xl) 0;
}

.auth-brand__content {
  width: min(100%, 500px);
}

.auth-brand__mark {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  font-size: var(--font-size-sm);
  font-weight: 500;
}

.auth-brand__title {
  margin-top: var(--space-6);
  font: 500 clamp(40px, 3.8vw, 56px) / 1.24 var(--font-serif);
}

.auth-brand__art {
  display: block;
  width: min(80%, 38vh, 360px);
  margin: var(--space-3) 0 var(--space-5) auto;
}

.auth-brand__features {
  display: grid;
  gap: var(--space-4);
  margin: 0;
  padding: var(--space-5) 0 0;
  border-top: 1px solid var(--color-border);
  list-style: none;
}

.auth-brand__features li {
  display: grid;
  grid-template-columns: auto auto 1fr;
  gap: var(--space-3);
  align-items: baseline;
}

.auth-brand__features .el-icon {
  align-self: start;
  margin-top: 3px;
  color: var(--color-success);
}

.auth-brand__features strong {
  font-weight: 600;
}

.auth-brand__features span {
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
}

.auth-panel {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: var(--space-5);
  padding: var(--space-6) var(--space-5);
  min-width: 0;
}

.auth-panel__card {
  width: min(100%, 464px);
  padding: var(--space-6);
}

.auth-panel__copyright {
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
  text-align: center;
}

@media (max-width: 960px) {
  .auth-layout {
    grid-template-columns: minmax(0, 1fr);
    grid-template-rows: auto 1fr;
  }

  .auth-brand {
    padding: var(--space-5);
    border-right: none;
    border-bottom: 1px solid var(--color-border);
    border-radius: 0 0 var(--radius-2xl) var(--radius-2xl);
  }

  .auth-brand__content {
    display: flex;
    align-items: center;
    justify-content: center;
    gap: var(--space-4);
  }

  .auth-brand__title {
    margin: 0;
    font-size: clamp(28px, 4vw, 32px);
  }

  .auth-brand__mark span,
  .auth-brand__features {
    display: none;
  }

  .auth-brand__art {
    width: 140px;
    margin: 0 0 0 auto;
  }

  .auth-panel {
    justify-content: flex-start;
    padding: var(--space-5) var(--space-4);
  }
}

@media (max-width: 520px) {
  .auth-brand {
    padding: var(--space-4);
  }

  .auth-brand__art {
    display: none;
  }

  .auth-panel {
    gap: var(--space-4);
    padding: var(--space-4) var(--space-3);
  }

  .auth-panel__card {
    padding: var(--space-5) var(--space-4);
  }
}
</style>
