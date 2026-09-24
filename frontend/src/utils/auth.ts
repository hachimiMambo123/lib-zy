/**
 * 登录令牌的本地存取。
 *
 * 用 localStorage 而不是 sessionStorage：会话要在多标签页之间共享、刷新不丢失。
 * 令牌失效由后端会话（Redis）判定，前端只负责携带。
 */
const TOKEN_KEY = 'doc_center_token'

export function getToken(): string | null {
  return localStorage.getItem(TOKEN_KEY)
}

export function setToken(token: string): void {
  localStorage.setItem(TOKEN_KEY, token)
}

export function clearToken(): void {
  localStorage.removeItem(TOKEN_KEY)
}
