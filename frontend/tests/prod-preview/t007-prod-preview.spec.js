import { expect, test } from '@playwright/test';
import { SAMPLE_JD_T007 } from '../../src/constants/jobDescription.js';

test.describe('T007 Production Build Preview (dist/)', () => {
  test('/job-descriptions?demo=1 disables DEV demo completely, blocks unauthenticated POST & switches VI/JA', async ({
    page,
  }) => {
    const postCalls = [];
    page.on('request', (req) => {
      if (req.url().includes('/api/v1/job-descriptions') && req.method() === 'POST') {
        postCalls.push(req.url());
      }
    });

    await page.goto('/job-descriptions?demo=1', { waitUntil: 'networkidle' });

    // Trên production build (dist/), ?demo=1 TUYỆT ĐỐI KHÔNG bật chế độ demo DEV
    await expect(page.getByTestId('jd-demo-banner')).toHaveCount(0);
    await expect(page.getByTestId('jd-guest-notice')).toBeVisible();

    // Nhập JD hợp lệ & bấm gửi khi chưa có JWT (T029) -> báo lỗi auth, giữ nguyên bản nháp, KHÔNG gửi POST
    await page.getByTestId('jd-textarea').fill(SAMPLE_JD_T007);
    await page.getByTestId('jd-permission-checkbox').check();
    await page.getByTestId('jd-submit-btn').click();

    await expect(page.getByTestId('jd-api-feedback')).toHaveAttribute('data-feedback-type', 'auth');
    await expect(page.getByTestId('jd-textarea')).toHaveValue(SAMPLE_JD_T007);
    expect(postCalls).toEqual([]);

    // Đổi ngôn ngữ động sang JA trên dist/ -> giữ nguyên bản nháp JD
    await page.getByRole('button', { name: '日本語' }).click();
    await expect(page.locator('html')).toHaveAttribute('lang', 'ja');
    await expect(page.getByTestId('jd-textarea')).toHaveValue(SAMPLE_JD_T007);
  });
});
