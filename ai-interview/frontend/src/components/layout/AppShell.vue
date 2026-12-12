<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowDown, Close, Expand, Fold } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'

import type { ShellMenuItem } from '@/components/layout/types'
import { useAuthStore } from '@/stores/auth'
import { useUiStore } from '@/stores/ui'

const props = withDefaults(
  defineProps<{
    variant: 'student' | 'admin'
    menuItems: ShellMenuItem[]
    brandTitle: string
    brandSubtitle: string
    homePath: string
    contentClass?: string
    /** 管理端菜单含 query（如评分权重）时，由布局显式指定高亮项。 */
    activeMenu?: string
  }>(),
  {
    contentClass: 'page-container',
  },
)

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const ui = useUiStore()

const sidebar = ref<HTMLElement>()
const menuToggle = ref<HTMLButtonElement>()
const userTrigger = ref<HTMLButtonElement>()
const mobileOpen = ref(false)
const isMobile = ref(false)
const isNarrow = ref(false)
/** 视口锁定布局下，页面滚动发生在内容区而不是 window。 */
const contentEl = ref<HTMLElement | null>(null)

const pageTitle = computed(() => {
  const selected = props.menuItems.find((item) => item.path === props.activeMenu)
  return selected?.label ?? route.meta.title ?? ''
})
const activeMenu = computed(() => props.activeMenu ?? route.meta.activeMenu ?? route.path)
const menuCollapsed = computed(() => ui.sidebarCollapsed && !isMobile.value)
const expanded = computed(() => (isMobile.value ? mobileOpen.value : !menuCollapsed.value))
const avatarText = computed(() => Array.from(auth.displayName)[0]?.toUpperCase())
const variantLabel = computed(() => (props.variant === 'admin' ? '管理控制台' : '学生端'))

function updateViewport(): void {
  if (
    !isMobile.value &&
    window.innerWidth < 900 &&
    sidebar.value?.contains(document.activeElement)
  ) {
    menuToggle.value?.focus()
  }
  isMobile.value = window.innerWidth < 900
  isNarrow.value = window.innerWidth < 768
  if (!isMobile.value) mobileOpen.value = false
}

onMounted(() => {
  updateViewport()
  window.addEventListener('resize', updateViewport)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', updateViewport)
})

watch(
  () => route.fullPath,
  async () => {
    mobileOpen.value = false
    // window 不再滚动，路由切换后需要手动把内容区拉回顶部。
    await nextTick()
    if (contentEl.value) contentEl.value.scrollTop = 0
  },
)

// 等 inert 和折叠状态写回 DOM 后再转移焦点，避免浏览器拒绝 focus。
watch(
  mobileOpen,
  (open) => {
    if (!open) {
      menuToggle.value?.focus()
      return
    }
    sidebar.value?.querySelector<HTMLElement>('.sidebar__close')?.focus()
  },
  { flush: 'post' },
)

function trapDrawerTab(event: KeyboardEvent): void {
  if (!mobileOpen.value || !sidebar.value) return
  const targets = sidebar.value.querySelectorAll<HTMLElement>('a[href], button, [tabindex="0"]')
  const first = targets[0]
  const last = targets[targets.length - 1]
  if (event.shiftKey ? event.target === first : event.target === last) {
    event.preventDefault()
    const destination = event.shiftKey ? last : first
    destination.focus()
  }
}

// Element Plus 的竖排菜单默认不参与 Tab 顺序，也未绑定方向键。
function onMenuKey(event: KeyboardEvent): void {
  const target = event.target
  if (
    !sidebar.value ||
    !(target instanceof HTMLElement) ||
    target.getAttribute('role') !== 'menuitem'
  )
    return
  if (event.key === 'Enter' || event.key === ' ') {
    event.preventDefault()
    target.click()
    return
  }
  const items = Array.from(sidebar.value.querySelectorAll<HTMLElement>('[role="menuitem"]'))
  const index = items.indexOf(target)
  const next: Record<string, number> = {
    ArrowUp: (index + items.length - 1) % items.length,
    ArrowDown: (index + 1) % items.length,
    Home: 0,
    End: items.length - 1,
  }
  if (next[event.key] != null) {
    event.preventDefault()
    items[next[event.key]].focus()
  }
}

function toggleSidebar(): void {
  if (isMobile.value) {
    mobileOpen.value = !mobileOpen.value
    return
  }
  ui.toggleSidebar()
}

async function handleLogout(): Promise<void> {
  // 下拉项会随浮层消失，让确认框以常驻的账号按钮为返回目标。
  userTrigger.value?.focus()
  try {
    await ElMessageBox.confirm('退出后需要重新登录，确认退出当前账号？', '退出登录', {
      type: 'warning',
      confirmButtonText: '退出登录',
      cancelButtonText: '取消',
      confirmButtonClass: 'el-button--danger',
    })
  } catch {
    userTrigger.value?.focus()
    return
  }
  await auth.logout()
  ElMessage.success('已退出登录')
  await router.replace({ name: 'login' })
}

async function handleCommand(command: string): Promise<void> {
  if (command === 'profile') {
    await router.push({ name: 'profile' })
    return
  }
  if (command === 'admin') {
    await router.push({ name: 'admin-dashboard' })
    return
  }
  if (command === 'logout') {
    await handleLogout()
  }
}
</script>

<template>
  <div class="app-layout" :class="`app-layout--${variant}`">
    <aside
      id="app-sidebar"
      ref="sidebar"
      class="sidebar"
      :class="{ 'sidebar--collapsed': menuCollapsed, 'is-open': mobileOpen }"
      :role="mobileOpen ? 'dialog' : undefined"
      :aria-label="variantLabel + '导航'"
      :aria-modal="mobileOpen || undefined"
      :inert="(isMobile && !mobileOpen) || undefined"
      @keydown.esc="mobileOpen = false"
      @keydown.tab="trapDrawerTab"
    >
      <div class="sidebar__heading">
        <router-link
          :to="homePath"
          class="sidebar__brand"
          :aria-label="brandTitle + ' · ' + brandSubtitle"
          @click="mobileOpen = false"
        >
          <img src="/favicon.svg" width="36" height="36" alt="" />
          <span v-if="!menuCollapsed" class="sidebar__brand-text">
            <strong>{{ brandTitle }}</strong>
            <small>{{ brandSubtitle }}</small>
          </span>
        </router-link>
        <button
          v-if="mobileOpen"
          class="sidebar__close"
          type="button"
          aria-label="关闭导航"
          @click="mobileOpen = false"
        >
          <el-icon :size="18"><Close /></el-icon>
        </button>
      </div>

      <el-menu
        :default-active="activeMenu"
        :collapse="menuCollapsed"
        :collapse-transition="false"
        router
        class="sidebar__menu"
        aria-orientation="vertical"
        :aria-label="variantLabel"
        @keydown="onMenuKey"
        @select="mobileOpen = false"
      >
        <el-menu-item
          v-for="item in menuItems"
          :key="item.path"
          :index="item.path"
          tabindex="0"
          :aria-label="item.label"
          :aria-current="item.path === activeMenu ? 'page' : undefined"
        >
          <el-icon><component :is="item.icon" /></el-icon>
          <template #title>{{ item.label }}</template>
        </el-menu-item>
      </el-menu>

      <div v-if="!menuCollapsed" class="sidebar__footer">
        <span class="sidebar__footer-dot" aria-hidden="true" />
        Java EE 课程设计 · v1.0
      </div>
    </aside>

    <div v-if="mobileOpen" class="sidebar-mask" @click="mobileOpen = false" />

    <div class="main" :inert="mobileOpen || undefined">
      <header class="topbar">
        <div class="topbar__left">
          <button
            type="button"
            ref="menuToggle"
            class="topbar__toggle"
            aria-controls="app-sidebar"
            :aria-expanded="expanded"
            :aria-label="expanded ? '收起侧栏' : '展开侧栏'"
            @click="toggleSidebar"
          >
            <el-icon :size="18">
              <Expand v-if="menuCollapsed || isMobile" />
              <Fold v-else />
            </el-icon>
          </button>
          <div class="topbar__crumb">
            <span class="topbar__variant">{{ variantLabel }}</span>
            <span class="topbar__divider" aria-hidden="true">/</span>
            <strong class="topbar__page">{{ pageTitle }}</strong>
          </div>
        </div>

        <div class="topbar__right">
          <el-tooltip
            v-if="auth.serverUnavailable"
            content="登录态已保留，但服务暂时不可达，请检查网络或后端"
            placement="bottom"
          >
            <el-tag type="warning" effect="light" class="topbar__offline-tag">服务暂不可达</el-tag>
          </el-tooltip>

          <el-dropdown trigger="click" @command="handleCommand">
            <button
              ref="userTrigger"
              type="button"
              :aria-label="auth.displayName + '的账号菜单'"
              class="user-trigger"
              data-testid="user-trigger"
            >
              <el-avatar :size="30" class="user-trigger__avatar">{{ avatarText }}</el-avatar>
              <span class="user-trigger__name">{{ auth.displayName }}</span>
              <el-icon :size="12"><ArrowDown /></el-icon>
            </button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item disabled
                  ><span class="user-identity">{{ auth.user?.username }}</span></el-dropdown-item
                >
                <el-dropdown-item command="profile" divided>个人中心</el-dropdown-item>
                <el-dropdown-item v-if="variant === 'student' && auth.isAdmin" command="admin">
                  管理控制台
                </el-dropdown-item>
                <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <main ref="contentEl" class="content">
        <div
          v-if="variant === 'admin' && isNarrow"
          class="admin-mobile-hint"
          role="note"
          data-testid="admin-mobile-hint"
        >
          建议在桌面端（≥1024px）使用管理功能。左右滑动表格可查看全部字段与操作。
        </div>
        <div :class="contentClass">
          <router-view />
        </div>
      </main>
    </div>
  </div>
</template>

<style scoped>
.app-layout {
  --shell-inset: var(--space-3);
  --content-inset: var(--space-5);
  --shell-height: calc(100vh - var(--offline-height, 0px));
  display: flex;
  gap: var(--space-3);
  width: 100%;
  height: var(--shell-height);
  min-height: 0;
  padding: var(--shell-inset);
  overflow: hidden;
}

@supports (height: 100dvh) {
  .app-layout {
    --shell-height: calc(100dvh - var(--offline-height, 0px));
  }
}

.sidebar,
.main {
  display: flex;
  flex-direction: column;
  min-width: 0;
  min-height: 0;
  overflow: hidden;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-2xl);
}

.sidebar {
  position: relative;
  z-index: var(--z-sidebar);
  flex: none;
  width: var(--sidebar-width);
  background: var(--color-linen);
  transition: width var(--transition-base);
}

.sidebar--collapsed {
  width: var(--sidebar-collapsed-width);
}

.sidebar__heading,
.topbar {
  display: flex;
  flex: none;
  align-items: center;
  height: var(--topbar-height);
  border-bottom: 1px solid var(--color-border);
}

.sidebar__heading {
  padding: 0 var(--space-2) 0 var(--space-4);
}

.sidebar__brand {
  display: flex;
  flex: 1;
  align-items: center;
  gap: var(--space-2);
  min-width: 0;
  border-radius: var(--radius-md);
}

.sidebar__brand-text {
  display: flex;
  flex-direction: column;
  min-width: 0;
  line-height: 1.4;
}

.sidebar__brand-text strong {
  overflow: hidden;
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.sidebar__brand-text small,
.sidebar__footer {
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
}

.sidebar--collapsed .sidebar__heading {
  padding: 0;
}

.sidebar--collapsed .sidebar__brand {
  justify-content: center;
  flex: none;
  margin: auto;
}

.sidebar__menu {
  flex: 1;
  width: 100%;
  padding-block: var(--space-3);
  overflow-x: hidden;
  overflow-y: auto;
}

.sidebar__menu .el-menu-item {
  margin-block: var(--space-1);
  font-size: var(--font-size-base);
}

.sidebar__menu .el-menu-item.is-active {
  background-color: var(--color-success-light);
}

/* 折叠时图标在 Element Plus 的 tooltip 内，按侧栏的实际内宽居中。 */
.sidebar--collapsed .sidebar__menu .el-menu-item,
.sidebar--collapsed .sidebar__menu :deep(.el-menu-tooltip__trigger) {
  justify-content: center;
  padding: 0;
}

.sidebar--collapsed .sidebar__menu .el-menu-item .el-icon {
  margin: 0;
}

.sidebar__footer {
  flex: none;
  padding: var(--space-4);
  border-top: 1px solid var(--color-border);
}

.sidebar__footer-dot {
  display: inline-block;
  width: 6px;
  height: 6px;
  margin-right: 6px;
  border-radius: 50%;
  background: var(--color-success);
  vertical-align: middle;
}

.main {
  flex: 1;
  background: var(--color-bg);
}

.topbar {
  position: relative;
  z-index: var(--z-overlay);
  justify-content: space-between;
  gap: var(--space-3);
  padding: 0 var(--space-5) 0 var(--space-3);
  background: var(--color-paper);
}

.topbar__left,
.topbar__right,
.topbar__crumb {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  min-width: 0;
}

.topbar__right {
  flex: none;
}

.topbar__toggle,
.sidebar__close,
.user-trigger {
  display: inline-flex;
  flex: none;
  align-items: center;
  justify-content: center;
  gap: var(--space-2);
  min-width: 40px;
  min-height: 40px;
  padding: 4px 8px;
  border: 0;
  border-radius: var(--radius-pill);
  background: transparent;
  color: var(--color-text);
  cursor: pointer;
  transition: background-color var(--transition-fast);
}

.topbar__toggle:hover,
.sidebar__close:hover,
.user-trigger:hover {
  background-color: var(--color-primary-light);
}

.topbar__crumb {
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
}

.topbar__variant {
  flex: none;
}

.topbar__page,
.user-trigger__name {
  overflow: hidden;
  color: var(--color-text);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.topbar__page {
  font-size: var(--font-size-base);
  font-weight: 500;
}

.user-trigger__avatar {
  background: var(--color-primary-soft);
  color: var(--color-primary);
  font-weight: 600;
}

.user-trigger__name {
  max-width: 120px;
  font-size: var(--font-size-sm);
}

.user-identity {
  min-width: 7em;
  max-width: min(200px, 60vw);
  white-space: normal;
  overflow-wrap: anywhere;
}

.content {
  /* RoomView 仍使用独立滚动区域的可用高度，断网时扣除提示条。 */
  --content-viewport-height: calc(
    var(--shell-height) - 2 * var(--shell-inset) - var(--topbar-height) - 2 * var(--content-inset) -
      2px
  );
  position: relative;
  flex: 1;
  width: 100%;
  min-width: 0;
  min-height: 0;
  padding: var(--content-inset);
  overflow-x: hidden;
  overflow-y: auto;
  overscroll-behavior: contain;
}

.sidebar-mask {
  position: fixed;
  inset: 0;
  z-index: calc(var(--z-sidebar) - 1);
  background: var(--el-overlay-color-lighter);
}

.admin-mobile-hint {
  margin-bottom: var(--space-3);
  padding: var(--space-2) var(--space-3);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-warning-light);
  color: var(--color-warning);
  font-size: var(--font-size-sm);
}

@media (max-width: 899px) {
  .app-layout {
    --content-inset: var(--space-4);
  }

  .sidebar {
    position: fixed;
    inset: var(--shell-inset) auto var(--shell-inset) var(--shell-inset);
    visibility: hidden;
    transform: translateX(calc(-100% - var(--shell-inset)));
  }

  .sidebar.is-open {
    visibility: visible;
    transform: none;
    box-shadow: var(--shadow-float);
  }

  .user-trigger__name {
    display: none;
  }

  .topbar {
    padding-inline: var(--space-2);
  }
}

@media (max-width: 520px) {
  .app-layout {
    --shell-inset: var(--space-2);
    --content-inset: var(--space-3);
  }

  .topbar__variant,
  .topbar__divider {
    display: none;
  }

  .topbar__page {
    font-size: var(--font-size-sm);
  }
}
</style>
