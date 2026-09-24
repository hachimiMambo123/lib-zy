/**
 * 菜单相关码值，取值与 sys_menu 表一致（见 AGENTS.md 第 6 节状态字典），
 * 不要在页面里另写数字字面量。
 */

/** sys_menu.menu_type：1 目录 2 菜单 3 按钮 4 接口 */
export const MenuType = {
  DIRECTORY: 1,
  MENU: 2,
  BUTTON: 3,
  API: 4,
} as const

/** sys_menu.visible：1 可见 0 隐藏 */
export const MenuVisible = {
  VISIBLE: 1,
  HIDDEN: 0,
} as const

/** 通用启停状态：1 启用 0 停用 */
export const EnableStatus = {
  ENABLED: 1,
  DISABLED: 0,
} as const
