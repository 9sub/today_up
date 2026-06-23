import { defineConfig } from 'vite';
import vue from '@vitejs/plugin-vue';

export default defineConfig({
  plugins: [vue()],
  server: {
    proxy: {
      '/api': 'http://127.0.0.1:18081',
      '/card': {
        target: 'http://127.0.0.1:18081',
        rewrite: (path) => `/api${path}`,
      },
      '/user': {
        target: 'http://127.0.0.1:18081',
        rewrite: (path) => path.replace(/^\/user/, '/api/auth'),
      },
      '/storage': 'http://127.0.0.1:18081',
    },
  },
});
