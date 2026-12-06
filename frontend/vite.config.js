import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react(), tailwindcss()],
  test: {
    environment: 'jsdom',
    globals: true,
  },
  server: {
    // In development the browser talks to this server, and /api/... is forwarded to Spring Boot.
    // Same origin for the browser means no CORS setup is needed on the backend.
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
})
