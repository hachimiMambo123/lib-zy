import { computed, ref, watch } from 'vue'
import { defineStore } from 'pinia'

/** 顶部多标签的一项 */
export interface TabItem {
  path: string
  title: string
  /** 组件名，keep-alive 的 include 按它匹配（与路由名一致） */
  name?: string
  /** 图标名，取路由 meta.icon（业务页面对应 sys_menu.icon，与左侧菜单同一个图标） */
  icon?: string
}

/** 标签历史在浏览器本地的存储键（：同样把标签历史放 localStorage） */
const STORAGE_KEY = 'docCenter.tabs'
const HOME_TAB: TabItem = { path: '/home', title: '主页', name: 'Dashboard', icon: 'HomeFilled' }

/** 智能检索的两个子入口共用一个顶部标签。 */
export function tabPath(path: string): string {
  return path === '/doc/search/qa' || path === '/doc/search/business' ? '/doc/search' : path
}

/**
 * 顶部多标签状态：路由变化时登记标签，关闭时移除。
 *
 * 缓存名单只取已打开且有组件名的标签，未打开过的页面不占内存。
 *
 * 标签历史会写到 localStorage，刷新后接着用（同样如此）；**退出登录时清掉**，
 * 避免下一个登录的人看到上一个人的页面标题（系统没有清，这里按不跨账号残留处理）。
 */
export const useTabsStore = defineStore('tabs', () => {
  const tabs = ref<TabItem[]>([])
  const activePath = ref('')

  const cachedViews = computed(() =>
    tabs.value.filter((tab) => tab.name).map((tab) => tab.name as string),
  )

  function addTab(tab: TabItem): void {
    tab = { ...tab, path: tabPath(tab.path), ...(tabPath(tab.path) === '/doc/search' ? { title: '智能检索', name: 'DocSearchIndex', icon: 'Search' } : {}) }
    if (tab.path === HOME_TAB.path) {
      tabs.value = [HOME_TAB, ...tabs.value.filter((item) => item.path !== HOME_TAB.path)]
    } else {
      if (!tabs.value.some((item) => item.path === tab.path)) {
        tabs.value.push(tab)
      }
      ensureHomeFirst()
    }
    activePath.value = tab.path
  }

  function removeTab(path: string): void {
    if (path === HOME_TAB.path) {
      return
    }
    tabs.value = tabs.value.filter((item) => item.path !== path)
    ensureHomeFirst()
  }

  /**
   * 改某个标签的标题。
   *
   * 文档详情这类"一个视图会被打开成多个标签"的页面靠它把文档名带进标签——否则同时打开几份文档，
   * 标签全叫「文档详情」分不清是哪一个。改的是标签记录本身，
   * 所以刷新后按历史恢复出来的标题也是带文档名的。
   */
  function setTitle(path: string, title: string): void {
    const tab = tabs.value.find((item) => item.path === path)
    if (tab && tab.title !== title) {
      tab.title = title
    }
  }

  /**
   * 用本地的标签历史补全当前标签列表。
   *
   * `keep` 由调用方给出：只有路由表里还有的路径才恢复——路由表是按当前登录人的菜单注册的，
   * 因此"上次能看、这次没权限"的页面自然不会回来，也不会留下打不开的标签。
   * 恢复时保留上次的顺序，当前页标签（本次访问刚登记的）排在最后。
   */
  function restore(keep: (path: string) => boolean): void {
    const normalized = readPersisted().map((tab) => {
      const path = tabPath(tab.path)
      return path === '/doc/search'
        ? { ...tab, path, title: '智能检索', name: 'DocSearchIndex', icon: 'Search' }
        : { ...tab, path }
    })
    const saved = Array.from(new Map(normalized.map((tab) => [tab.path, tab] as const)).values())
      .filter((tab) => keep(tab.path) || tab.path === '/doc/search')
    const extra = tabs.value.filter((tab) => !saved.some((item) => item.path === tab.path))
    tabs.value = [HOME_TAB, ...[...saved, ...extra].filter((tab) => tab.path !== HOME_TAB.path)]
  }

  function reset(): void {
    tabs.value = [HOME_TAB]
    activePath.value = ''
    clearPersisted()
  }

  function ensureHomeFirst(): void {
    tabs.value = [HOME_TAB, ...tabs.value.filter((tab) => tab.path !== HOME_TAB.path)]
  }

  /** 读本地历史：存的东西坏了或格式不对就当没有，不影响进入系统 */
  function readPersisted(): TabItem[] {
    try {
      const raw = localStorage.getItem(STORAGE_KEY)
      const parsed: unknown = raw ? JSON.parse(raw) : null
      if (!Array.isArray(parsed)) {
        return []
      }
      return parsed
        .filter(
          (item): item is TabItem =>
            !!item && typeof item.path === 'string' && typeof item.title === 'string',
        )
        .map((item) => ({
          path: item.path,
          title: item.title,
          name: typeof item.name === 'string' ? item.name : undefined,
          icon: typeof item.icon === 'string' ? item.icon : undefined,
        }))
    } catch {
      return []
    }
  }

  function clearPersisted(): void {
    try {
      localStorage.removeItem(STORAGE_KEY)
    } catch {
      // 存储不可用（隐私模式等）时忽略：标签在本次会话里照常工作
    }
  }

  // 标签增删即落盘；写失败不影响使用
  watch(
    tabs,
    (value) => {
      try {
        localStorage.setItem(STORAGE_KEY, JSON.stringify(value))
      } catch {
        // 同上
      }
    },
    { deep: true },
  )

  return { tabs, activePath, cachedViews, addTab, removeTab, setTitle, restore, reset }
})
