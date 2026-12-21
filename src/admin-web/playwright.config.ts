import { defineConfig } from '@playwright/test';

const docker = process.env.FINSYNC_TEST_DOCKER === 'true';
const backend = process.env.FINSYNC_API_PROXY;
if ((process.env.FINSYNC_QA_ADMIN_EMAIL || process.env.FINSYNC_QA_ADMIN_PASSWORD) &&
    !docker && !/^http:\/\/127\.0\.0\.1:\d{2,5}$/.test(backend ?? '')) {
  throw new Error('Set FINSYNC_API_PROXY to the explicit localhost port of a dedicated PA5 QA backend.');
}

export default defineConfig({
  testDir: './tests',
  workers: 1,
  timeout: 45_000,
  use: {
    baseURL: 'http://127.0.0.1:5173',
    channel: 'msedge',
  },
  webServer: docker ? undefined : {
    command: process.env.FINSYNC_TEST_DIST === 'true' ? 'npm run preview' : 'npm run dev',
    url: 'http://127.0.0.1:5173',
    reuseExistingServer: false,
  },
});
