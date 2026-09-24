import { computed, ref } from 'vue'
import { defineStore } from 'pinia'

import { getCurrentUser, getMyMenus, login as loginApi, type LoginPayload } from '@/api/auth'
import { usePermissionStore } from '@/stores/permission'
import type { LoginUser } from '@/types/user'
import { clearToken, getToken, setToken } from '@/utils/auth'

/**
 * 登录用户状态：令牌、用户信息、权限标识、菜单。
 *
 * 令牌存 localStorage（多标签页共享、刷新不丢失），用户信息与权限每次进入应用时用令牌
 * 向后端换一次（loadSession）——权限以服务端为准，前端不做判断依据。
 *
 * sessionLoaded 表示"本次页面加载已经拉过用户信息与菜单"：刷新后由路由守卫触发加载，
 * 登录成功后由本 store 直接写入，两种入口都不会重复请求。
 */
export const useUserStore = defineStore('user', () => {
  const token = ref<string | null>(getToken())
  const userInfo = ref<LoginUser | null>(null)
  const sessionLoaded = ref(false)

  const isLoggedIn = computed(() => token.value !== null)
  const permissionCodes = computed(() => userInfo.value?.permissions ?? [])
  /** 顶部用户区展示的姓名；接口未返回时退回账号 */
  const displayName = computed(() => userInfo.value?.realName || userInfo.value?.username || '')

  /** 账号密码登录：成功后写入令牌、用户信息与菜单 */
  async function login(payload: LoginPayload): Promise<void> {
    const result = await loginApi(payload)
    setToken(result.token)
    token.value = result.token
    userInfo.value = result.user
    sessionLoaded.value = true
    await loadMenus()
  }

  /**
   * 用令牌换取用户信息与菜单（刷新页面、新开标签页时用）。
   *
   * 两者并行请求：用户信息用于权限标识，菜单用于左侧导航与动态路由，互不依赖。
   */
  async function loadSession(): Promise<void> {
    const [user, menus] = await Promise.all([getCurrentUser(), getMyMenus()])
    userInfo.value = user
    usePermissionStore().setMenuTree(menus)
    sessionLoaded.value = true
  }

  /** 重新拉取菜单（权限被调整后刷新页面即走这条路径） */
  async function loadMenus(): Promise<void> {
    const menus = await getMyMenus()
    usePermissionStore().setMenuTree(menus)
  }

  /** 退出登录、会话失效时清理本地登录态 */
  function resetSession(): void {
    clearToken()
    token.value = null
    userInfo.value = null
    sessionLoaded.value = false
  }

  /** 资料修改后同步本地用户信息（顶部用户区随即更新，无需重新登录） */
  function patchUserInfo(patch: Partial<LoginUser>): void {
    if (userInfo.value) {
      userInfo.value = { ...userInfo.value, ...patch }
    }
  }

  /** 权限标识判断：超管恒为真，未传标识表示不限制 */
  function hasPermission(permissionCode?: string | null): boolean {
    if (!permissionCode) {
      return true
    }
    if (userInfo.value?.admin) {
      return true
    }
    return permissionCodes.value.includes(permissionCode)
  }

  return {
    token,
    userInfo,
    sessionLoaded,
    isLoggedIn,
    permissionCodes,
    displayName,
    login,
    loadSession,
    loadMenus,
    resetSession,
    patchUserInfo,
    hasPermission,
  }
})
