import { defineConfig } from 'vite';

export default defineConfig(({ command, isPreview }) => {
  const host = '127.0.0.1';
  const port = 5173;
  const proxy = {
    '/api/v1': { target: process.env.FINSYNC_API_PROXY || 'http://127.0.0.1:8080', changeOrigin: true },
  };
  return {
    envDir: false,
    envPrefix: [],
    publicDir: false,
    server: command === 'serve' && !isPreview ? {
      host,
      port,
      strictPort: true,
      proxy,
    } : undefined,
    preview: {
      host, port, strictPort: true,
      proxy: process.env.FINSYNC_TEST_DIST === 'true' ? proxy : undefined,
    },
    build: { sourcemap: false },
  };
});
