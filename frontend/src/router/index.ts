import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'

import { usePermissionStore } from '@/stores/permission'
import { useUserStore } from '@/stores/user'
import { recordLogin } from '@/utils/loginHistory'

/** 布局路由名：动态路由以它为父级注册，业务路由都挂在「左侧菜单 + 顶部多标签 + 工作区」里 */
export const LAYOUT_ROUTE_NAME = 'Layout'

/** 登录页与登录后的默认落地页，路由口径保持一致 */
export const LOGIN_PATH = '/login'
export const HOME_PATH = '/home'

/**
 * 静态路由：布局骨架、登录页、主页与个人中心、兜底 404。
 *
 * 业务路由不写在这里——由后端菜单树动态生成后注册（见 stores/permission.ts），
 * 这样左侧菜单、顶部标签与路由表三者口径一致。
 *
 * 主页与个人中心与一样属于框架级页面（不进 sys_menu 菜单树）：
 * 主页是登录后的默认落地页，个人中心从右上角用户菜单进入，因此固定注册在这里。
 */
const staticRoutes: RouteRecordRaw[] = [
  {
    path: LOGIN_PATH,
    name: 'Login',
    component: () => import('@/views/login/index.vue'),
    meta: { title: '登录', hideInTabs: true },
  },
  {
    path: '/',
    name: LAYOUT_ROUTE_NAME,
    component: () => import('@/layout/index.vue'),
    redirect: HOME_PATH,
    children: [
      {
        path: 'home',
        name: 'Dashboard',
        component: () => import('@/views/dashboard/index.vue'),
        meta: { title: '主页', icon: 'HomeFilled' },
      },
      {
        path: 'profile',
        name: 'Profile',
        component: () => import('@/views/profile/index.vue'),
        meta: { title: '个人中心', icon: 'UserFilled' },
      },
      // 文档详情与一样是框架级页面（从台账点进来，不进左侧菜单），因此固定注册在这里
      {
        path: 'doc/search/qa',
        name: 'DocSearchQaIndex',
        component: () => import('@/views/doc/search/qa/index.vue'),
        meta: { title: '文档问答', icon: 'Document' },
      },
      {
        path: 'doc/search/business',
        name: 'DocSearchBusinessIndex',
        component: () => import('@/views/doc/search/business/index.vue'),
        meta: { title: '业务查询', icon: 'Search' },
      },
      {
        path: 'doc/document-detail/:id',
        name: 'DocDocumentDetail',
        component: () => import('@/views/doc/document/detail.vue'),
        meta: { title: '文档详情', icon: 'Document' },
      },
    ],
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'NotFound',
    component: () => import('@/views/error/404.vue'),
    meta: { title: '页面不存在', hideInTabs: true },
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes: staticRoutes,
})

/** 已注册的动态路由名，退出登录时逐条摘掉，避免下一个账号看到上一个账号能访问的页面 */
let registeredRouteNames: string[] = []

/** 本次会话是否已经把菜单路由注册进路由表（退出登录后重置） */
let routesRegistered = false

/** 把菜单树生成的路由挂到布局路由下 */
function registerRoutes(routes: RouteRecordRaw[]): void {
  for (const route of routes) {
    const name = typeof route.name === 'string' ? route.name : ''
    if (name && router.hasRoute(name)) {
      // 路由名由组件路径推导，同名说明两条菜单指向了同一个视图：只能注册一条，
      // 否则后注册的会顶掉前一条，标签与 keep-alive 也会串页。发现即提示，由菜单数据来修。
      console.warn(`[router] 菜单路由名重复，已跳过：${name}（路径 ${route.path}）`)
      continue
    }
    router.addRoute(LAYOUT_ROUTE_NAME, route)
    if (name) {
      registeredRouteNames.push(name)
    }
  }
}

/** 确保菜单路由已注册；本次调用真的注册了路由时返回 true（调用方据此重新解析当前地址） */
function ensureRoutesRegistered(routes: RouteRecordRaw[]): boolean {
  if (routesRegistered) {
    return false
  }
  registerRoutes(routes)
  routesRegistered = true
  return true
}

/** 登录后用当前账号的菜单路由校验退出前保存的地址。 */
export async function goToLoginLandingPage(): Promise<void> {
  const user = useUserStore().userInfo
  const exitPath = user ? recordLogin(user.userId) : null
  ensureRoutesRegistered(usePermissionStore().dynamicRoutes)

  const target = exitPath?.startsWith('/') ? router.resolve(exitPath) : null
  if (target?.matched.some((record) => record.name === LAYOUT_ROUTE_NAME)) {
    await router.replace(target.fullPath)
    return
  }
  await router.replace(HOME_PATH)
}

/** 摘掉全部动态路由（退出登录、切换账号时调用） */
export function resetDynamicRoutes(): void {
  for (const name of registeredRouteNames) {
    if (router.hasRoute(name)) {
      router.removeRoute(name)
    }
  }
  registeredRouteNames = []
  routesRegistered = false
}

/**
 * 路由守卫。
 *
 * 登录态与路由表是两件要先就位的事，顺序不能颠倒：
 *
 *   1. 登录页：已登录直接回主页（保持一致），未登录放行；
 *   2. 未登录：一律去登录页，登录后按账号决定落地页；
 *   3. 已登录：**先**确保用户信息与菜单已加载、菜单路由已注册，再放行。
 *      这一步必须放在页面前置判断之前——刷新时当前地址可能是动态注册的菜单页面，
 *      它在路由表里还没出现，会先命中兜底 404；若此时直接放行，用户看到的就是 404 页。
 *      注册完路由后返回一次"重新解析当前地址"，页面才会正确命中。
 *
 * 业务页面在菜单路由注册前可能匹配到兜底 404，未登录时仍先跳登录页。
 *
 * 换取失败（令牌失效、后端异常）时清掉本地登录态并回登录页：停在空白页或与"已登录访问登录页
 * 跳主页"的规则互相弹跳都更糟。
 */
router.beforeEach(async (to) => {
  const userStore = useUserStore()
  const permissionStore = usePermissionStore()

  if (to.path === LOGIN_PATH) {
    return userStore.isLoggedIn ? { path: HOME_PATH } : true
  }

  if (!userStore.isLoggedIn) {
    return { path: LOGIN_PATH }
  }

  try {
    if (!userStore.sessionLoaded) {
      await userStore.loadSession()
    }
  } catch (error) {
    console.warn('[router] 登录态加载失败，已回登录页', error)
    userStore.resetSession()
    permissionStore.clear()
    resetDynamicRoutes()
    return { path: LOGIN_PATH }
  }

  if (ensureRoutesRegistered(permissionStore.dynamicRoutes)) {
    // 路由表刚变化：当前地址按新路由表再解析一次
    return { path: to.path, query: to.query, hash: to.hash, replace: true }
  }

  return true
})

export default router
