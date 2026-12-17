import { fileURLToPath, URL } from 'node:url'

import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import vueDevTools from 'vite-plugin-vue-devtools'

// https://vite.dev/config/
export default defineConfig({
  plugins: [
    vue(),
    vueDevTools(),
  ],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  server: {
    port: 5173,
    // 개발할 때 /api 요청은 백엔드(8080)로 넘긴다 → CORS 설정 불필요
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
  build: {
    // 빌드 결과물을 Spring static 폴더로 → 서버 하나로 화면과 API 함께 실행
    outDir: fileURLToPath(new URL('../src/main/resources/static', import.meta.url)),
    emptyOutDir: true,
  },
})
