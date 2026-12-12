import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  plugins: [vue()],
  server: {
    port: 3000,
    proxy: {
      // 开发时把 /api 请求代理到后端 8080 端口
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
        ws: true,
        // SSE 需要禁用代理缓冲，否则流式响应会被一次性缓冲后发送
        configure: (proxy) => {
          proxy.on('proxyRes', (proxyRes, req, res) => {
            // 对 SSE 响应禁用缓冲：删除 content-length（流式无法预知长度）
            // 确保 Transfer-Encoding: chunked 生效
            if (proxyRes.headers['content-type']?.includes('text/event-stream')) {
              delete proxyRes.headers['content-length']
              // 确保客户端不会缓存
              proxyRes.headers['cache-control'] = 'no-cache, no-transform'
              // 禁用 Nagle 算法：通过设置 socket 选项
              if (res.socket) {
                res.socket.setNoDelay(true)
              }
            }
          })
        }
      }
    }
  }
})
