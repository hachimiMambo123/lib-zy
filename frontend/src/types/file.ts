/**
 * 文件服务的类型定义，与后端 FileObjectVo / DocFileVo / FileUrlVo / UploadPolicyVo 一一对应。
 */

/** 版本内文件角色：MAIN 原始文件，PREVIEW 预览件 */
export const FileRole = {
  MAIN: 'MAIN',
  PREVIEW: 'PREVIEW',
} as const

/** 文件对象（需求 M09-001 要求的原始文件名、大小、类型、摘要） */
export interface FileObject {
  /** 文件ID，即需求里的「文件编号」 */
  id: number
  /** 用户上传时的原始文件名 */
  originalFileName: string
  /** 系统存储文件名，UUID+小写扩展名 */
  storedFileName: string
  /** 文件后缀名，小写，不带点 */
  fileExt: string
  /** 文件MIME类型 */
  contentType: string | null
  /** 文件大小，单位字节 */
  fileSize: number
  /** 文件MD5摘要 */
  fileMd5: string | null
  /** 文件SHA256摘要 */
  fileSha256: string | null
  /** 上传状态：1成功 0失败 */
  uploadStatus: number
  /** 能否在线预览 */
  previewable: boolean
  /** 上传时间 */
  createdAt: string | null
}

/** 文件 + 所属文档版本（同一版本最多两条：原始文件与预览件） */
export interface DocFile {
  fileId: number
  /** MAIN 原始文件，PREVIEW 预览件 */
  fileRole: string
  originalFileName: string
  storedFileName: string
  fileExt: string
  contentType: string | null
  fileSize: number
  fileMd5: string | null
  fileSha256: string | null
  uploadStatus: number
  fileCreatedAt: string | null
  previewable: boolean
  documentId: number
  docNo: string | null
  docName: string | null
  /** 受控级别：1非受控 2受控 */
  controlLevel: number | null
  versionId: number
  versionNo: string
  versionSeq: number
  /** 版本类型：1初版 2修订版 3回滚生成版 */
  versionType: number
  /** 版本状态：1草稿 2待审核 3已发布 4已驳回 5已作废 */
  versionStatus: number
  /** 是否当前版本 */
  currentVersion: boolean
  /** 版本文件上传状态：0待上传 1上传中 2上传成功 3上传失败 */
  fileUploadStatus: number
  fileUploadError: string | null
}

/** 预览 / 下载链接（预签名 URL，短有效期） */
export interface FileUrl {
  fileId: number
  originalFileName: string
  fileSize: number
  contentType: string | null
  previewable: boolean
  /** 预签名访问地址 */
  url: string
  /** 链接失效时间 */
  expiresAt: string
}

/** 上传约束：允许的后缀与单文件大小上限 */
export interface UploadPolicy {
  maxUploadSizeMb: number
  allowedFileExt: string[]
}

/** Upload-time recognition suggestions; all fields remain user-editable. */
export interface ContentRecognition {
  fileId: number
  docName: string | null
  docNo: string | null
  effectiveDate: string | null
  suggestedCategoryId: number | null
  suggestedCategoryName: string | null
  message: string
}

/** 文件查询条件：按文档或按版本，至少给一个 */
export interface FileQuery {
  documentId?: number
  versionId?: number
}
