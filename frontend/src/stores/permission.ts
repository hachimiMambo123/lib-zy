import { ref } from 'vue'
import { defineStore } from 'pinia'
import type { RouteComponent, RouteRecordRaw } from 'vue-router'

import { EnableStatus, MenuType, MenuVisible } from '@/constants/menu'
import type { MenuTreeItem } from '@/types/menu'

/**
 * 视图组件集合。import.meta.glob 的静态类型是 Promise<unknown>，
 * 这里按 vue-router 的惰性组件签名收窄；运行时仍是 () => import(...) 的模块加载器。
 */
const viewModules = import.meta.glob('../views/**/*.vue') as Record<
  string,
  () => Promise<RouteComponent>
>

/**
 * 菜单与路由：左侧菜单、顶部标签、路由表都从这里取，保证三者口径一致。
 *
 * 数据来源是后端按登录用户角色返回的菜单树（sys_menu）：登录成功后与刷新页面后
 * 由 user store 用令牌换取（见 stores/user.ts 的 login / loadSession）。
 */
export const usePermissionStore = defineStore('permission', () => {
  /** 左侧菜单用的树：只含可见的目录与菜单 */
  const menuTree = ref<MenuTreeItem[]>([])
  /** 由菜单树生成的路由，注册到 routers 时以 Layout 为父级 */
  const dynamicRoutes = ref<RouteRecordRaw[]>([])

  function setMenuTree(menus: MenuTreeItem[]): void {
    menus = normalizeSmartSearchMenus(menus)
    // 导航树只保留可见项；路由要从完整菜单树生成——隐藏菜单（visible = 0）也要能按路径访问
    menuTree.value = filterNavigationMenus(menus)
    dynamicRoutes.value = toRoutes(menus)
  }

  function clear(): void {
    menuTree.value = []
    dynamicRoutes.value = []
  }

  return { menuTree, dynamicRoutes, setMenuTree, clear }
})

/**
 * 兼容旧数据库菜单：父级智能检索已授权时，补齐两个固定子入口。
 * 这里只补导航节点，不新增后端权限；两个页面的接口仍由服务端权限校验。
 */
function normalizeSmartSearchMenus(menus: MenuTreeItem[]): MenuTreeItem[] {
  return menus.map((menu) => {
    const children = menu.children ? normalizeSmartSearchMenus(menu.children) : undefined
    if (menu.path !== '/doc/search' || menu.status !== EnableStatus.ENABLED) {
      return children ? { ...menu, children } : menu
    }
    const existing = children ?? []
    const makeChild = (path: string, name: string, component: string, icon: string, sortNo: number): MenuTreeItem => ({
      id: -Math.abs(path.length + sortNo), parentId: menu.id, menuName: name, menuType: MenuType.MENU,
      path, component, permissionCode: menu.permissionCode ?? 'doc:document:smartSearch', icon,
      sortNo, visible: MenuVisible.VISIBLE, status: EnableStatus.ENABLED,
    })
    const additions: MenuTreeItem[] = []
    if (!existing.some((item) => item.path === '/doc/search/qa')) additions.push(makeChild('/doc/search/qa', '文档问答', 'doc/search/qa/index', 'Document', 1))
    if (!existing.some((item) => item.path === '/doc/search/business')) additions.push(makeChild('/doc/search/business', '业务查询', 'doc/search/business/index', 'Search', 2))
    return { ...menu, menuType: MenuType.DIRECTORY, component: null, children: [...existing, ...additions].sort((a, b) => a.sortNo - b.sortNo) }
  })
}

/**
 * 只保留导航用的目录与菜单：按钮、接口不进左侧菜单，停用与隐藏的也不进。
 * 后端已经按权限过滤过一遍，这里再按状态与类型兜一次，避免脏数据漏进界面。
 */
function filterNavigationMenus(menus: MenuTreeItem[]): MenuTreeItem[] {
  return menus
    .filter(
      (menu) =>
        menu.status === EnableStatus.ENABLED &&
        menu.visible === MenuVisible.VISIBLE &&
        (menu.menuType === MenuType.DIRECTORY || menu.menuType === MenuType.MENU),
    )
    .map((menu) => ({
      ...menu,
      children: menu.children ? filterNavigationMenus(menu.children) : undefined,
    }))
}

/**
 * 菜单树转路由。
 *
 * 约定（sys_menu 的三列共同决定一条路由）：
 *   path      → 路由 path，后端存完整路径（如 /system/user），不按父子拼接
 *   component → 视图路径，相对于 src/views（如 system/user/index）
 *   路由名    → 由 component 推导（system/user/index → SystemUserIndex）
 *
 * 视图组件必须用 defineOptions({ name: 'SystemUserIndex' }) 声明同名，
 * 否则顶部多标签的 keep-alive 命中不了。
 */
function toRoutes(menus: MenuTreeItem[]): RouteRecordRaw[] {
  const routes: RouteRecordRaw[] = []

  for (const menu of menus) {
    if (menu.menuType === MenuType.DIRECTORY) {
      routes.push(...toRoutes(menu.children ?? []))
      continue
    }

    const componentPath = menu.component?.trim()
    if (!menu.path || !componentPath) {
      console.warn(`[permission] 菜单缺少 path 或 component，已跳过：${menu.menuName}`)
      continue
    }

    const view = viewModules[`../views/${trimComponentPath(componentPath)}.vue`]
    if (!view) {
      console.warn(`[permission] 菜单对应的视图不存在：${componentPath}（${menu.menuName}）`)
      continue
    }

    routes.push({
      path: menu.path,
      name: toRouteName(componentPath),
      component: view,
      meta: {
        title: menu.menuName,
        icon: menu.icon ?? undefined,
        permissionCode: menu.permissionCode ?? undefined,
      },
    })
  }

  return routes
}

function trimComponentPath(componentPath: string): string {
  return componentPath.replace(/^\/+/, '').replace(/\.vue$/, '')
}

function toRouteName(componentPath: string): string {
  return trimComponentPath(componentPath)
    .split('/')
    .filter(Boolean)
    .map((segment) => segment.charAt(0).toUpperCase() + segment.slice(1))
    .join('')
}
