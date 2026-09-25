import type { PageResult } from '@/types/api'
import type {
  ConfigPayload,
  ConfigRow,
  DeptDetail,
  DeptNode,
  DeptPayload,
  EnableStatusPayload,
  MenuNode,
  MenuPayload,
  RoleOption,
  RolePayload,
  RoleRow,
  UserDetail,
  UserImportResult,
  UserPayload,
  UserQuery,
  UserRow,
} from '@/types/system'
import { del, get, post, put, type RequestOptions } from '@/api/request'

/**
 * 系统管理接口（模块三）。
 *
 * 路径口径：统一前缀 /api（axios 的 baseURL），本文件里的 url 都是相对该前缀的路径。
 * 授权口径：每个接口对应一个权限标识，取值与 sys_menu.permission_code 一致
 * （见 docs/页面清单.md 第 2 节）；权限校验在服务端，前端只控制按钮显隐。
 */

/* ------------------------------- 用户管理 ------------------------------- */

/** 分页查询用户 */
export function pageUsers(query: UserQuery): Promise<PageResult<UserRow>> {
  return get<PageResult<UserRow>>('/system/users', { ...query })
}

/** 用户详情（编辑抽屉与分配角色弹窗回显） */
export function getUser(id: number): Promise<UserDetail> {
  return get<UserDetail>(`/system/users/${id}`)
}

/** 该用户已分配的角色ID */
export function getUserRoles(id: number): Promise<number[]> {
  return get<number[]>(`/system/users/${id}/roles`)
}

/** 新增用户 */
export function createUser(payload: UserPayload): Promise<number> {
  return post<number>('/system/users', payload)
}

/** 编辑用户 */
export function updateUser(id: number, payload: UserPayload): Promise<void> {
  return put<void>(`/system/users/${id}`, payload)
}

/** 启用 / 停用账号 */
export function updateUserStatus(id: number, payload: EnableStatusPayload): Promise<void> {
  return put<void>(`/system/users/${id}/status`, payload)
}

/** 重置密码为默认密码 */
export function resetUserPassword(id: number): Promise<void> {
  return put<void>(`/system/users/${id}/password/reset`)
}

/** 分配角色（整表覆盖） */
export function assignUserRoles(id: number, roleIds: number[]): Promise<void> {
  return put<void>(`/system/users/${id}/roles`, { roleIds })
}

/** 删除用户 */
export function deleteUser(id: number): Promise<void> {
  return del<void>(`/system/users/${id}`)
}

/**
 * 用户批量导入：把表格文件以 multipart 形式提交。
 *
 * 走 axios 的原始 request 入口会自动带上令牌；文件字段名与后端 @RequestPart("file") 一致。
 */
export function importUsers(file: File): Promise<UserImportResult> {
  const formData = new FormData()
  formData.append('file', file)
  return post<UserImportResult>('/system/users/import', formData)
}

/* ------------------------------- 部门管理 ------------------------------- */

/**
 * 部门树（含停用部门）。
 *
 * `silent` 供文档台账这类"顺手展开部门下拉"的地方用：没有部门查看权限时下拉留空即可，
 * 不必在用户没做任何操作时就弹一条权限提示。
 */
export function getDeptTree(options?: RequestOptions): Promise<DeptNode[]> {
  return get<DeptNode[]>('/system/depts/tree', undefined, options)
}

/** 部门详情 */
export function getDept(id: number): Promise<DeptDetail> {
  return get<DeptDetail>(`/system/depts/${id}`)
}

/** 新增部门 */
export function createDept(payload: DeptPayload): Promise<number> {
  return post<number>('/system/depts', payload)
}

/** 编辑部门 */
export function updateDept(id: number, payload: DeptPayload): Promise<void> {
  return put<void>(`/system/depts/${id}`, payload)
}

/** 启用 / 停用部门 */
export function updateDeptStatus(id: number, payload: EnableStatusPayload): Promise<void> {
  return put<void>(`/system/depts/${id}/status`, payload)
}

/** 删除部门 */
export function deleteDept(id: number): Promise<void> {
  return del<void>(`/system/depts/${id}`)
}

/* ------------------------------- 菜单管理 ------------------------------- */

/** 菜单树（管理视图，含停用菜单与按钮、接口节点） */
export function getMenuTree(): Promise<MenuNode[]> {
  return get<MenuNode[]>('/system/menus/tree')
}

/** 菜单详情 */
export function getMenu(id: number): Promise<MenuNode> {
  return get<MenuNode>(`/system/menus/${id}`)
}

/** 新增菜单 */
export function createMenu(payload: MenuPayload): Promise<number> {
  return post<number>('/system/menus', payload)
}

/** 编辑菜单 */
export function updateMenu(id: number, payload: MenuPayload): Promise<void> {
  return put<void>(`/system/menus/${id}`, payload)
}

/** 删除菜单 */
export function deleteMenu(id: number): Promise<void> {
  return del<void>(`/system/menus/${id}`)
}

/* ------------------------------- 角色管理 ------------------------------- */

/** 分页查询角色 */
export function pageRoles(query: {
  pageNum: number
  pageSize: number
  roleName?: string
  roleCode?: string
  status?: number | null
}): Promise<PageResult<RoleRow>> {
  return get<PageResult<RoleRow>>('/system/roles', { ...query })
}

/** 启用角色下拉选项（用户分配角色、用户表单里的角色多选共用） */
export function getRoleOptions(): Promise<RoleOption[]> {
  return get<RoleOption[]>('/system/roles/options')
}

/** 角色详情 */
export function getRole(id: number): Promise<RoleRow> {
  return get<RoleRow>(`/system/roles/${id}`)
}

/** 角色已授权的菜单ID */
export function getRoleMenus(id: number): Promise<number[]> {
  return get<number[]>(`/system/roles/${id}/menus`)
}

/** 角色已授权的部门ID */
export function getRoleDeptScopes(id: number): Promise<number[]> {
  return get<number[]>(`/system/roles/${id}/dept-scopes`)
}

/** 新增角色 */
export function createRole(payload: RolePayload): Promise<number> {
  return post<number>('/system/roles', payload)
}

/** 编辑角色基础信息 */
export function updateRole(id: number, payload: RolePayload): Promise<void> {
  return put<void>(`/system/roles/${id}`, payload)
}

/** 启用 / 停用角色 */
export function updateRoleStatus(id: number, payload: EnableStatusPayload): Promise<void> {
  return put<void>(`/system/roles/${id}/status`, payload)
}

/** 分配菜单范围（整表覆盖） */
export function assignRoleMenus(id: number, menuIds: number[]): Promise<void> {
  return put<void>(`/system/roles/${id}/menus`, { menuIds })
}

/** 分配部门范围（整表覆盖） */
export function assignRoleDeptScopes(id: number, deptIds: number[]): Promise<void> {
  return put<void>(`/system/roles/${id}/dept-scopes`, { deptIds })
}

/** 删除角色 */
export function deleteRole(id: number): Promise<void> {
  return del<void>(`/system/roles/${id}`)
}

/* ------------------------------- 系统配置 ------------------------------- */

/** 分页查询配置 */
export function pageConfigs(query: {
  pageNum: number
  pageSize: number
  configKey?: string
  configName?: string
  status?: number | null
}): Promise<PageResult<ConfigRow>> {
  return get<PageResult<ConfigRow>>('/system/configs', { ...query })
}

/** 配置详情 */
export function getConfig(id: number): Promise<ConfigRow> {
  return get<ConfigRow>(`/system/configs/${id}`)
}

/** 新增配置 */
export function createConfig(payload: ConfigPayload): Promise<number> {
  return post<number>('/system/configs', payload)
}

/** 编辑配置（含启停状态） */
export function updateConfig(id: number, payload: ConfigPayload): Promise<void> {
  return put<void>(`/system/configs/${id}`, payload)
}

/** 删除配置 */
export function deleteConfig(id: number): Promise<void> {
  return del<void>(`/system/configs/${id}`)
}
