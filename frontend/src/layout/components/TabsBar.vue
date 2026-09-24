<script setup lang="ts">
import { watch } from 'vue'
import { storeToRefs } from 'pinia'
import { useRoute, useRouter } from 'vue-router'
import type { TabPaneName, TabsPaneContext } from 'element-plus'

import { useTabsStore, type TabItem } from '@/stores/tabs'
import { HOME_PATH } from '@/router'

const route = useRoute()
const router = useRouter()
const tabsStore = useTabsStore()
const { tabs, activePath } = storeToRefs(tabsStore)

/**
 * 当前标签的图标。对照线上系统：未选中的标签显示页面自身图标，
 * 选中的标签改用对勾图标（白底蓝框里的那只），一眼能看出当前在哪一页。
 */
const ACTIVE_TAB_ICON = 'CircleCheckFilled'

/** 当前路由对应的标签项；登录页、404 等 meta.hideInTabs 的页面不进标签，返回 null */
function currentTab(): TabItem | null {
  if (route.meta.hideInTabs || !route.meta.title) {
    return null
  }
  return {
    path: route.path,
    title: route.meta.title,
    name: typeof route.name === 'string' ? route.name : undefined,
    icon: typeof route.meta.icon === 'string' ? route.meta.icon : undefined,
  }
}

// 路由变化即登记标签
watch(
  () => route.path,
  () => {
    const tab = currentTab()
    if (tab) {
      tabsStore.addTab(tab)
    }
  },
  { immediate: true },
)

function isActiveTab(tab: TabItem): boolean {
  return tab.path === activePath.value
}

function handleTabClick(pane: TabsPaneContext): void {
  const path = String(pane.paneName)
  if (path !== route.path) {
    router.push(path)
  }
}

/**
 * 关闭标签。
 *
 * **允许把最后一个标签也关掉**（主页标签不固定、没有 affix），与线上的"关闭当前窗口"一致；
 * 关掉的是当前页时优先退到相邻标签；全部关完就回主页——路由一变，「主页」标签会重新登记出来。
 * 如果关掉的恰好是主页本身，那么路由不会变化、watch 不触发，这时就地把主页再登记回来，
 * 否则标签栏会一直空着。
 */
function handleTabRemove(name: TabPaneName): void {
  const path = String(name)
  const index = tabs.value.findIndex((tab) => tab.path === path)
  tabsStore.removeTab(path)

  if (path !== route.path) {
    return
  }
  const fallback = tabs.value[index - 1] ?? tabs.value[index]
  if (fallback) {
    router.push(fallback.path)
    return
  }
  if (route.path === HOME_PATH) {
    const tab = currentTab()
    if (tab) {
      tabsStore.addTab(tab)
    }
    return
  }
  router.push(HOME_PATH)
}
</script>

<template>
  <div class="tabs-bar">
    <el-tabs
      v-if="tabs.length"
      :model-value="activePath"
      type="card"
      @tab-click="handleTabClick"
      @tab-remove="handleTabRemove"
    >
      <el-tab-pane v-for="tab in tabs" :key="tab.path" :name="tab.path" closable>
        <template #label>
          <span class="tabs-bar__label">
            <el-icon v-if="tab.icon || isActiveTab(tab)" class="tabs-bar__icon">
              <component :is="isActiveTab(tab) ? ACTIVE_TAB_ICON : tab.icon" />
            </el-icon>
            <span>{{ tab.title }}</span>
          </span>
        </template>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<style scoped>
.tabs-bar {
  /* 标签行高度：标签与左右滚动箭头共用，箭头才不会按默认 44px 行高画偏 */
  --tabs-bar-tab-height: 30px;
  flex: 0 0 auto;
  padding: 6px 12px 0;
  background-color: #ffffff;
}

.tabs-bar :deep(.el-tabs__header) {
  margin: 0;
}

.tabs-bar :deep(.el-tabs__nav) {
  border: none;
}

/* 标签样式对照线上：普通标签白底，当前标签蓝底白字；图标在文字左侧、与文字同色 */
.tabs-bar :deep(.el-tabs__item) {
  height: var(--tabs-bar-tab-height);
  font-size: 13px;
  line-height: var(--tabs-bar-tab-height);
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 3px;
}

.tabs-bar :deep(.el-tabs__item + .el-tabs__item) {
  margin-left: 6px;
}

.tabs-bar :deep(.el-tabs__item.is-active) {
  color: #ffffff;
  background-color: #3badf0;
  border-color: #3badf0;
}

.tabs-bar__label {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.tabs-bar__icon {
  font-size: 14px;
}

/* 左右滚动箭头：Element Plus 按大尺寸标签写死 44px 行高，这里与标签同高才居中；
   卡片模式下标签自带 -1px 上移，箭头同步上移 1px 才能与标签逐像素对齐 */
.tabs-bar :deep(.el-tabs__nav-prev),
.tabs-bar :deep(.el-tabs__nav-next) {
  top: -1px;
  display: flex;
  align-items: center;
  justify-content: center;
  height: var(--tabs-bar-tab-height);
  line-height: var(--tabs-bar-tab-height);
}
</style>
