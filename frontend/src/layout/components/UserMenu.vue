<script setup lang="ts">
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowDown, User } from '@element-plus/icons-vue'

import { useSession } from '@/composables/useSession'
import { useUserStore } from '@/stores/user'

/**
 * 右上角用户区：显示当前登录人姓名，展开后是「个人中心」与「退出登录」。
 *
 * 与线上系统一致：两个入口放在用户头像菜单里（个人中心不进左侧菜单）。
 * 退出登录不做二次确认——线上点一下直接回登录页。
 */
const router = useRouter()
const userStore = useUserStore()
const { logout } = useSession()

const displayName = computed(() => userStore.displayName)

async function handleCommand(command: string): Promise<void> {
  if (command === 'profile') {
    await router.push('/profile')
    return
  }
  if (command === 'logout') {
    await logout()
  }
}
</script>

<template>
  <el-dropdown trigger="click" @command="handleCommand">
    <span class="user-menu__trigger">
      <el-icon><User /></el-icon>
      <span class="user-menu__name">{{ displayName }}</span>
      <el-icon class="user-menu__arrow"><ArrowDown /></el-icon>
    </span>
    <template #dropdown>
      <el-dropdown-menu>
        <el-dropdown-item command="profile">个人中心</el-dropdown-item>
        <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
      </el-dropdown-menu>
    </template>
  </el-dropdown>
</template>

<style scoped>
.user-menu__trigger {
  display: flex;
  align-items: center;
  gap: 6px;
  height: 40px;
  padding: 0 8px;
  font-size: 14px;
  color: var(--el-text-color-primary);
  cursor: pointer;
}

.user-menu__name {
  max-width: 140px;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}

.user-menu__arrow {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
</style>
