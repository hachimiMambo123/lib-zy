import { get, post } from '@/api/request'
import type { MenuTreeItem } from '@/types/menu'
import type { LoginUser } from '@/types/user'

/** 登录入参，字段与后端 LoginRequest 对齐 */
export interface LoginPayload {
  username: string
  password: string
}

/** 登录返回：令牌 + 有效期（秒）+ 登录态用户 */
export interface LoginResult {
  token: string
  expiresIn: number
  user: LoginUser
}

/** 账号密码登录 */
export function login(payload: LoginPayload): Promise<LoginResult> {
  return post<LoginResult>('/auth/login', payload)
}

/** 退出登录：删除服务端会话 */
export function logout(): Promise<void> {
  return post<void>('/auth/logout')
}

/** 当前登录用户（含权限标识）：刷新页面、新开标签页时用它恢复登录态 */
export function getCurrentUser(): Promise<LoginUser> {
  return get<LoginUser>('/auth/me')
}

/** 当前登录用户的导航菜单树 */
export function getMyMenus(): Promise<MenuTreeItem[]> {
  return get<MenuTreeItem[]>('/auth/menus')
}
