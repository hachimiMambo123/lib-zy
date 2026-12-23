<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { Bell, CircleCheck, Document, Finished, Warning } from '@element-plus/icons-vue'

import { getNotificationUnreadCount, markAllNotificationsRead, markNotificationRead, pageNotifications } from '@/api/notification'
import type { NotificationRow } from '@/types/notification'

const props = defineProps<{ modelValue: boolean }>()
const emit = defineEmits<{ 'update:modelValue': [value: boolean]; 'count-updated': [value: number] }>()
const router = useRouter()
const loading = ref(false)
const markingAll = ref(false)
const rows = ref<NotificationRow[]>([])
const pageNum = ref(1)
const pageSize = 10
const total = ref(0)
const unreadCount = ref(0)
const drawerVisible = computed({
  get: () => props.modelValue,
  set: (value: boolean) => emit('update:modelValue', value),
})

watch(() => props.modelValue, (visible) => {
  if (visible) void loadPage()
})

async function refreshCount(): Promise<void> {
  try {
    unreadCount.value = await getNotificationUnreadCount()
    emit('count-updated', unreadCount.value)
  } catch {
    // 轮询是辅助更新；保留上一次角标值，下一轮重试。
  }
}

async function loadPage(): Promise<void> {
  loading.value = true
  try {
    const result = await pageNotifications({ pageNum: pageNum.value, pageSize })
    rows.value = result.records
    total.value = result.total
    await refreshCount()
  } catch {
    // 请求层负责提示；保留当前页数据。
  } finally {
    loading.value = false
  }
}

async function markAllRead(): Promise<void> {
  if (!unreadCount.value) return
  markingAll.value = true
  try {
    await markAllNotificationsRead()
    await loadPage()
  } catch {
    // 请求层已提示，保留现有已读状态供用户重试。
  } finally {
    markingAll.value = false
  }
}

async function openNotification(item: NotificationRow): Promise<void> {
  if (!item.read) {
    try {
      await markNotificationRead(item.id)
      item.read = true
      await refreshCount()
    } catch {
      // 已读更新失败时停留在面板，允许用户重试。
      return
    }
  }
  drawerVisible.value = false
  if (item.eventType === 'ACCOUNT_CHECK') {
    await router.push('/system/users')
  } else if (item.eventType === 'APPROVAL_SUBMITTED' && item.taskId) {
    await router.push({ path: '/workflow/tasks', query: { taskId: String(item.taskId) } })
  } else if (item.documentId !== null) {
    await router.push({
      path: `/doc/document-detail/${item.documentId}`,
      query: item.eventType === 'APPROVAL_DECIDED' ? { tab: 'approval', versionId: String(item.versionId) } : {},
    })
  }
}

function iconFor(item: NotificationRow) {
  return item.eventType === 'ACCOUNT_CHECK' ? Warning
    : item.eventType === 'DOCUMENT_PUBLISHED' ? Document
    : item.eventType === 'APPROVAL_DECIDED' ? CircleCheck : Bell
}

function formatTime(value: string): string {
  return value ? value.replace('T', ' ').slice(0, 16) : '-'
}

defineExpose({ refreshCount })
</script>

<template>
  <el-drawer v-model="drawerVisible" title="站内通知" direction="rtl" size="460px">
    <div class="notification-toolbar">
      <span>共 {{ total }} 条 · 未读 {{ unreadCount }} 条</span>
      <el-button link type="primary" :disabled="unreadCount === 0" :loading="markingAll" @click="markAllRead">
        全部标为已读
      </el-button>
    </div>
    <div v-loading="loading" class="notification-list">
      <button
        v-for="item in rows"
        :key="item.id"
        class="notification-item"
        :class="{ 'notification-item--unread': !item.read }"
        type="button"
        @click="openNotification(item)"
      >
        <span class="notification-item__icon"><el-icon><component :is="iconFor(item)" /></el-icon></span>
        <span class="notification-item__body">
          <strong>{{ item.title }}</strong>
          <span>{{ item.content }}</span>
          <small>{{ formatTime(item.createdAt) }}</small>
        </span>
        <el-icon v-if="item.read" class="notification-item__read"><Finished /></el-icon>
        <i v-else class="notification-item__dot" aria-label="未读"></i>
      </button>
      <el-empty v-if="!loading && rows.length === 0" description="暂无通知" />
    </div>
    <div v-if="total > pageSize" class="notification-pagination">
      <el-pagination
        v-model:current-page="pageNum"
        :page-size="pageSize"
        :total="total"
        layout="prev, pager, next"
        @current-change="loadPage"
      />
    </div>
  </el-drawer>
</template>

<style scoped>
.notification-toolbar { display: flex; align-items: center; justify-content: space-between; margin-bottom: 14px; color: var(--ink-500); font-size: 12px; }
.notification-list { min-height: 180px; }
.notification-item { display: flex; width: 100%; gap: 12px; align-items: flex-start; padding: 14px 10px; color: var(--ink-800); text-align: left; cursor: pointer; background: transparent; border: 0; border-bottom: 1px solid var(--line); }
.notification-item:hover { background: var(--paper-100); }
.notification-item--unread { background: rgb(226 235 226 / 45%); }
.notification-item__icon { display: flex; width: 30px; height: 30px; flex: 0 0 auto; align-items: center; justify-content: center; color: var(--accent-600); background: var(--accent-100); border-radius: 9px; }
.notification-item__body { display: flex; flex: 1; min-width: 0; flex-direction: column; gap: 5px; }
.notification-item__body strong { font-size: 13px; line-height: 1.5; }
.notification-item__body span { color: var(--ink-500); font-size: 12px; line-height: 1.6; white-space: pre-line; overflow-wrap: anywhere; }
.notification-item__body small { color: var(--ink-400); font-size: 11px; }
.notification-item__read { margin-top: 7px; color: var(--ink-300); }
.notification-item__dot { width: 7px; height: 7px; flex: 0 0 auto; margin: 11px 4px 0 0; background: var(--accent-600); border-radius: 50%; }
.notification-pagination { display: flex; justify-content: center; margin-top: 14px; }
</style>
