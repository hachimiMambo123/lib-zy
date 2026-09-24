/**
 * 文档本体（台账、文档详情、版本、扩展字段值、文档级日志与权限规则）的类型定义，
 * 与后端 VO / DTO 一一对应；分类 / 扩展字段定义 / 标签 / 版本规则 / 权限规则这些**配置类**类型在 `document-config.ts`。
 */
import type { PermissionRule, Tag } from './document-config'

/** 文档台账列表行 */
export interface DocumentRow {
  id: number
  docNo: string
  docName: string
  drawingNo: string | null
  parentDocumentId: number | null
  parentDocName: string | null
  childCount: number | null
  categoryId: number
  categoryName: string | null
  deptId: number | null
  deptName: string | null
  ownerUserId: number | null
  ownerName: string | null
  /** 1公开 2继承分类 3自定义 */
  accessPolicy: number
  /** 1普通 2内部 3受限 4机密 */
  confidentialityLevel: number
  /** 1非受控 2受控 */
  controlLevel: number
  /** 1草稿 2待审核 3已发布 4已作废 5已归档 */
  status: number
  latestVersionNo: string | null
  createdAt: string | null
  updatedAt: string | null
  /** 扩展字段值汇总（"字段名: 值"） */
  extValues: string[] | null
}

/** 文档详情（摘要 + 概览 + 标签） */
export interface DocumentDetail {
  id: number
  docNo: string
  docName: string
  drawingNo: string | null
  categoryId: number
  categoryName: string | null
  deptId: number | null
  deptName: string | null
  ownerUserId: number | null
  ownerName: string | null
  parentDocumentId: number | null
  parentDocName: string | null
  childCount: number | null
  accessPolicy: number
  confidentialityLevel: number
  controlLevel: number
  status: number
  versionRuleId: number | null
  versionRuleName: string | null
  /** 1内部文件 2外来文件 */
  sourceType: number
  keywords: string | null
  description: string | null
  latestVersionNo: string | null
  currentVersionId: number | null
  currentFileName: string | null
  currentFileId: number | null
  currentFileUploadStatus: number | null
  tags: Tag[] | null
  effectiveDate: string | null
  expiryDate: string | null
  createdAt: string | null
  updatedAt: string | null
}

/** 新增 / 编辑文档的请求体 */
export interface DocumentPayload {
  docNo: string
  docName: string
  drawingNo?: string | null
  categoryId: number
  deptId?: number | null
  ownerUserId?: number | null
  versionRuleId?: number | null
  tagIds?: number[]
  parentDocumentId?: number | null
  accessPolicy?: number | null
  confidentialityLevel?: number | null
  controlLevel?: number | null
  sourceType?: number | null
  keywords?: string | null
  description?: string | null
  effectiveDate?: string | null
  expiryDate?: string | null
}

/** 台账查询条件 */
export interface DocumentQuery {
  pageNum: number
  pageSize: number
  categoryIds?: number[]
  docNo?: string
  docName?: string
  drawingNo?: string
  ownerUserId?: number | null
  deptId?: number | null
  status?: number | null
  extFilters?: Array<{ fieldCode: string; value: string }>
}

/** 当前用户对该文档可用的动作 */
export interface DocumentAccess {
  canView: boolean
  canPreview: boolean
  canDownload: boolean
  canUploadVersion: boolean
  canEditMeta: boolean
  canPublish: boolean
  canApprove: boolean
  canVoid: boolean
  canDelete: boolean
}

/** 文档版本 */
export interface DocumentVersion {
  id: number
  versionNo: string
  versionSeq: number
  /** 1初版 2修订版 3回滚生成版 */
  versionType: number
  /** 1草稿 2待审核 3已发布 4已驳回 5已作废 */
  status: number
  changeSummary: string | null
  isCurrent: number
  fileId: number | null
  fileName: string | null
  fileSize: number | null
  /** 0待上传 1上传中 2上传成功 3上传失败 */
  fileUploadStatus: number
  fileUploadError: string | null
  publishTime: string | null
  createdAt: string | null
  createdByName: string | null
}

/** 文档的扩展字段与值 */
export interface DocumentExtValue {
  fieldId: number
  fieldCode: string
  fieldName: string
  /** 1文本 2数字 3日期 4下拉 5布尔 */
  fieldType: number
  isRequired: number
  isSearchable: number
  options: string[] | null
  ownerCategoryId: number
  ownerCategoryName: string
  inherited: boolean
  value: string | null
}

/** 变更日志 */
export interface ChangeLog {
  id: number
  documentId: number
  versionId: number | null
  changeType: string
  beforeJson: string | null
  afterJson: string | null
  changeSummary: string | null
  operatorUserId: number
  operatorName: string | null
  createdAt: string
}

/** 访问日志 */
export interface AccessLog {
  id: number
  documentId: number
  versionId: number | null
  /** 1查看详情 2在线预览 3下载原件 4下载受控件 5查看历史版本 */
  accessType: number
  operatorUserId: number
  operatorName: string | null
  ip: string | null
  resultStatus: number
  failReason: string | null
  createdAt: string
}

/** 详情页用的权限规则（复用模块六的结构） */
export type DocumentPermissionRule = PermissionRule
