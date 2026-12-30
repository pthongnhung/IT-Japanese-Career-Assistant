import { defineConfig } from '@playwright/test';

export default defineConfig({
  testDir: './tests/s01',
  fullyParallel: false,
  workers: 1,
  retries: 0,
  timeout: 60_000,
  expect: {
    timeout: 12_000,
  },
  reporter: [
    ['list'],
    ['json', { outputFile: '../docs/ijca/testing/S01/playwright-results.json' }],
  ],
  use: {
    baseURL: process.env.S01_BASE_URL || 'http://127.0.0.1:5174',
    browserName: 'chromium',
    headless: true,
    locale: 'vi-VN',
    timezoneId: 'Asia/Ho_Chi_Minh',
  },
});
