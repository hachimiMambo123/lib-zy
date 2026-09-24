import type { Directive } from 'vue'

import { useUserStore } from '@/stores/user'

/**
 * 按钮级权限控制：{@code v-permission="'system:user:add'"}。
 *
 * 只负责"看不见"，不做拦截——真正的权限校验在服务端（AGENTS.md 第 7 节），
 * 前端隐藏只是体验，绕过前端直接调接口同样会被后端挡下。
 */
export const permissionDirective: Directive<HTMLElement, string> = {
  mounted(el, binding) {
    const userStore = useUserStore()
    if (!userStore.hasPermission(binding.value)) {
      el.parentNode?.removeChild(el)
    }
  },
}
