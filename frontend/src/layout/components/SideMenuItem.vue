<script setup lang="ts">
import { computed } from 'vue'

import { MenuType } from '@/constants/menu'
import type { MenuTreeItem } from '@/types/menu'

/**
 * 菜单项（递归渲染）。
 *
 * icon 取 sys_menu.icon，按名称匹配全局注册的 Element Plus 图标；
 * 名称对不上时不渲染图标，不影响菜单本身。
 */
defineOptions({ name: 'SideMenuItem' })

const props = defineProps<{ menu: MenuTreeItem }>()

const hasChildren = computed(
  () => props.menu.menuType === MenuType.DIRECTORY && (props.menu.children?.length ?? 0) > 0,
)
</script>

<template>
  <el-sub-menu v-if="hasChildren" :index="String(menu.id)">
    <template #title>
      <el-icon v-if="menu.icon"><component :is="menu.icon" /></el-icon>
      <span>{{ menu.menuName }}</span>
    </template>
    <SideMenuItem v-for="child in menu.children" :key="child.id" :menu="child" />
  </el-sub-menu>

  <el-menu-item v-else-if="menu.path" :index="menu.path">
    <el-icon v-if="menu.icon"><component :is="menu.icon" /></el-icon>
    <template #title>{{ menu.menuName }}</template>
  </el-menu-item>
</template>
