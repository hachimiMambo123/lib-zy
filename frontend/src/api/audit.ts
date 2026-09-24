import type { PageResult } from '@/types/api'
import type {
  DocAccessLogQuery,
  DocAccessLogRow,
  DocChangeLogQuery,
  DocChangeLogRow,
  LoginLogQuery,
  LoginLogRow,
  OperLogQuery,
  OperLogRow,
} from '@/types/audit'
import { get } from '@/api/request'

/**
 * 日志审计接口（模块八，需求 M08-001 ~ M08-006）。
 *
 * 四类日志都只有查询：权限标识与线上「日志审计」菜单一致，分别是
 * `log:login:view`、`log:oper:view`、`log:docAccess:view`、`log:docChange:view`。
 * 日志由各业务模块在动作发生时写入，这里只读。
 */

/** 登录日志分页（登录账号、客户端IP、登录结果、时间范围） */
export function pageLoginLogs(query: LoginLogQuery): Promise<PageResult<LoginLogRow>> {
  return get<PageResult<LoginLogRow>>('/log/login-logs', { ...query })
}

/** 操作日志分页（模块、业务类型、业务ID、操作人、操作结果、时间范围） */
export function pageOperLogs(query: OperLogQuery): Promise<PageResult<OperLogRow>> {
  return get<PageResult<OperLogRow>>('/log/oper-logs', { ...query })
}

/** 文档访问日志分页（关键字、文档编号、操作人、访问类型、访问结果、时间范围） */
export function pageDocAccessLogs(query: DocAccessLogQuery): Promise<PageResult<DocAccessLogRow>> {
  return get<PageResult<DocAccessLogRow>>('/log/doc-access-logs', { ...query })
}

/** 文档变更日志分页（文档编号、版本号、变更类型、操作人、时间范围） */
export function pageDocChangeLogs(query: DocChangeLogQuery): Promise<PageResult<DocChangeLogRow>> {
  return get<PageResult<DocChangeLogRow>>('/log/doc-change-logs', { ...query })
}
