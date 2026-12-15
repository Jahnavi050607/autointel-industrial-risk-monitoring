import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'
import { defineConfig } from 'vite'

// /api is forwarded to the Spring Boot backend, so the browser never needs CORS in development.
const proxy = { '/api': { target: 'http://127.0.0.1:8000', changeOrigin: true } }

// https://vite.dev/config/
export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: { port: 5173, open: true, proxy },
  preview: { port: 4173, proxy },
})
