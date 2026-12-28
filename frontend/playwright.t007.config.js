import { defineConfig } from '@playwright/test';

const reportFile =
  process.env.T007_REPORT_FILE || '../docs/ijca/testing/T007/playwright-results.json';

export default defineConfig({
  testDir: './tests/t007',
  fullyParallel: false,
  workers: 1,
  retries: 0,
  timeout: 45_000,
  expect: {
    timeout: 10_000,
  },
  reporter: [['list'], ['json', { outputFile: reportFile }]],
  use: {
    baseURL: 'http://localhost:5173',
    browserName: 'chromium',
    headless: true,
    trace: 'off',
    video: 'off',
    screenshot: 'off',
  },
  webServer: {
    command: 'npm run dev',
    url: 'http://localhost:5173',
    reuseExistingServer: true,
    timeout: 60_000,
  },
});
