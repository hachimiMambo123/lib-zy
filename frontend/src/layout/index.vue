<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { storeToRefs } from 'pinia'
import { ElMessage } from 'element-plus'
import { useRoute, useRouter } from 'vue-router'
import { Aim, Expand, Fold, FullScreen, Refresh } from '@element-plus/icons-vue'

import SideMenu from '@/layout/components/SideMenu.vue'
import TabsBar from '@/layout/components/TabsBar.vue'
import UserMenu from '@/layout/components/UserMenu.vue'
import { HOME_PATH } from '@/router'
import { usePermissionStore } from '@/stores/permission'
import { useTabsStore } from '@/stores/tabs'
import type { MenuTreeItem } from '@/types/menu'

const appTitle = import.meta.env.VITE_APP_TITLE
const route = useRoute()
const router = useRouter()
const tabsStore = useTabsStore()
const permissionStore = usePermissionStore()
const { menuTree } = storeToRefs(permissionStore)
const { cachedViews } = storeToRefs(tabsStore)

const collapsed = ref(false)
const isFullscreen = ref(document.fullscreenElement !== null)

const currentTitle = computed(() => {
  if (route.path === HOME_PATH) {
    return '数据总览'
  }
  return typeof route.meta.title === 'string' ? route.meta.title : '工作台'
})

const currentIcon = computed(() =>
  typeof route.meta.icon === 'string' ? route.meta.icon : 'Document',
)

const breadcrumb = computed<string[]>(() => {
  if (route.path === HOME_PATH) {
    return ['工作台']
  }
  if (route.path === '/profile') {
    return ['账户']
  }
  if (route.name === 'DocDocumentDetail') {
    return ['文档管理', '文档台账', '文档详情']
  }
  const path = findMenuPath(menuTree.value, route.path)
  return path.length ? path : ['图文档']
})

const todayText = computed(() => {
  const now = new Date()
  const week = ['日', '一', '二', '三', '四', '五', '六'][now.getDay()]
  return `${now.getFullYear()} 年 ${now.getMonth() + 1} 月 ${now.getDate()} 日 · 星期${week}`
})

tabsStore.restore((path) => router.getRoutes().some((item) => item.path === path))

onMounted(() => {
  document.addEventListener('fullscreenchange', syncFullscreenState)
})

onUnmounted(() => {
  document.removeEventListener('fullscreenchange', syncFullscreenState)
})

function findMenuPath(menus: MenuTreeItem[], path: string): string[] {
  for (const menu of menus) {
    if (menu.path === path) {
      return [menu.menuName]
    }
    if (menu.children?.length) {
      const childPath = findMenuPath(menu.children, path)
      if (childPath.length) {
        return [menu.menuName, ...childPath]
      }
    }
  }
  return []
}

function syncFullscreenState(): void {
  isFullscreen.value = document.fullscreenElement !== null
}

function handleRefresh(): void {
  window.location.reload()
}

async function handleToggleFullscreen(): Promise<void> {
  try {
    if (document.fullscreenElement) {
      await document.exitFullscreen()
    } else {
      await document.documentElement.requestFullscreen()
    }
  } catch {
    ElMessage.warning('当前浏览器环境不允许切换全屏')
  }
}
</script>

<template>
  <div class="app-shell">
    <aside class="app-sidebar" :class="{ 'app-sidebar--collapsed': collapsed }">
      <div class="brand">
        <div class="brand__mark">图</div>
        <div v-show="!collapsed" class="brand__text">
          <strong>图文档</strong>
          <span>DOCUMENT CONTROL</span>
        </div>
      </div>

      <SideMenu :collapsed="collapsed" />

      <div class="app-sidebar__footer">
        <div v-if="!collapsed" class="app-sidebar__meta">
          <span>{{ appTitle }}</span>
          <span class="app-sidebar__version">V 1.0</span>
        </div>
        <button
          class="app-sidebar__collapse"
          type="button"
          :title="collapsed ? '展开菜单' : '折叠菜单'"
          :aria-label="collapsed ? '展开菜单' : '折叠菜单'"
          @click="collapsed = !collapsed"
        >
          <el-icon><component :is="collapsed ? Expand : Fold" /></el-icon>
        </button>
      </div>
    </aside>

    <div class="app-main">
      <header class="app-topbar">
        <div class="app-topbar__heading">
          <div class="app-topbar__eyebrow">
            <span v-for="(item, index) in breadcrumb" :key="item">
              <span v-if="index > 0" class="app-topbar__slash">/</span>{{ item }}
            </span>
          </div>
          <h1 class="app-topbar__title">
            <span class="app-topbar__icon">
              <el-icon><component :is="currentIcon" /></el-icon>
            </span>
            {{ currentTitle }}
          </h1>
        </div>

        <div class="app-topbar__actions">
          <span class="app-topbar__date">{{ todayText }}</span>
          <button class="app-topbar__tool" type="button" title="刷新" aria-label="刷新" @click="handleRefresh">
            <el-icon><Refresh /></el-icon>
          </button>
          <button
            class="app-topbar__tool"
            type="button"
            :title="isFullscreen ? '退出全屏' : '全屏'"
            :aria-label="isFullscreen ? '退出全屏' : '全屏'"
            @click="handleToggleFullscreen"
          >
            <el-icon><component :is="isFullscreen ? Aim : FullScreen" /></el-icon>
          </button>
          <span class="app-topbar__divider"></span>
          <UserMenu />
        </div>
      </header>

      <TabsBar />

      <main class="app-workspace">
        <router-view v-slot="{ Component, route: currentRoute }">
          <transition name="workspace" mode="out-in">
            <keep-alive :include="cachedViews">
              <component :is="Component" :key="currentRoute.path" />
            </keep-alive>
          </transition>
        </router-view>
      </main>
    </div>
  </div>
</template>

<style scoped>
.app-shell {
  display: flex;
  height: 100%;
  min-height: 0;
  overflow: hidden;
  background: var(--paper-100);
}

.app-sidebar {
  position: relative;
  z-index: 2;
  display: flex;
  flex: 0 0 auto;
  flex-direction: column;
  width: 238px;
  background:
    linear-gradient(180deg, rgb(255 253 249 / 92%) 0%, rgb(247 242 232 / 96%) 100%),
    var(--paper-100);
  border-right: 1px solid var(--line);
  transition: width 0.2s ease;
}

.app-sidebar::after {
  position: absolute;
  top: 0;
  right: -1px;
  bottom: 0;
  width: 1px;
  content: '';
  background: linear-gradient(180deg, transparent, var(--line-strong) 18%, var(--line-strong) 82%, transparent);
  opacity: 0.55;
}

.app-sidebar--collapsed {
  width: 76px;
}

.brand {
  display: flex;
  flex: 0 0 auto;
  gap: 12px;
  align-items: center;
  height: 82px;
  padding: 0 20px;
  overflow: hidden;
}

.brand__mark {
  position: relative;
  display: flex;
  flex: 0 0 auto;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  font-family: var(--font-display);
  font-size: 21px;
  font-weight: 700;
  color: #fdf8ef;
  background: var(--ink-900);
  border-radius: 11px;
  box-shadow: inset 0 0 0 1px rgb(255 255 255 / 8%), 0 10px 18px -12px rgb(23 36 31 / 70%);
}

.brand__mark::after {
  position: absolute;
  right: 3px;
  bottom: 3px;
  width: 7px;
  height: 7px;
  content: '';
  background: var(--accent-500);
  border: 1px solid var(--paper-50);
  border-radius: 50%;
}

.brand__text {
  display: flex;
  flex-direction: column;
  min-width: 0;
  white-space: nowrap;
}

.brand__text strong {
  font-size: 17px;
  font-weight: 700;
  letter-spacing: 0.06em;
  color: var(--ink-950);
}

.brand__text span {
  margin-top: 1px;
  font-family: var(--font-mono);
  font-size: 8px;
  letter-spacing: 0.16em;
  color: var(--ink-400);
}

.app-sidebar__footer {
  display: flex;
  flex: 0 0 auto;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 14px 16px 18px;
}

.app-sidebar__meta {
  display: flex;
  flex-direction: column;
  min-width: 0;
  font-size: 10px;
  line-height: 1.5;
  color: var(--ink-400);
  white-space: nowrap;
}

.app-sidebar__version {
  font-family: var(--font-mono);
  letter-spacing: 0.08em;
}

.app-sidebar__collapse {
  display: flex;
  flex: 0 0 auto;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  padding: 0;
  font-size: 15px;
  color: var(--ink-500);
  cursor: pointer;
  background: var(--paper-50);
  border: 1px solid var(--line);
  border-radius: 9px;
  transition:
    color 0.16s ease,
    border-color 0.16s ease,
    background-color 0.16s ease;
}

.app-sidebar__collapse:hover {
  color: var(--accent-600);
  background: var(--accent-100);
  border-color: var(--accent-200);
}

.app-sidebar--collapsed .app-sidebar__footer {
  justify-content: center;
  padding-right: 0;
  padding-left: 0;
}

.app-main {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
  background:
    radial-gradient(circle at 88% -10%, rgb(188 98 64 / 8%), transparent 34%),
    radial-gradient(circle at 4% 104%, rgb(56 100 84 / 8%), transparent 30%),
    var(--paper-100);
}

.app-topbar {
  display: flex;
  flex: 0 0 auto;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  height: 82px;
  padding: 0 28px;
  border-bottom: 1px solid rgb(214 203 184 / 55%);
}

.app-topbar__heading {
  min-width: 0;
}

.app-topbar__eyebrow {
  display: flex;
  align-items: center;
  gap: 7px;
  font-family: var(--font-mono);
  font-size: 10px;
  letter-spacing: 0.1em;
  color: var(--ink-400);
}

.app-topbar__slash {
  margin-right: 7px;
  color: var(--ink-200);
}

.app-topbar__date {
  flex: 0 0 auto;
  margin-right: 10px;
  padding-right: 14px;
  font-family: var(--font-mono);
  font-size: 10px;
  letter-spacing: 0.04em;
  color: var(--ink-400);
  white-space: nowrap;
  border-right: 1px solid var(--line-strong);
}

.app-topbar__title {
  display: flex;
  gap: 9px;
  align-items: center;
  margin: 14px 0 0;
  font-size: 23px;
  font-weight: 600;
  line-height: 1.2;
  letter-spacing: 0.02em;
  color: var(--ink-950);
}

.app-topbar__icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  font-size: 15px;
  color: var(--accent-600);
  background: var(--accent-100);
  border-radius: 8px;
}

.app-topbar__actions {
  display: flex;
  flex: 0 0 auto;
  gap: 4px;
  align-items: center;
}

.app-topbar__tool {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  padding: 0;
  font-size: 15px;
  color: var(--ink-500);
  cursor: pointer;
  background: transparent;
  border: none;
  border-radius: 9px;
  transition:
    color 0.16s ease,
    background-color 0.16s ease;
}

.app-topbar__tool:hover {
  color: var(--accent-600);
  background: var(--accent-100);
}

.app-topbar__divider {
  width: 1px;
  height: 22px;
  margin: 0 8px;
  background: var(--line-strong);
}

.app-workspace {
  flex: 1;
  min-height: 0;
  padding: 20px 28px 30px;
  overflow: auto;
}

@media (max-width: 1100px) {
  .app-topbar {
    padding: 0 20px;
  }

  .app-workspace {
    padding: 18px 20px 24px;
  }

  .app-topbar__date {
    display: none;
  }
}

@media (max-width: 820px) {
  .app-sidebar {
    width: 76px;
  }

  .brand {
    justify-content: center;
    padding: 0;
  }

  .brand__text,
  .app-sidebar__meta {
    display: none;
  }

  .app-topbar__date {
    display: none;
  }
}
</style>
