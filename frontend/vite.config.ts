import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

export default defineConfig({
  plugins: [react()],
  // 백엔드의 CORS 가 LOGIN_REDIRECT_URI 의 Origin 만 허용하므로 다른 포트로 뜨면 안 된다
  server: { port: 3000, strictPort: true },
})
