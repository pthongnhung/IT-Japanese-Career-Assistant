import { expect, test } from '@playwright/test';

test.describe('T006 Production Build Preview (dist/)', () => {
  test('/profile?demo=1 disables DEV demo mode completely, switches VI/JA & blocks unauthenticated PUT', async ({
    page,
  }) => {
    const putCalls = [];
    page.on('request', (req) => {
      if (req.url().includes('/api/v1/me/profile') && req.method() === 'PUT') {
        putCalls.push(req.url());
      }
    });

    await page.goto('/profile?demo=1', { waitUntil: 'networkidle' });

    // Trên production build (dist/), ?demo=1 TUYỆT ĐỐI KHÔNG bật chế độ demo
    await expect(page.getByTestId('profile-demo-banner')).toHaveCount(0);
    await expect(page.getByTestId('projects-empty-state')).toBeVisible();

    // Bấm lưu khi chưa đăng nhập -> hiện thông báo cần tài khoản xác minh (T029), KHÔNG gửi PUT
    await page.getByTestId('profile-save-version-btn').click();
    await expect(page.getByTestId('profile-save-feedback')).toHaveAttribute(
      'data-feedback-type',
      'UNAUTHORIZED'
    );
    expect(putCalls).toEqual([]);

    // Đổi ngôn ngữ sang tiếng Nhật động trên dist/
    await page.getByRole('button', { name: '日本語' }).click();
    await expect(page.locator('html')).toHaveAttribute('lang', 'ja');
    await expect(page.getByTestId('profile-page-heading')).toHaveText('プロフィール・プロジェクト');
  });
});
