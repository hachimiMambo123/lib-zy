import { fileURLToPath, URL } from 'node:url'

import vue from '@vitejs/plugin-vue'
import { defineConfig, loadEnv } from 'vite'

/**
 * 开发期由 Vite 代理转发 /api 与 /open/api 到后端，前端侧因此不跨域，
 * 后端也就不需要配 CORS。生产由 Nginx 同源转发（见 docs/部署说明.md）。
 */
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  const proxyTarget = env.VITE_PROXY_TARGET || 'http://127.0.0.1:8080'

  return {
    plugins: [vue()],
    resolve: {
      alias: {
        '@': fileURLToPath(new URL('./src', import.meta.url)),
      },
    },
    server: {
      port: 5173,
      strictPort: true,
      proxy: {
        '/api': { target: proxyTarget, changeOrigin: true },
        '/open/api': { target: proxyTarget, changeOrigin: true },
      },
    },
    build: {
      outDir: 'dist',
      sourcemap: false,
      // Element Plus 全量引入后单包偏大，调高告警阈值避免每次构建都刷警告
      chunkSizeWarningLimit: 1500,
    },
  }
})
