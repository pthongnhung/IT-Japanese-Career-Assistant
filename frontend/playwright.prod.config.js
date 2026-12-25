import { defineConfig } from '@playwright/test';

export default defineConfig({
  testDir: './tests/prod-preview',
  fullyParallel: false,
  workers: 1,
  retries: 0,
  timeout: 45_000,
  expect: {
    timeout: 10_000,
  },
  reporter: [
    ['list'],
    [
      'json',
      {
        outputFile:
          process.env.PROD_PREVIEW_REPORT_FILE ||
          '../docs/ijca/testing/T004C/playwright-prod-results.json',
      },
    ],
  ],
  use: {
    baseURL: 'http://127.0.0.1:4173',
    browserName: 'chromium',
    headless: true,
    locale: 'vi-VN',
    timezoneId: 'Asia/Ho_Chi_Minh',
  },
  webServer: process.env.PROD_PREVIEW_EXTERNAL
    ? undefined
    : {
        command: 'node node_modules/vite/bin/vite.js preview --host 127.0.0.1 --port 4173 --strictPort',
        url: 'http://127.0.0.1:4173',
        reuseExistingServer: true,
        timeout: 30_000,
      },
});
