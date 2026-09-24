/**
 * 日志审计（模块八）的字典与文案。
 *
 * 日志表里存的是**码值**（模块名 `DOCUMENT`、业务类型 `DOCUMENT_INSERT`），
 * 页面上显示中文——线上「操作日志」页显示的也是"系统管理""修改用户状态"这类中文，
 * 两边的口径一致，只是翻译这一步放在前端（与本项目其它字典的做法相同）。
 *
 * 取不到对应文案时原样显示码值，方便新加的码值一眼看出来还没配文案。
 */

/** sys_oper_log.module_name 的取值与文案（与后端 OperModule 对齐） */
export const OPER_MODULE_OPTIONS = [
  { value: 'AUTH', label: '登录认证' },
  { value: 'SYSTEM', label: '系统管理' },
  { value: 'DOCUMENT', label: '文档中心' },
  { value: 'FILE', label: '文件服务' },
  { value: 'WORKFLOW', label: '审批流程' },
] as const

export function operModuleLabel(moduleName: string | null | undefined): string {
  if (!moduleName) {
    return '-'
  }
  return OPER_MODULE_OPTIONS.find((item) => item.value === moduleName)?.label ?? moduleName
}

/**
 * sys_oper_log.biz_type 的取值与文案。
 *
 * 取值来自各业务模块调用操作日志时传的业务类型常量（后端 `BIZ_*`），一一对应；
 * 新增业务类型时在这里补一条，取不到文案会原样显示码值。
 */
export const OPER_BIZ_TYPE_OPTIONS = [
  // 登录认证与个人中心
  { value: 'CHANGE_PASSWORD', label: '修改密码' },
  { value: 'UPDATE_PROFILE', label: '修改个人资料' },
  // 系统管理
  { value: 'USER_INSERT', label: '新增用户' },
  { value: 'USER_UPDATE', label: '编辑用户' },
  { value: 'USER_DELETE', label: '删除用户' },
  { value: 'USER_IMPORT', label: '导入用户' },
  { value: 'USER_RESET_PASSWORD', label: '重置用户密码' },
  { value: 'USER_UPDATE_STATUS', label: '修改用户状态' },
  { value: 'USER_ASSIGN_ROLE', label: '用户分配角色' },
  { value: 'DEPT_INSERT', label: '新增部门' },
  { value: 'DEPT_UPDATE', label: '编辑部门' },
  { value: 'DEPT_DELETE', label: '删除部门' },
  { value: 'DEPT_UPDATE_STATUS', label: '修改部门状态' },
  { value: 'ROLE_INSERT', label: '新增角色' },
  { value: 'ROLE_UPDATE', label: '编辑角色' },
  { value: 'ROLE_DELETE', label: '删除角色' },
  { value: 'ROLE_UPDATE_STATUS', label: '修改角色状态' },
  { value: 'ROLE_ASSIGN_MENU', label: '角色分配菜单' },
  { value: 'ROLE_ASSIGN_DEPT_SCOPE', label: '角色分配部门范围' },
  { value: 'MENU_INSERT', label: '新增菜单' },
  { value: 'MENU_UPDATE', label: '编辑菜单' },
  { value: 'MENU_DELETE', label: '删除菜单' },
  { value: 'CONFIG_INSERT', label: '新增系统配置' },
  { value: 'CONFIG_UPDATE', label: '编辑系统配置' },
  { value: 'CONFIG_DELETE', label: '删除系统配置' },
  // 文档中心
  { value: 'CATEGORY_INSERT', label: '新增分类' },
  { value: 'CATEGORY_UPDATE', label: '编辑分类' },
  { value: 'CATEGORY_DELETE', label: '删除分类' },
  { value: 'CATEGORY_FIELD_INSERT', label: '新增扩展字段' },
  { value: 'CATEGORY_FIELD_UPDATE', label: '编辑扩展字段' },
  { value: 'CATEGORY_FIELD_DELETE', label: '删除扩展字段' },
  { value: 'CATEGORY_FIELD_UPDATE_STATUS', label: '扩展字段启停' },
  { value: 'TAG_INSERT', label: '新增标签' },
  { value: 'TAG_UPDATE', label: '编辑标签' },
  { value: 'TAG_DELETE', label: '删除标签' },
  { value: 'VERSION_RULE_INSERT', label: '新增版本规则' },
  { value: 'VERSION_RULE_UPDATE', label: '编辑版本规则' },
  { value: 'VERSION_RULE_DELETE', label: '删除版本规则' },
  { value: 'VERSION_RULE_UPDATE_STATUS', label: '版本规则启停' },
  { value: 'PERMISSION_RULE_INSERT', label: '新增权限规则' },
  { value: 'PERMISSION_RULE_UPDATE', label: '编辑权限规则' },
  { value: 'PERMISSION_RULE_DELETE', label: '删除权限规则' },
  { value: 'DOCUMENT_INSERT', label: '新增文档' },
  { value: 'DOCUMENT_UPDATE', label: '编辑文档' },
  { value: 'DOCUMENT_DELETE', label: '删除文档' },
  { value: 'DOCUMENT_VOID', label: '作废文档' },
  { value: 'DOCUMENT_ARCHIVE', label: '归档文档' },
  { value: 'DOCUMENT_ENABLE', label: '文档重新启用' },
  { value: 'DOCUMENT_EXT_UPDATE', label: '编辑文档扩展字段' },
  { value: 'VERSION_UPLOAD', label: '上传版本' },
  { value: 'VERSION_PUBLISH', label: '发布版本' },
  { value: 'VERSION_ROLLBACK', label: '版本回滚' },
  // 审批流程
  { value: 'APPROVAL_SUBMIT', label: '提交审核' },
  { value: 'APPROVAL_APPROVE', label: '审批通过' },
  { value: 'APPROVAL_REJECT', label: '审批驳回' },
  // 文件服务
  { value: 'FILE_UPLOAD', label: '文件上传' },
] as const

export function operBizTypeLabel(bizType: string | null | undefined): string {
  if (!bizType) {
    return '-'
  }
  return OPER_BIZ_TYPE_OPTIONS.find((item) => item.value === bizType)?.label ?? bizType
}

/** sys_login_log.login_result / sys_oper_log.operation_result / doc_access_log.result_status：1成功 0失败 */
export const RESULT_OPTIONS = [
  { value: 1, label: '成功' },
  { value: 0, label: '失败' },
] as const

export function resultLabel(result: number | null | undefined): string {
  return RESULT_OPTIONS.find((item) => item.value === result)?.label ?? '-'
}

/** 结果对应的标签颜色 */
export function resultTagType(result: number | null | undefined): 'success' | 'danger' | 'info' {
  if (result === 1) {
    return 'success'
  }
  if (result === 0) {
    return 'danger'
  }
  return 'info'
}
