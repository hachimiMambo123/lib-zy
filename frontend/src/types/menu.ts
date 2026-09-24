/**
 * 菜单树节点，字段与 sys_menu 表列对齐。
 *
 * 后端按登录用户的角色与数据范围返回可见菜单；menuType 为按钮（3）、接口（4）的节点
 * 不会出现在导航里，但会带 permissionCode 供按钮级控制使用。
 */
export interface MenuTreeItem {
  id: number
  parentId: number
  menuName: string
  /** 1 目录 2 菜单 3 按钮 4 接口 */
  menuType: number
  path?: string | null
  /** 前端组件路径，如 system/user/index */
  component?: string | null
  /** 权限标识，与 sys_menu.permission_code 对齐 */
  permissionCode?: string | null
  icon?: string | null
  sortNo: number
  /** 1 可见 0 隐藏 */
  visible: number
  /** 1 启用 0 停用 */
  status: number
  children?: MenuTreeItem[]
}
