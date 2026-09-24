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
  (response: AxiosResponse<ApiResponse<unknown>>) => response,
  (error: AxiosError<ApiResponse<unknown>>) => {
    const status = error.response?.status
    const backendMessage = error.response?.data?.message

    if (status === UNAUTHORIZED_STATUS) {
      const message = backendMessage || '登录状态已失效，请重新登录'
      ElMessage.error(message)
      redirectToLogin()
      return Promise.reject(new Error(message))
    }

    if (status === FORBIDDEN_STATUS) {
      const message = backendMessage || '没有该操作的权限'
      ElMessage.error(message)
      return Promise.reject(new Error(message))
    }

    const message =
      backendMessage || (error.response ? '请求失败，请稍后重试' : '无法连接后端服务，请确认服务已启动')
    ElMessage.error(message)
    return Promise.reject(new Error(message))
  },
)

/**
 * 统一请求入口：拆掉响应体外壳，成功直接返回 data，失败抛错并提示。
 *
 * 401 会清理本地令牌并整页跳登录页——整页跳转会重置内存里的状态与已注册的动态路由，
 * 避免残留上一个账号的权限。
 */
export async function request<T>(config: AxiosRequestConfig): Promise<T> {
  const response = await service.request<ApiResponse<T>>(config)
  const body = response.data
  if (body.code !== SUCCESS_CODE) {
    const message = body.message || '请求失败'
    ElMessage.error(message)
    throw new Error(message)
  }
  return body.data
}

export function get<T>(url: string, params?: Record<string, unknown>): Promise<T> {
  return request<T>({ url, method: 'get', params })
}

export function post<T>(url: string, data?: unknown): Promise<T> {
  return request<T>({ url, method: 'post', data })
}

export function put<T>(url: string, data?: unknown): Promise<T> {
  return request<T>({ url, method: 'put', data })
}

export function del<T>(url: string, params?: Record<string, unknown>): Promise<T> {
  return request<T>({ url, method: 'delete', params })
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
