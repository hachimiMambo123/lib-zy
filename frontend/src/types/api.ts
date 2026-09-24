/** 后端统一响应体 { code, message, data } */
export interface ApiResponse<T = unknown> {
  code: number
  message: string
  data: T
}

/** 后端统一分页结果 { records, total, pageNum, pageSize } */
export interface PageResult<T = unknown> {
  records: T[]
  total: number
  pageNum: number
  pageSize: number
}
