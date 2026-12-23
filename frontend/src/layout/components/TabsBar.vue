<script setup lang="ts">
import { nextTick, ref, watch } from 'vue'
import { storeToRefs } from 'pinia'
import { useRoute, useRouter } from 'vue-router'
import { Close } from '@element-plus/icons-vue'

import { HOME_PATH } from '@/router'
import { tabPath } from '@/stores/tabs'
import { useTabsStore, type TabItem } from '@/stores/tabs'

const route = useRoute()
const router = useRouter()
const tabsStore = useTabsStore()
const { tabs, activePath } = storeToRefs(tabsStore)
const scrollRef = ref<HTMLElement | null>(null)

function currentTab(): TabItem | null {
  if (route.meta.hideInTabs || !route.meta.title) {
    return null
  }
  return {
    path: tabPath(route.path),
    title: route.meta.title,
    name: typeof route.name === 'string' ? route.name : undefined,
    icon: typeof route.meta.icon === 'string' ? route.meta.icon : undefined,
  }
}

watch(
  () => route.path,
  async () => {
    const tab = currentTab()
    if (tab) {
      tabsStore.addTab(tab)
      await nextTick()
      scrollActiveIntoView()
    }
  },
  { immediate: true },
)

function isActiveTab(tab: TabItem): boolean {
  return tab.path === tabPath(activePath.value)
}

function handleTabClick(tab: TabItem): void {
  const target = tab.path === '/doc/search' ? '/doc/search/qa' : tab.path
  if (target !== route.path) {
    router.push(target)
  }
}

function handleTabRemove(tab: TabItem): void {
  const index = tabs.value.findIndex((item) => item.path === tab.path)
  tabsStore.removeTab(tab.path)

  if (tab.path !== tabPath(route.path)) {
    return
  }
  const fallback = tabs.value[index - 1] ?? tabs.value[index]
  if (fallback) {
    router.push(fallback.path)
    return
  }
  if (route.path === HOME_PATH) {
    const homeTab = currentTab()
    if (homeTab) {
      tabsStore.addTab(homeTab)
    }
    return
  }
  router.push(HOME_PATH)
}

function scrollActiveIntoView(): void {
  const container = scrollRef.value
  const active = container?.querySelector<HTMLElement>('.tabs-bar__chip.is-active')
  if (!container || !active) {
    return
  }
  const left = active.offsetLeft - container.clientWidth / 2 + active.clientWidth / 2
  container.scrollTo({ left: Math.max(left, 0), behavior: 'smooth' })
}

function handleWheel(event: WheelEvent): void {
  if (!scrollRef.value || Math.abs(event.deltaY) <= Math.abs(event.deltaX)) {
    return
  }
  scrollRef.value.scrollLeft += event.deltaY
}
</script>

<template>
  <div class="tabs-bar">
    <span class="tabs-bar__label">最近打开</span>
    <div ref="scrollRef" class="tabs-bar__scroll" @wheel="handleWheel">
      <button
        v-for="tab in tabs"
        :key="tab.path"
        class="tabs-bar__chip"
        :class="{ 'is-active': isActiveTab(tab) }"
        type="button"
        @click="handleTabClick(tab)"
      >
        <span v-if="isActiveTab(tab)" class="tabs-bar__dot"></span>
        <el-icon v-else-if="tab.icon" class="tabs-bar__icon">
          <component :is="tab.icon" />
        </el-icon>
        <span class="tabs-bar__title">{{ tab.title }}</span>
        <span
          v-if="tab.path !== HOME_PATH"
          class="tabs-bar__close"
          role="button"
          tabindex="0"
          aria-label="关闭标签"
          @click.stop="handleTabRemove(tab)"
          @keydown.enter.stop="handleTabRemove(tab)"
        >
          <el-icon><Close /></el-icon>
        </span>
      </button>
    </div>
  </div>
</template>

<style scoped>
.tabs-bar {
  display: flex;
  flex: 0 0 auto;
  gap: 14px;
  align-items: center;
  height: 48px;
  padding: 0 28px;
  overflow: hidden;
  border-bottom: 1px solid #e1e8f2;
  mask-image: linear-gradient(90deg, transparent 0, #000 18px, #000 calc(100% - 18px), transparent 100%);
}

.tabs-bar__label {
  flex: 0 0 auto;
  font-family: var(--font-mono);
  font-size: 9px;
  letter-spacing: 0.14em;
  color: var(--ink-300);
  text-transform: uppercase;
}

.tabs-bar__scroll {
  display: flex;
  flex: 1;
  gap: 7px;
  align-items: center;
  min-width: 0;
  overflow-x: auto;
  scrollbar-width: none;
}

.tabs-bar__scroll::-webkit-scrollbar {
  display: none;
}

.tabs-bar__chip {
  display: inline-flex;
  flex: 0 0 auto;
  gap: 6px;
  align-items: center;
  height: 31px;
  padding: 0 9px 0 11px;
  font-family: var(--font-sans);
  font-size: 12px;
  font-weight: 500;
  color: var(--ink-500);
  white-space: nowrap;
  cursor: pointer;
  background: rgb(255 255 255 / 78%);
  border: 1px solid transparent;
  border-radius: 999px;
  transition:
    color 0.16s ease,
    background-color 0.16s ease,
    border-color 0.16s ease;
}

.tabs-bar__chip:hover {
  color: var(--ink-800);
  background: var(--paper-50);
  border-color: var(--line);
}

.tabs-bar__chip.is-active {
  color: #ffffff;
  background: #18304f;
  border-color: var(--ink-900);
  box-shadow: 0 8px 16px -14px rgb(23 36 31 / 80%);
}

.tabs-bar__dot {
  width: 5px;
  height: 5px;
  background: var(--accent-500);
  border-radius: 50%;
}

.tabs-bar__icon {
  font-size: 13px;
  color: var(--ink-400);
}

.tabs-bar__title {
  transform: translateY(-1px);
}

.tabs-bar__close {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 16px;
  height: 16px;
  margin-left: 1px;
  font-size: 10px;
  color: var(--ink-300);
  border-radius: 50%;
  opacity: 0;
  transition:
    opacity 0.16s ease,
    background-color 0.16s ease;
}

.tabs-bar__chip:hover .tabs-bar__close,
.tabs-bar__chip.is-active .tabs-bar__close {
  opacity: 1;
}

.tabs-bar__close:hover {
  color: var(--ink-800);
  background: rgb(255 255 255 / 16%);
}

.tabs-bar__chip.is-active .tabs-bar__close {
  color: rgb(253 248 239 / 55%);
}

.tabs-bar__chip.is-active .tabs-bar__close:hover {
  color: #fdf8ef;
}

@media (max-width: 1100px) {
  .tabs-bar {
    padding: 0 20px;
  }
}

@media (max-width: 820px) {
  .tabs-bar__label {
    display: none;
  }
}
</style>


