export {}

declare module 'vue-router' {
  interface RouteMeta {
    /** 页面标题，顶部多标签与菜单显示用 */
    title?: string
    /** 菜单图标名（Element Plus 图标名，与 sys_menu.icon 一致） */
    icon?: string
    /** 权限标识，与 sys_menu.permission_code 对齐 */
    permissionCode?: string
    /** 是否需要登录，缺省视为需要 */
    requiresAuth?: boolean
    /** 不进入顶部多标签（登录页、404 等） */
    hideInTabs?: boolean
  }
}
