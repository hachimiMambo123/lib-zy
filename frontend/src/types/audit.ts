/**
 * 日志审计（模块八）相关的接口类型，与后端 VO / DTO 一一对应。
 *
 * 四类日志都是只读列表：登录日志、操作日志、文档访问日志、文档变更日志。
 */

/** 登录日志一行（后端 LoginLogVo） */
export interface LoginLogRow {
  id: number
  /** 用户ID（登录失败且账号不存在时为空） */
  userId: number | null
  username: string
  /** 1成功 0失败 */
  loginResult: number
  failReason: string | null
  ip: string | null
  /** 客户端（浏览器 / 操作系统），服务端从 User-Agent 解析 */
  clientText: string | null
  userAgent: string | null
  createdAt: string | null
}

/** 操作日志一行（后端 OperLogVo；不含请求 URI 与请求方法） */
export interface OperLogRow {
  id: number
  /** 模块码值：AUTH / SYSTEM / DOCUMENT / FILE / WORKFLOW */
  moduleName: string
  /** 业务类型码值，如 DOCUMENT_INSERT、VERSION_UPLOAD */
  bizType: string
  bizId: number | null
  operatorUserId: number | null
  operatorName: string | null
  /** 1成功 0失败 */
  operationResult: number
  errorMsg: string | null
  ip: string | null
  createdAt: string | null
}

/** 文档访问日志一行（后端 DocAccessLogVo） */
export interface DocAccessLogRow {
  id: number
  documentId: number
  docNo: string | null
  docName: string | null
  versionId: number | null
  versionNo: string | null
  /** 1查看详情 2在线预览 3下载原件 4下载受控件 5查看历史版本 */
  accessType: number
  operatorUserId: number | null
  operatorName: string | null
  ip: string | null
  /** 1成功 0失败 */
  resultStatus: number
  failReason: string | null
  createdAt: string | null
}

/** 文档变更日志一行（后端 DocChangeLogVo） */
export interface DocChangeLogRow {
  id: number
  documentId: number
  docNo: string | null
  docName: string | null
  versionId: number | null
  versionNo: string | null
  /** CREATE_DOC、UPDATE_META、UPLOAD_VERSION、PUBLISH… */
  changeType: string
  changeSummary: string | null
  beforeJson: string | null
  afterJson: string | null
  operatorUserId: number | null
  operatorName: string | null
  createdAt: string | null
}

/** 四类日志共用的时间范围（按日期收，服务端补时分秒） */
export interface LogDateRange {
  beginDate?: string
  endDate?: string
}

/** 登录日志查询条件 */
export interface LoginLogQuery extends LogDateRange {
  pageNum: number
  pageSize: number
  username?: string
  ip?: string
  loginResult?: number | null
}

/** 操作日志查询条件 */
export interface OperLogQuery extends LogDateRange {
  pageNum: number
  pageSize: number
  moduleName?: string
  bizType?: string
  bizId?: number | null
  operatorName?: string
  operationResult?: number | null
}

/** 文档访问日志查询条件 */
export interface DocAccessLogQuery extends LogDateRange {
  pageNum: number
  pageSize: number
  keyword?: string
  docNo?: string
  operatorName?: string
  accessType?: number | null
  resultStatus?: number | null
}

/** 文档变更日志查询条件 */
export interface DocChangeLogQuery extends LogDateRange {
  pageNum: number
  pageSize: number
  docNo?: string
  versionNo?: string
  changeType?: string
  operatorName?: string
}
