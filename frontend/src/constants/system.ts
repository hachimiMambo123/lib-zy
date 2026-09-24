/**
 * 系统管理的码值与选项文案，取值与 sys_role.data_scope、sys_config.value_type、
 * sys_menu.menu_type 一致（AGENTS.md 第 6 节），不要在页面里裸写数字。
 */

/** sys_role.data_scope：1本人 2本部门 3本部门及下级 4全部 5自定义部门 */
export const DataScope = {
  SELF: 1,
  DEPT: 2,
  DEPT_AND_CHILDREN: 3,
  ALL: 4,
  CUSTOM_DEPT: 5,
} as const

/**
 * 数据范围下拉项，顺序与线上一致（由大到小）。
 * 文案取自线上角色列表与新增角色表单：全部数据 / 本部门及下级 / 本部门 / 本人数据 / 自定义部门。
 */
export const DATA_SCOPE_OPTIONS = [
  { value: DataScope.ALL, label: '全部数据' },
  { value: DataScope.DEPT_AND_CHILDREN, label: '本部门及下级' },
  { value: DataScope.DEPT, label: '本部门' },
  { value: DataScope.SELF, label: '本人数据' },
  { value: DataScope.CUSTOM_DEPT, label: '自定义部门' },
] as const

/** 数据范围文案（列表列展示用） */
export function dataScopeLabel(dataScope: number | null | undefined): string {
  return DATA_SCOPE_OPTIONS.find((item) => item.value === dataScope)?.label ?? '-'
}

/** sys_config.value_type：1字符串 2数字 3布尔 4JSON，文案与线上列表「值类型」一致 */
export const ValueType = {
  TEXT: 1,
  NUMBER: 2,
  BOOLEAN: 3,
  JSON: 4,
} as const

export const VALUE_TYPE_OPTIONS = [
  { value: ValueType.TEXT, label: '文本' },
  { value: ValueType.NUMBER, label: '数字' },
  { value: ValueType.BOOLEAN, label: '布尔' },
  { value: ValueType.JSON, label: 'JSON' },
] as const

/** 值类型文案（列表列展示用） */
export function valueTypeLabel(valueType: number | null | undefined): string {
  return VALUE_TYPE_OPTIONS.find((item) => item.value === valueType)?.label ?? '-'
}

/** sys_menu.menu_type 的文案，与线上菜单管理列表一致 */
export const MENU_TYPE_OPTIONS = [
  { value: 1, label: '目录' },
  { value: 2, label: '菜单' },
  { value: 3, label: '按钮' },
  { value: 4, label: '接口' },
] as const

/** 菜单类型文案（列表列展示用） */
export function menuTypeLabel(menuType: number | null | undefined): string {
  return MENU_TYPE_OPTIONS.find((item) => item.value === menuType)?.label ?? '-'
}

/** 启用 / 停用下拉项，用户、部门、角色、配置的筛选与状态列共用 */
export const STATUS_OPTIONS = [
  { value: 1, label: '启用' },
  { value: 0, label: '停用' },
] as const

/** 状态文案 */
export function statusLabel(status: number | null | undefined): string {
  return STATUS_OPTIONS.find((item) => item.value === status)?.label ?? '-'
}
