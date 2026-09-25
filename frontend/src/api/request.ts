import axios, { type AxiosError, type AxiosRequestConfig, type AxiosResponse } from 'axios'
import { ElMessage } from 'element-plus'

import type { ApiResponse } from '@/types/api'
import { clearToken, getToken } from '@/utils/auth'

/** 业务成功码，与后端 ResultCode.SUCCESS 一致 */
const SUCCESS_CODE = 200

/** 后端响应码与 HTTP 状态一致（见 GlobalExceptionHandler），这两类单独处理 */
const UNAUTHORIZED_STATUS = 401
const FORBIDDEN_STATUS = 403

/** 上传超时（毫秒）：大文件走慢速网络时需要比常规请求更宽裕 */
const UPLOAD_TIMEOUT_MS = 10 * 60 * 1000

/**
 * 单次请求的附加选项。
 *
 * `silent`：失败时不弹全局提示，由调用方自行降级。用在**页面自动发起的辅助数据**上——
 * 例如文档详情页各页签的数据，没有对应权限时那一块显示空态就够了，弹一串
 * 「没有该操作的权限」反而让人以为整页坏了（2026-09-24 实测：受限账号打开详情页弹 4 条）。
 * 用户主动点出来的请求不要用它：那种场景下提示正是他要的信息。
 * 401 不受它影响，照旧清登录态并回登录页——会话没了不是"可以降级"的情况。
 */
export interface RequestOptions {
  silent?: boolean
}

/**
 * 本次"会话失效"是否已经处理过。
 *
 * 令牌失效时页面上的请求会**成批** 401：路由守卫的 `loadSession` 并行拉用户信息与菜单，
 * 文档详情页一进来就是 7 个请求，逐条各弹一次会连出几条一模一样的「登录状态已过期」。
 * 因此按"一次失效只处理一次"来做：第一条负责提示与跳转，同一批里的其余各条静默失败
 * （它们本来也要各自 reject 给调用方）。**有请求成功即认为登录态恢复正常**，下次失效重新提示。
 */
let sessionExpiredHandled = false

const service = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL,
  timeout: 30_000,
})

service.interceptors.request.use((config) => {
  const token = getToken()
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

service.interceptors.response.use(
  (response: AxiosResponse<ApiResponse<unknown>>) => {
    // 有请求成功说明登录态是好的：把"已提示过会话失效"的标记复位，下次失效重新提示
    sessionExpiredHandled = false
    return response
  },
  (error: AxiosError<ApiResponse<unknown>>) => {
    const status = error.response?.status
    const backendMessage = error.response?.data?.message
    // 自定义选项跟着 axios 的 config 一路走到这里（axios 会原样保留未知字段）
    const silent = (error.config as RequestOptions | undefined)?.silent === true

    if (status === UNAUTHORIZED_STATUS) {
      const message = backendMessage || '登录状态已失效，请重新登录'
      if (!sessionExpiredHandled) {
        sessionExpiredHandled = true
        ElMessage.error(message)
        redirectToLogin()
      }
      return Promise.reject(new Error(message))
    }

    if (status === FORBIDDEN_STATUS) {
      const message = backendMessage || '没有该操作的权限'
      if (!silent) {
        ElMessage.error(message)
      }
      return Promise.reject(new Error(message))
    }

    const message =
      backendMessage || (error.response ? '请求失败，请稍后重试' : '无法连接后端服务，请确认服务已启动')
    if (!silent) {
      ElMessage.error(message)
    }
    return Promise.reject(new Error(message))
  },
)

/**
 * 统一请求入口：拆掉响应体外壳，成功直接返回 data，失败抛错并提示（silent 时只抛错不提示）。
 *
 * 401 会清理本地令牌并整页跳登录页——整页跳转会重置内存里的状态与已注册的动态路由，
 * 避免残留上一个账号的权限。
 */
export async function request<T>(config: AxiosRequestConfig & RequestOptions): Promise<T> {
  const response = await service.request<ApiResponse<T>>(config)
  const body = response.data
  if (body.code !== SUCCESS_CODE) {
    const message = body.message || '请求失败'
    if (!config.silent) {
      ElMessage.error(message)
    }
    throw new Error(message)
  }
  return body.data
}

export function get<T>(
  url: string,
  params?: Record<string, unknown>,
  options?: RequestOptions,
): Promise<T> {
  return request<T>({ url, method: 'get', params, ...options })
}

export function post<T>(
  url: string,
  data?: unknown,
  options?: RequestOptions,
): Promise<T> {
  return request<T>({ url, method: 'post', data, ...options })
}

export function put<T>(
  url: string,
  data?: unknown,
  options?: RequestOptions,
): Promise<T> {
  return request<T>({ url, method: 'put', data, ...options })
}

export function del<T>(
  url: string,
  params?: Record<string, unknown>,
  options?: RequestOptions,
): Promise<T> {
  return request<T>({ url, method: 'delete', params, ...options })
}

/**
 * 文件上传专用入口：与 request 共用鉴权与错误处理，额外支持上传进度。
 *
 * 上传单独放宽超时（默认 30 秒对几十上百 MB 的文件不够）：大文件走慢速网络时，
 * 卡在超时上失败比慢一点更让人难受。
 */
export function upload<T>(url: string, data: FormData, onProgress?: (percent: number) => void): Promise<T> {
  return request<T>({
    url,
    method: 'post',
    data,
    timeout: UPLOAD_TIMEOUT_MS,
    onUploadProgress: (event) => {
      if (!onProgress) {
        return
      }
      const total = event.total ?? 0
      if (total > 0) {
        onProgress(Math.min(100, Math.round((event.loaded / total) * 100)))
      }
    },
  })
}

function redirectToLogin(): void {
  clearToken()
  const { pathname, search, hash } = window.location
  if (pathname === '/login') {
    return
  }
  const redirect = encodeURIComponent(`${pathname}${search}${hash}`)
  window.location.href = `/login?redirect=${redirect}`
}
