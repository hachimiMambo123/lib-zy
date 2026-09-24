import { get, put } from '@/api/request'

/**
 * 个人中心资料，字段与后端 ProfileVo 对齐。
 *
 * 只有姓名、手机号、邮箱、岗位可改；账号只读展示，部门、状态、角色由管理员维护。
 */
export interface Profile {
  username: string
  realName: string
  mobile: string | null
  email: string | null
  jobTitle: string | null
}

/** 资料提交体 */
export interface ProfilePayload {
  realName: string
  mobile: string
  email: string
  jobTitle: string
}

/** 修改密码提交体 */
export interface ChangePasswordPayload {
  oldPassword: string
  newPassword: string
  confirmPassword: string
}

/** 查看本人资料 */
export function getProfile(): Promise<Profile> {
  return get<Profile>('/profile')
}

/** 维护本人资料 */
export function updateProfile(payload: ProfilePayload): Promise<Profile> {
  return put<Profile>('/profile', payload)
}

/** 修改本人密码：成功后服务端会清空该用户全部会话，需要重新登录 */
export function changePassword(payload: ChangePasswordPayload): Promise<void> {
  return put<void>('/profile/password', payload)
}
