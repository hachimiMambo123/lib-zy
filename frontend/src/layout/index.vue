<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'
import { storeToRefs } from 'pinia'
import { ElMessage } from 'element-plus'
import { useRouter } from 'vue-router'
import { Aim, Expand, Fold, FullScreen, Refresh } from '@element-plus/icons-vue'

import SideMenu from '@/layout/components/SideMenu.vue'
import TabsBar from '@/layout/components/TabsBar.vue'
import UserMenu from '@/layout/components/UserMenu.vue'
import { useTabsStore } from '@/stores/tabs'

/**
 * 统一布局：顶部标题栏 + 左侧菜单 + 顶部多标签 + 中间工作区。
 *
 * 结构与配色对照线上系统：深色侧栏（#2d4362，选中项 #3badf0），
 * 标题栏左侧是系统名、右侧是当前登录人；工作区底色 #eef3f8。
 *
 * 侧栏可折叠成 48px 的图标条（宽度与按钮位置对照线上实测）。折叠状态只放在内存里，
 * 刷新后回到展开——线上也没有持久化（实测 localStorage 里只有权限码、菜单、用户与路由历史）。
 *
 * 标题栏右侧的图标：线上是"刷新 / 通知 / 全屏"三个（`arco-icon-loop`、
 * `arco-icon-notification` 带角标、`arco-icon-fullscreen`）。本项目实现了刷新与全屏；
 * **通知不做**：本项目 26 张在用表里没有任何通知表，线上那个角标大概率来自本期不做的
 * 审批平台（外呼审批与回调），不凭空加表（见 `docs/待办清单.md`）。
 */
const appTitle = import.meta.env.VITE_APP_TITLE
const router = useRouter()
const tabsStore = useTabsStore()
const { cachedViews } = storeToRefs(tabsStore)

/** 侧栏是否折叠成图标条 */
const collapsed = ref(false)

/** 是否处于浏览器全屏：按 Esc 退出时图标也要跟着变回来，所以要监听事件而不是只改自己的状态 */
const isFullscreen = ref(document.fullscreenElement !== null)

/**
 * 顶部多标签接着上次的会话：本组件 setup 时路由表已经按当前登录人注册完
 * （路由守卫里做的，会先于组件渲染完成），所以这里能直接判断"路径还有没有效"。
 *
 * **必须在 setup 里同步做，不能挪到 onMounted**：子组件 TabsBar 会在自己的 setup 里
 * 登记当前页标签，而标签列表的持久化是 watch 出来的——晚一步恢复，历史就会被
 * "只有当前页"的列表覆盖掉（这是实测踩到的）。
 * keep 只恢复"路由表里还有"的路径：上次能看、这次没权限的页面不会留下打不开的标签。
 */
tabsStore.restore((path) => router.getRoutes().some((item) => item.path === path))

onMounted(() => {
  document.addEventListener('fullscreenchange', syncFullscreenState)
})

onUnmounted(() => {
  document.removeEventListener('fullscreenchange', syncFullscreenState)
})

function syncFullscreenState(): void {
  isFullscreen.value = document.fullscreenElement !== null
}

/** 刷新：整页重新加载，当前页的数据随之重取（线上这个图标点了没有可观察的变化，按"刷新"实现） */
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
    // 浏览器策略不允许（例如嵌在 iframe 里）时给一句明确提示，不留无反应的按钮
    ElMessage.warning('当前浏览器环境不允许切换全屏')
  }
}
</script>

<template>
  <div class="app-layout">
    <header class="app-layout__header">
      <div class="app-layout__brand">
        <span class="app-layout__logo">图</span>
        <h1 class="app-layout__title">{{ appTitle }}</h1>
      </div>
      <div class="app-layout__actions">
        <button
          class="app-layout__tool"
          type="button"
          title="刷新"
          aria-label="刷新"
          @click="handleRefresh"
        >
          <el-icon><Refresh /></el-icon>
        </button>
        <button
          class="app-layout__tool"
          type="button"
          :title="isFullscreen ? '退出全屏' : '全屏'"
          :aria-label="isFullscreen ? '退出全屏' : '全屏'"
          @click="handleToggleFullscreen"
        >
          <el-icon><component :is="isFullscreen ? Aim : FullScreen" /></el-icon>
        </button>
        <UserMenu />
      </div>
    </header>

    <div class="app-layout__main">
      <aside class="app-layout__sidebar" :class="{ 'app-layout__sidebar--collapsed': collapsed }">
        <SideMenu :collapsed="collapsed" />
        <button
          class="app-layout__collapse"
          type="button"
          :title="collapsed ? '展开菜单' : '折叠菜单'"
          :aria-label="collapsed ? '展开菜单' : '折叠菜单'"
          @click="collapsed = !collapsed"
        >
          <el-icon><component :is="collapsed ? Expand : Fold" /></el-icon>
        </button>
      </aside>

      <section class="app-layout__body">
        <TabsBar />
        <main class="app-layout__content">
          <router-view v-slot="{ Component, route: currentRoute }">
            <keep-alive :include="cachedViews">
              <component :is="Component" :key="currentRoute.path" />
            </keep-alive>
          </router-view>
        </main>
      </section>
    </div>
  </div>
</template>

<style scoped>
.app-layout {
  display: flex;
  flex-direction: column;
  height: 100%;
  background-color: #eef3f8;
}

.app-layout__header {
  display: flex;
  flex: 0 0 auto;
  align-items: center;
  justify-content: space-between;
  height: 48px;
  padding: 0 16px;
  background-color: #ffffff;
}

.app-layout__brand {
  display: flex;
  align-items: center;
  gap: 8px;
}

.app-layout__logo {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 26px;
  height: 26px;
  font-size: 15px;
  font-weight: 700;
  color: #ffffff;
  background-color: var(--el-color-primary);
  border-radius: 4px;
}

.app-layout__title {
  margin: 0;
  font-size: 17px;
  font-weight: 600;
  color: var(--el-color-primary);
}

.app-layout__main {
  display: flex;
  flex: 1;
  min-height: 0;
}

.app-layout__sidebar {
  display: flex;
  flex: 0 0 auto;
  flex-direction: column;
  width: 200px;
  overflow: hidden;
  background-color: #2d4362;
  /*
    这里刻意不加 width 过渡：侧栏宽度只由宽度属性决定，折叠立即生效。
    线上有约 0.2s 的过渡动画，但过渡要靠渲染帧推进，在渲染被节流的浏览器里
    会停在中间值不动（表现为"点了折叠但侧栏还是宽的"），可靠比动画重要。
    同理 el-menu 的 collapse-transition 也关掉了（见 SideMenu.vue）。
  */
}

/* 折叠后只剩图标条：48px，与线上实测一致 */
.app-layout__sidebar--collapsed {
  width: 48px;
}

/*
  折叠按钮：与线上一致——32×32、无底色、白色图标，贴在侧栏底部、距下沿 8px。
  右边距 8px 在两种宽度下都对：展开时靠右（200-8-32=160），折叠后正好居中（48-8-32=8）。
*/
.app-layout__collapse {
  display: flex;
  flex: 0 0 auto;
  align-self: flex-end;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  margin: 0 8px 8px 0;
  padding: 0;
  font-size: 18px;
  color: #ffffff;
  cursor: pointer;
  background-color: transparent;
  border: none;
  border-radius: 4px;
}

.app-layout__collapse:hover {
  background-color: rgba(255, 255, 255, 0.12);
}

.app-layout__actions {
  display: flex;
  align-items: center;
  gap: 4px;
}

/*
  标题栏右侧的工具图标（刷新 / 全屏）：对照线上——16px 图标、无底色、深灰；
  这里给 32px 的点击区（比图标大一圈，好点），悬停变主色加一层浅底。
*/
.app-layout__tool {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  padding: 0;
  font-size: 16px;
  color: var(--el-text-color-regular);
  cursor: pointer;
  background-color: transparent;
  border: none;
  border-radius: 4px;
}

.app-layout__tool:hover {
  color: var(--el-color-primary);
  background-color: var(--el-fill-color-light);
}

.app-layout__body {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
}

.app-layout__content {
  flex: 1;
  padding: 12px;
  overflow: auto;
}
</style>
