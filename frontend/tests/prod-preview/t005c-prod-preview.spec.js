import { expect, test } from '@playwright/test';

const VI_SAMPLE_GOAL = 'Chuẩn bị phỏng vấn Backend Intern bằng tiếng Nhật.';

test.describe('T005C Production Build (dist/ via Vite Preview) — Demo Mode Disabled Verification', () => {
  test('Prod dist/: /onboarding/target?demo=1 MUST NOT activate DEV demo mode, keeps VI/JA switch & blocks unauthenticated save without PUT', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1366, height: 650 });
    await page.addInitScript(() => window.localStorage.clear());

    const pageErrors = [];
    const targetApiCalls = [];
    page.on('pageerror', (err) => pageErrors.push(err.message));
    page.on('request', (req) => {
      if (req.url().includes('/api/v1/me/target')) {
        targetApiCalls.push(`${req.method()} ${req.url()}`);
      }
    });

    await page.goto('/onboarding/target?demo=1', { waitUntil: 'networkidle' });

    // Trong production build, chế độ xem thử DEV tuyệt đối KHÔNG được kích hoạt
    await expect(page.getByTestId('demo-preview-banner')).toHaveCount(0);
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('Mục tiêu ứng tuyển');

    // Nhập đủ 4 trường và sang Bước 2
    await page.getByTestId('role-combobox-trigger').click();
    await page.getByTestId('role-search-input').fill('Backend');
    await page.getByRole('option', { name: 'Backend Developer' }).click();
    await page.getByTestId('level-option-INTERN').click();
    await page.getByTestId('jp-option-N4').click();
    await page.getByTestId('goal-textarea').fill(VI_SAMPLE_GOAL);
    await page.getByTestId('step1-review-btn').click();

    await expect(page.getByTestId('career-target-step2-review')).toBeVisible();

    // Bấm Xác nhận và lưu khi chưa đăng nhập -> hiện lỗi chưa xác thực (KHÔNG hiện thông báo demo và KHÔNG gửi PUT)
    await page.getByTestId('step2-save-btn').click();
    await expect(page.getByTestId('demo-save-notice')).toHaveCount(0);
    await expect(page.getByTestId('save-error-unauthorized')).toBeVisible();
    expect(targetApiCalls).toEqual([]);

    // Đổi ngôn ngữ sang JA trên bản production build (nạp chunk dist/assets/ja-*.js) -> giữ nguyên bước 2 & dữ liệu
    await page.getByRole('button', { name: '日本語' }).click();
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('応募目標の確認');
    await expect(page.getByTestId('review-role-value')).toHaveText('バックエンドエンジニア');
    await expect(page.getByTestId('review-goal-value')).toHaveText(VI_SAMPLE_GOAL);
    expect(pageErrors).toEqual([]);
  });
});
