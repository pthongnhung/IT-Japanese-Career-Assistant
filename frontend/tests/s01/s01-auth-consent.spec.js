import fs from 'node:fs';
import path from 'node:path';
import { expect, test } from '@playwright/test';

const API_BASE = process.env.S01_API_BASE || 'http://127.0.0.1:8083';
const SCREENSHOT_DIR = path.resolve(process.cwd(), '../docs/ijca/testing/S01/screenshots');

function ensureDir(dir) {
  fs.mkdirSync(dir, { recursive: true });
}

test.describe('Sprint S1 — Auth, Sessions Rotation & FR-DATA-001 Real Full-Stack E2E', () => {
  test('Full browser lifecycle: register -> verify -> login -> rotate refresh -> grant/revoke AI consent -> logout (0 tokens in localStorage)', async ({
    page,
    request,
  }) => {
    ensureDir(SCREENSHOT_DIR);
    const consoleErrors = [];
    const pageErrors = [];
    page.on('console', (msg) => {
      if (msg.type() === 'error') consoleErrors.push(msg.text());
    });
    page.on('pageerror', (err) => pageErrors.push(String(err)));

    await page.setViewportSize({ width: 1366, height: 650 });

    const uniqueEmail = `s01.e2e.${Date.now()}@example.invalid`;
    const password = 'StrongE2EPassword123!';

    // 1. Open /login, verify Stitch-aligned layout & capture Desktop VI Auth screenshot
    await page.goto('/login');
    await expect(page.getByRole('heading', { name: 'Đăng nhập tài khoản' })).toBeVisible();
    await page.screenshot({ path: path.join(SCREENSHOT_DIR, 'react-S01-Auth-Desktop-VI.png'), fullPage: true });

    // 2. Switch to Register tab & register real account on isolated Backend
    await page.getByRole('tab', { name: 'Đăng ký' }).click();
    await page.locator('#auth-email').fill(uniqueEmail);
    await page.locator('#auth-password').fill(password);
    await page.locator('#auth-terms').check();
    await page.getByRole('button', { name: 'Đăng ký tài khoản' }).click();
    await expect(page.getByTestId('auth-banner')).toContainText('Đã tiếp nhận đăng ký');

    // Verify dynamic banner translation VI -> JA -> VI
    await page.getByRole('button', { name: '日本語' }).click();
    await expect(page.getByTestId('auth-banner')).toContainText('登録を受け付けました');
    await page.getByRole('button', { name: 'Tiếng Việt' }).click();
    await expect(page.getByTestId('auth-banner')).toContainText('Đã tiếp nhận đăng ký');

    // 3. Fetch real verification token from isolated dev outbox endpoint
    const outboxRes = await request.get(
      `${API_BASE}/internal/dev/auth-outbox/latest?email=${encodeURIComponent(uniqueEmail)}&type=EMAIL_VERIFICATION`
    );
    expect(outboxRes.status()).toBe(200);
    const outboxJson = await outboxRes.json();
    expect(outboxJson.devTokenPreview).toBeTruthy();

    // 4. Verify email via UI
    await page.getByRole('button', { name: 'Nhập mã xác minh email' }).click();
    await page.locator('#auth-token').fill(outboxJson.devTokenPreview);
    await page.getByRole('button', { name: 'Xác minh email' }).click();
    await expect(page.getByTestId('auth-banner')).toContainText('ACTIVE');

    // 5. Login with verified credentials -> real JWT in memory + HttpOnly Refresh Cookie
    await page.getByRole('button', { name: 'Quay lại đăng nhập' }).click();
    await page.locator('#auth-email').fill(uniqueEmail);
    await page.locator('#auth-password').fill(password);
    await page.getByRole('button', { name: 'Đăng nhập' }).click();
    await expect(page.getByTestId('auth-signed-in-panel')).toBeVisible();

    // CRITICAL SECURITY CHECK: ZERO tokens/passwords in localStorage or sessionStorage!
    const storageSnapshot = await page.evaluate(() => ({
      local: JSON.stringify(localStorage),
      session: JSON.stringify(sessionStorage),
    }));
    expect(storageSnapshot.local).not.toContain('accessToken');
    expect(storageSnapshot.local).not.toContain('refreshToken');
    expect(storageSnapshot.local).not.toContain('eyJ');
    expect(storageSnapshot.local).not.toContain(password);
    expect(storageSnapshot.session).not.toContain('eyJ');

    // Verify HttpOnly Refresh cookie is NOT readable by document.cookie
    const jsCookies = await page.evaluate(() => document.cookie);
    expect(jsCookies).not.toContain('IJCA_REFRESH');

    // 6. Manage Sessions (/settings/sessions) & test real Refresh Token rotation (API-004)
    await page.getByRole('button', { name: 'Quản lý phiên & thiết bị' }).click();
    await expect(page.getByTestId('session-row')).toHaveCount(1);
    await page.getByRole('button', { name: 'Gia hạn phiên (Rotate)' }).click();
    await expect(page.getByTestId('sessions-banner')).toContainText('Refresh Token');
    await page.screenshot({ path: path.join(SCREENSHOT_DIR, 'react-S01-Sessions-Desktop-VI.png'), fullPage: true });

    // 7. AI Data Consent (/settings/privacy - FR-DATA-001)
    await page.getByRole('button', { name: 'Quyền dữ liệu AI (FR-DATA-001)' }).click();
    await expect(page.getByTestId('consent-status-pill')).toContainText('Mặc định đóng');

    // Assert NO checkboxes pre-checked by default!
    const checkboxes = page.locator('input[type="checkbox"]');
    const count = await checkboxes.count();
    expect(count).toBeGreaterThanOrEqual(2);
    for (let i = 0; i < count; i++) {
      await expect(checkboxes.nth(i)).not.toBeChecked();
    }

    // Grant explicitly
    await checkboxes.first().check();
    await page.getByRole('button', { name: 'Cấp quyền (GRANT)' }).click();
    await expect(page.getByTestId('privacy-banner')).toContainText('GRANT');
    await expect(page.getByTestId('consent-status-pill')).toContainText('Đang cấp quyền');
    await expect(page.getByTestId('grant-history-row')).toHaveCount(1);
    await page.screenshot({ path: path.join(SCREENSHOT_DIR, 'react-S01-Consent-Desktop-VI.png'), fullPage: true });

    // Revoke explicitly -> immediate closed state + rev 2
    await page.getByRole('button', { name: 'Rút quyền (REVOKE)' }).click();
    await expect(page.getByTestId('privacy-banner')).toContainText('REVOKE');
    await expect(page.getByTestId('consent-status-pill')).toContainText('Mặc định đóng');
    await expect(page.getByTestId('grant-history-row')).toHaveCount(2);

    // Delete grant (AUX-030) -> rev 3
    await page.getByRole('button', { name: 'Rút toàn bộ (DELETE)' }).click();
    await expect(page.getByTestId('grant-history-row')).toHaveCount(3);

    // 8. Logout all devices & verify auth gate restored
    await page.getByRole('button', { name: 'Phiên & Thiết bị' }).click();
    await page.getByRole('button', { name: 'Đăng xuất tất cả thiết bị' }).click();
    await expect(page.getByRole('button', { name: 'Đi tới trang Đăng nhập' })).toBeVisible();

    expect(consoleErrors).toEqual([]);
    expect(pageErrors).toEqual([]);
  });

  test('Mobile 390x844 JA + 8 responsive viewports have zero horizontal overflow', async ({ page }) => {
    ensureDir(SCREENSHOT_DIR);
    const viewports = [
      { width: 360, height: 800 },
      { width: 390, height: 844 },
      { width: 430, height: 932 },
      { width: 768, height: 1024 },
      { width: 1280, height: 620 },
      { width: 1366, height: 650 },
      { width: 1536, height: 730 },
      { width: 1920, height: 1080 },
    ];

    await page.setViewportSize({ width: 390, height: 844 });
    await page.goto('/login');
    await page.getByRole('button', { name: '日本語' }).click();
    await expect(page.getByRole('heading', { name: 'アカウントにログイン' })).toBeVisible();
    await page.screenshot({ path: path.join(SCREENSHOT_DIR, 'react-S01-Auth-Mobile-JA.png'), fullPage: true });

    for (const vp of viewports) {
      await page.setViewportSize(vp);
      for (const route of ['/login', '/settings/sessions', '/settings/privacy']) {
        await page.goto(route);
        await expect(page.locator('main')).toBeVisible();
        const metrics = await page.evaluate(() => ({
          scrollWidth: document.documentElement.scrollWidth,
          clientWidth: document.documentElement.clientWidth,
        }));
        expect(
          metrics.scrollWidth,
          `Overflow at ${route} (${vp.width}x${vp.height}): scrollWidth=${metrics.scrollWidth}, clientWidth=${metrics.clientWidth}`
        ).toBeLessThanOrEqual(metrics.clientWidth);
      }
    }
  });
});
