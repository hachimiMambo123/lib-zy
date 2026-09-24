/**
 * 登录态用户信息，字段与后端 com.twd.doccenter.security.LoginUser 对齐。
 */
export interface LoginUser {
  userId: number
  username: string
  realName: string
  deptId: number | null
  /** 系统超管：跳过权限标识校验 */
  admin: boolean
  /** 权限标识集合，取值与 sys_menu.permission_code 一致 */
  permissions: string[]
}
