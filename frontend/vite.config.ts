import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { resolve } from 'path'

/**
 * Vite 配置文件
 * 小白讲解：Vite 是前端的构建工具，类似于后端的 Maven
 * 它负责：启动开发服务器、打包项目、处理 TypeScript 等
 */
export default defineConfig({
  plugins: [vue()],
  resolve: {
    // 路径别名：@ 代表 src 目录
    alias: {
      '@': resolve(__dirname, 'src')
    }
  },
  server: {
    port: 5173,  // 前端开发服务器端口
    proxy: {
      // 把 /api 开头的请求代理到后端
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true
      }
    }
  }
})
