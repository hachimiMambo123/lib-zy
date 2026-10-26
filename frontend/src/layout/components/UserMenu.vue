<script setup lang="ts">
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowDown, SwitchButton, User } from '@element-plus/icons-vue'

import { useSession } from '@/composables/useSession'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const userStore = useUserStore()
const { logout } = useSession()

const displayName = computed(() => userStore.displayName)
const initial = computed(() => displayName.value.slice(0, 1) || '用')
const roleText = computed(() => {
  if (userStore.userInfo?.admin) {
    return '系统管理员'
  }
  return '文档协作者'
})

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
      <span class="user-menu__avatar">{{ initial }}</span>
      <span class="user-menu__info">
        <span class="user-menu__name">{{ displayName }}</span>
        <span class="user-menu__role">{{ roleText }}</span>
      </span>
      <el-icon class="user-menu__arrow"><ArrowDown /></el-icon>
    </span>
    <template #dropdown>
      <el-dropdown-menu>
        <el-dropdown-item command="profile">
          <el-icon><User /></el-icon>
          个人中心
        </el-dropdown-item>
        <el-dropdown-item command="logout" divided>
          <el-icon><SwitchButton /></el-icon>
          退出登录
        </el-dropdown-item>
      </el-dropdown-menu>
    </template>
  </el-dropdown>
</template>

<style scoped>
.user-menu__trigger {
  display: flex;
  gap: 10px;
  align-items: center;
  height: 46px;
  padding: 4px 8px 4px 4px;
  cursor: pointer;
  border-radius: 12px;
  transition: background-color 0.16s ease;
}

.user-menu__trigger:hover {
  background: rgb(30 47 40 / 5%);
}

.user-menu__avatar {
  display: flex;
  flex: 0 0 auto;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  font-family: var(--font-display);
  font-size: 15px;
  font-weight: 700;
  color: #fdf8ef;
  background: linear-gradient(145deg, var(--pine-600), var(--ink-900));
  border-radius: 10px;
  box-shadow: inset 0 0 0 1px rgb(255 255 255 / 10%);
}

.user-menu__info {
  display: flex;
  flex-direction: column;
  min-width: 0;
  line-height: 1.25;
}

.user-menu__name {
  max-width: 120px;
  overflow: hidden;
  font-size: 13px;
  font-weight: 600;
  color: var(--ink-900);
  white-space: nowrap;
  text-overflow: ellipsis;
}

.user-menu__role {
  font-size: 10px;
  color: var(--ink-400);
  letter-spacing: 0.04em;
}

.user-menu__arrow {
  font-size: 11px;
  color: var(--ink-400);
}

.el-dropdown-menu__item .el-icon {
  margin-right: 8px;
  font-size: 14px;
}
</style>
