/// <reference types="vite/client" />

/**
 * Vite 构建环境变量声明（模块九 · 前端工程）。
 *
 * 开发模式在 .env.development 里把 VITE_API_BASE_URL 指向本地后端 8080（走 Vite 代理，
 * 代理目标由 VITE_PROXY_TARGET 决定）；生产模式构建时同名的 .env.production 取代之，
 * 指向 Nginx 的 /api 转发路径。VITE_APP_TITLE 是登录页与浏览器标签页的标题文案。
 * 这三个键之外不新增环境变量，避免构建产物与环境文件之间出现隐式耦合。
 */
interface ImportMetaEnv {
  /** 页面标题：登录页文案与 document.title */
  readonly VITE_APP_TITLE: string
  /** 接口基地址：axios 实例的 baseURL */
  readonly VITE_API_BASE_URL: string
  /** 开发代理目标（仅 vite dev server 使用，生产构建不读取） */
  readonly VITE_PROXY_TARGET?: string
}

interface ImportMeta {
  readonly env: ImportMetaEnv
}
