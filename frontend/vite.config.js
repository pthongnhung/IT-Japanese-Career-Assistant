import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import tailwindcss from '@tailwindcss/vite';

export default defineConfig({
  plugins: [react(), tailwindcss()],
  // Đọc các biến VITE_* từ file .env ở thư mục gốc dự án
  envDir: '..',
  server: {
    port: 5173,
    strictPort: true,
  },
});
