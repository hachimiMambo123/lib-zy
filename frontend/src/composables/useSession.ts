import { logout as logoutApi } from '@/api/auth'
import router, { LAYOUT_ROUTE_NAME, LOGIN_PATH, resetDynamicRoutes } from '@/router'
import { usePermissionStore } from '@/stores/permission'
import { useTabsStore } from '@/stores/tabs'
import { useUserStore } from '@/stores/user'
import { recordLogout } from '@/utils/loginHistory'

/**
 * 会话收尾：退出登录与"修改密码后必须重新登录"两条路径都走这里。
 *
 * 要同时清掉四样东西，缺一样都会留下上一个账号的痕迹：
 *   1. 服务端会话（调退出接口删 Redis 会话）
 *   2. 令牌与用户信息（user store）
 *   3. 菜单与动态路由（permission store + 路由表）
 *   4. 顶部多标签与 keep-alive 缓存名单（tabs store）
 */
export function useSession() {
  const userStore = useUserStore()
  const permissionStore = usePermissionStore()
  const tabsStore = useTabsStore()

  /** 只清理前端登录态（服务端会话已失效，或后端已清掉时使用） */
  function clearLocalSession(): void {
    userStore.resetSession()
    permissionStore.clear()
    resetDynamicRoutes()
    tabsStore.reset()
  }

  /**
   * 主动退出登录：先让服务端删会话，再清理本地状态并回登录页。
   *
   * 退出接口失败也照样清本地并回登录页——用户的目标是"退出去"，
   * 卡在页面里报错反而更糟；服务端会话有有效期兜底。
   */
  async function logout(): Promise<void> {
    const userId = userStore.userInfo?.userId
    const route = router.currentRoute.value
    if (userId !== undefined) {
      const exitPath = route.matched.some((record) => record.name === LAYOUT_ROUTE_NAME)
        ? route.fullPath
        : null
      recordLogout(userId, exitPath)
    }
    try {
      await logoutApi()
    } catch (error) {
      console.warn('[session] 退出登录接口调用失败，已清理本地登录态', error)
    } finally {
      clearLocalSession()
      await router.replace(LOGIN_PATH)
    }
  }

  return { logout, clearLocalSession }
}
