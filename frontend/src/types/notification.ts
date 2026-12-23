export interface NotificationQuery {
  pageNum: number
  pageSize: number
  unreadOnly?: boolean
}

export interface NotificationRow {
  id: number
  eventType: 'APPROVAL_SUBMITTED' | 'APPROVAL_DECIDED' | 'DOCUMENT_PUBLISHED' | 'ACCOUNT_CHECK' | string
  title: string
  content: string
  documentId: number | null
  versionId: number | null
  taskId: number | null
  read: boolean
  createdAt: string
}
