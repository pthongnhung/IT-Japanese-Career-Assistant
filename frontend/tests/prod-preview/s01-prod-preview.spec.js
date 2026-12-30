import { expect, test } from '@playwright/test';

test.describe('S1 Production Preview (dist/) — Lazy Routes & Fail-Closed UI', () => {
  test('Auth, Sessions, and Data Consent lazy routes render cleanly in production dist/ with zero overflow', async ({
    page,
  }) => {
    const pageErrors = [];
    page.on('pageerror', (err) => pageErrors.push(String(err)));

    await page.setViewportSize({ width: 1366, height: 650 });

    await page.goto('/login');
    await expect(page.getByRole('heading', { name: 'Đăng nhập tài khoản' })).toBeVisible();

    await page.goto('/settings/sessions');
    await expect(page.getByRole('button', { name: 'Đi tới trang Đăng nhập' })).toBeVisible();

    await page.goto('/settings/privacy');
    await expect(page.getByRole('button', { name: 'Đi tới trang Đăng nhập' })).toBeVisible();

    await page.getByRole('button', { name: '日本語' }).click();
    await expect(page.getByRole('button', { name: 'ログイン画面へ移動' })).toBeVisible();

    const metrics = await page.evaluate(() => ({
      scrollWidth: document.documentElement.scrollWidth,
      clientWidth: document.documentElement.clientWidth,
    }));
    expect(metrics.scrollWidth).toBeLessThanOrEqual(metrics.clientWidth);
    expect(pageErrors).toEqual([]);
  });
});
