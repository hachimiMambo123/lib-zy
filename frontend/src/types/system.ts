/**
 * 系统管理（模块三）的接口数据结构，字段与后端 VO / DTO 一一对应。
 *
 * 码值口径见 AGENTS.md 第 6 节状态字典：状态 1启用 0停用、菜单类型 1目录 2菜单 3按钮 4接口、
 * 数据范围 1本人 2本部门 3本部门及下级 4全部 5自定义部门、配置值类型 1字符串 2数字 3布尔 4JSON。
 */

/** 通用启停状态 */
export interface EnableStatusPayload {
  status: number
}

/* ------------------------------- 用户管理 ------------------------------- */

/** 用户列表行 */
export interface UserRow {
  id: number
  username: string
  realName: string
  mobile: string | null
  email: string | null
  deptId: number | null
  deptName: string | null
  jobTitle: string | null
  status: number
  /** 1 是系统超管：超管账号不允许停用与删除，前端据此隐藏对应入口 */
  isAdmin: number
  lastLoginTime: string | null
  createdAt: string | null
}

/** 用户详情：列表行 + 已分配角色与备注 */
export interface UserDetail extends UserRow {
  roleIds: number[]
  remark: string | null
}

/** 用户查询条件 */
export interface UserQuery {
  pageNum: number
  pageSize: number
  username?: string
  realName?: string
  deptId?: number | null
  status?: number | null
}

/** 新增 / 编辑用户提交体（登录账号只在新增时提交） */
export interface UserPayload {
  username?: string
  realName: string
  mobile?: string
  email?: string
  deptId?: number | null
  jobTitle?: string
  roleIds?: number[]
  status?: number
  remark?: string
}

/** 批量导入结果：整批校验通过才写入，因此成功数与失败数只有一个是非零 */
export interface UserImportResult {
  totalRows: number
  successCount: number
  failureCount: number
  errors: Array<{ rowNum: number; message: string }>
}

/* ------------------------------- 部门管理 ------------------------------- */

/** 部门树节点 */
export interface DeptNode {
  id: number
  parentId: number
  deptName: string
  deptCode: string | null
  leaderUserId: number | null
  leaderName: string | null
  sortNo: number
  status: number
  children?: DeptNode[]
}

/** 部门详情 */
export interface DeptDetail {
  id: number
  parentId: number
  parentName: string | null
  deptName: string
  deptCode: string | null
  leaderUserId: number | null
  leaderName: string | null
  sortNo: number
  status: number
  remark: string | null
  updatedAt: string | null
}

/** 新增 / 编辑部门提交体 */
export interface DeptPayload {
  parentId?: number | null
  deptName: string
  deptCode?: string
  leaderUserId?: number | null
  sortNo?: number
  status?: number
  remark?: string
}

/* ------------------------------- 菜单管理 ------------------------------- */

/** 菜单节点（管理视图，含停用菜单与按钮、接口节点） */
export interface MenuNode {
  id: number
  parentId: number
  menuName: string
  menuType: number
  path: string | null
  component: string | null
  permissionCode: string | null
  icon: string | null
  sortNo: number
  visible: number
  status: number
  remark: string | null
  createdAt: string | null
  children?: MenuNode[]
}

/** 新增 / 编辑菜单提交体 */
export interface MenuPayload {
  parentId?: number | null
  menuName: string
  menuType: number
  path?: string
  component?: string
  permissionCode?: string
  icon?: string
  sortNo?: number
  visible?: number
  status?: number
  remark?: string
}

/* ------------------------------- 角色管理 ------------------------------- */

/** 角色列表行 */
export interface RoleRow {
  id: number
  roleName: string
  roleCode: string
  dataScope: number
  status: number
  remark: string | null
  createdAt: string | null
}

/** 启用角色下拉项 */
export interface RoleOption {
  id: number
  roleName: string
  roleCode: string
  dataScope: number
  status: number
}

/** 新增 / 编辑角色提交体 */
export interface RolePayload {
  roleName: string
  roleCode: string
  dataScope: number
  status?: number
  remark?: string
}

/* ------------------------------- 系统配置 ------------------------------- */

/** 配置列表行 */
export interface ConfigRow {
  id: number
  configKey: string
  configName: string
  configValue: string
  valueType: number
  status: number
  remark: string | null
  updatedAt: string | null
}

/** 新增 / 编辑配置提交体 */
export interface ConfigPayload {
  configKey: string
  configName: string
  valueType: number
  configValue: string
  status?: number
  remark?: string
}
