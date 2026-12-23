import type { PageResult } from '@/types/api'
import type { NotificationQuery, NotificationRow } from '@/types/notification'
import { get, put } from '@/api/request'

export function pageNotifications(query: NotificationQuery): Promise<PageResult<NotificationRow>> {
  return get<PageResult<NotificationRow>>('/notifications', { ...query })
}

export function getNotificationUnreadCount(): Promise<number> {
  return get<number>('/notifications/unread-count', undefined, { silent: true })
}

export function markNotificationRead(id: number): Promise<void> {
  return put<void>(`/notifications/${id}/read`)
}

export function markAllNotificationsRead(): Promise<void> {
  return put<void>('/notifications/read-all')
}
