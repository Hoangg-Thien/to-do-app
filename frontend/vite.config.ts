/// <reference types="vitest/config" />
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'
import { VitePWA } from 'vite-plugin-pwa'

export default defineConfig({
  plugins: [
    react(),
    VitePWA({
      strategies: 'injectManifest',
      srcDir: 'src',
      filename: 'sw.ts',
      registerType: 'autoUpdate',
      injectManifest: { globPatterns: ['**/*.{js,css,html,png,svg}'] },
      // .json thay cho .webmanifest: server nào cũng trả đúng Content-Type (Tomcat không biết đuôi .webmanifest)
      manifestFilename: 'manifest.json',
      manifest: {
        name: 'Hôm nay',
        short_name: 'Hôm nay',
        lang: 'vi',
        display: 'standalone',
        start_url: '/',
        background_color: '#F8FAFC',
        theme_color: '#F8FAFC',
        icons: [
          { src: '/icons/icon-192.png', sizes: '192x192', type: 'image/png' },
          { src: '/icons/icon-512.png', sizes: '512x512', type: 'image/png' },
          { src: '/icons/icon-512.png', sizes: '512x512', type: 'image/png', purpose: 'maskable' },
        ],
      },
    }),
  ],
  server: {
    host: true, // mở được từ điện thoại cùng mạng Wi-Fi
    proxy: { '/api': 'http://localhost:8080' },
  },
  test: {
    environment: 'jsdom',
    setupFiles: ['./src/test-setup.ts'],
    // Bộ đệm module trên đĩa của Vitest 5 hay làm lần chạy ngay sau khi sửa/thêm file test hỏng cả loạt
    // ("failed to find the current suite" ở test-setup.ts); tắt đi thì hết, chỉ chậm hơn chút lúc khởi động.
    fsModuleCache: false,
  },
})
