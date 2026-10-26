<script setup lang="ts">
import { computed } from 'vue'
import { storeToRefs } from 'pinia'
import { useRoute } from 'vue-router'

import SideMenuItem from '@/layout/components/SideMenuItem.vue'
import { usePermissionStore } from '@/stores/permission'

const route = useRoute()
const permissionStore = usePermissionStore()
const { menuTree } = storeToRefs(permissionStore)

defineProps<{ collapsed: boolean }>()

const activeMenu = computed(() => route.path)
</script>

<template>
  <el-scrollbar class="side-menu">
    <el-menu
      v-if="menuTree.length"
      :default-active="activeMenu"
      :collapse="collapsed"
      :collapse-transition="false"
      :popper-offset="10"
      popper-class="side-menu__popup"
      router
    >
      <SideMenuItem v-for="menu in menuTree" :key="menu.id" :menu="menu" />
    </el-menu>
    <p v-else class="side-menu__empty">暂无可见菜单</p>
  </el-scrollbar>
</template>

<style scoped>
.side-menu {
  flex: 1;
  min-height: 0;
  padding: 2px 10px;
  --el-menu-bg-color: transparent;
  --el-menu-text-color: var(--ink-700);
  --el-menu-active-color: #fdf8ef;
  --el-menu-hover-bg-color: rgb(30 47 40 / 6%);
  --el-menu-base-level-padding: 13px;
  --el-menu-level-padding: 14px;
  --el-menu-item-height: 42px;
  --el-menu-sub-item-height: 40px;
}

.side-menu :deep(.el-menu) {
  border-right: none;
}

.side-menu :deep(.el-menu-item),
.side-menu :deep(.el-sub-menu__title) {
  position: relative;
  margin: 3px 0;
  font-size: 13.5px;
  font-weight: 500;
  letter-spacing: 0.01em;
  border-radius: 10px;
}

.side-menu :deep(.el-menu-item:hover),
.side-menu :deep(.el-sub-menu__title:hover) {
  color: var(--ink-950);
  background: rgb(30 47 40 / 5%);
}

.side-menu :deep(.el-menu-item.is-active) {
  color: #fdf8ef;
  background: var(--ink-900);
  box-shadow: 0 12px 20px -18px rgb(23 36 31 / 80%);
}

.side-menu :deep(.el-menu-item.is-active::before) {
  position: absolute;
  top: 50%;
  left: 0;
  width: 3px;
  height: 16px;
  content: '';
  background: var(--accent-500);
  border-radius: 0 3px 3px 0;
  transform: translateY(-50%);
}

.side-menu :deep(.el-menu-item .el-icon),
.side-menu :deep(.el-sub-menu__title .el-icon) {
  margin-right: 10px;
  font-size: 16px;
  color: var(--ink-400);
}

.side-menu :deep(.el-menu-item.is-active .el-icon) {
  color: var(--accent-200);
}

.side-menu :deep(.el-sub-menu.is-active > .el-sub-menu__title) {
  color: var(--ink-950);
}

.side-menu :deep(.el-menu--collapse) {
  width: 56px;
}

.side-menu :deep(.el-menu--collapse .el-sub-menu__title),
.side-menu :deep(.el-menu--collapse .el-menu-item) {
  justify-content: center;
  padding-right: 0;
  padding-left: 0;
}

.side-menu :deep(.el-menu--collapse .el-icon) {
  margin-right: 0;
}

.side-menu__empty {
  margin: 24px 0 0;
  font-size: 12px;
  color: var(--ink-400);
  text-align: center;
}
</style>

<style>
.el-popper.side-menu__popup {
  padding: 0;
  background: var(--paper-50);
  border: 1px solid var(--line);
  border-radius: 12px;
  box-shadow: var(--shadow-md);
}

.side-menu__popup .el-menu--popup-container {
  padding: 0;
}

.side-menu__popup .el-menu--popup {
  min-width: 160px;
  padding: 6px;
  background-color: var(--paper-50);
}

.side-menu__popup .el-menu-item {
  height: 38px;
  margin: 2px 0;
  padding: 0 12px;
  font-size: 13.5px;
  line-height: 38px;
  color: var(--ink-700);
  border-radius: 7px;
}

.side-menu__popup .el-menu-item:hover {
  color: var(--accent-700);
  background: var(--accent-100);
}

.side-menu__popup .el-menu-item.is-active {
  font-weight: 500;
  color: var(--accent-700);
  background: var(--accent-100);
}
</style>
