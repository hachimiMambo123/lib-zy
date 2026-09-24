import type { DashboardData } from '@/types/dashboard'
import { get } from '@/api/request'

/**
 * 首页工作台接口（模块二，需求 M02-001 ~ M02-004）。
 *
 * 只要求登录，不要求权限标识：首页是登录后的默认落地页，任何账号都要能打开；
 * 数据按文档可见性裁剪（服务端按当前用户的部门数据范围 + 访问策略 + 权限规则算）。
 */
export function getDashboard(): Promise<DashboardData> {
  return get<DashboardData>('/dashboard')
}
