import { expect, test } from '@playwright/test';

const STORAGE_KEY = 'ijca.guest.preferences.v1';

test.describe('T004C Production Build (dist/ via Vite Preview) — TC-020', () => {
  test('Prod dist/: Chặn chunk ja-*.js thực tế khi đổi ngôn ngữ nhanh -> giữ VI + không ghi đè -> Thử lại thành công không reload', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1366, height: 650 });

    await page.addInitScript((key) => {
      window.localStorage.setItem(
        key,
        JSON.stringify({
          uiLang: 'vi',
          taskLang: 'ja',
          feedbackLang: 'vi',
          zone: 'Asia/Ho_Chi_Minh',
        })
      );
    }, STORAGE_KEY);

    let blockJaChunk = true;
    const requestedJaChunks = [];

    await page.route('**/assets/ja-*.js*', async (route) => {
      requestedJaChunks.push({
        url: route.request().url(),
        blocked: blockJaChunk,
      });
      if (blockJaChunk) {
        await route.abort('failed');
      } else {
        await route.continue();
      }
    });

    const unexpectedNetworkFailures = [];
    page.on('requestfailed', (req) => {
      if (!/\/assets\/ja-[^/]+\.js/.test(req.url())) {
        unexpectedNetworkFailures.push(`FAILED ${req.method()} ${req.url()} (${req.failure()?.errorText || 'unknown'})`);
      }
    });
    page.on('response', (res) => {
      if (res.status() >= 400) {
        unexpectedNetworkFailures.push(`HTTP_${res.status()} ${res.request().method()} ${res.url()}`);
      }
    });

    await page.goto('/');
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('Kiểm tra kết nối');

    // Gắn dấu phiên để xác nhận tuyệt đối không reload trang khi Thử lại
    await page.evaluate(() => {
      window.__ijcaProdSessionToken = 'NO_RELOAD_HEADER_TOKEN';
    });

    // Đổi sang JA khi chunk thực tế dist/assets/ja-*.js bị chặn mạng
    await page.getByRole('button', { name: '日本語' }).click();

    const alert = page.getByTestId('language-load-error');
    await expect(alert).toBeVisible();
    await expect(alert).toHaveAttribute('role', 'alert');
    await expect(alert).toContainText('Không thể tải gói ngôn ngữ');

    // Xác nhận đã chặn đúng chunk thật trong dist/assets/
    expect(requestedJaChunks.length).toBeGreaterThanOrEqual(1);
    expect(requestedJaChunks[0].url).toMatch(/\/assets\/ja-[^/]+\.js/);
    expect(requestedJaChunks[0].blocked).toBe(true);

    // Giữ nguyên giao diện cũ (VI) và KHÔNG ghi đè localStorage
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('Kiểm tra kết nối');
    expect(await page.evaluate(() => document.documentElement.lang)).toBe('vi');
    const storedAfterFail = await page.evaluate(
      (key) => JSON.parse(window.localStorage.getItem(key)),
      STORAGE_KEY
    );
    expect(storedAfterFail).toEqual({
      uiLang: 'vi',
      taskLang: 'ja',
      feedbackLang: 'vi',
      zone: 'Asia/Ho_Chi_Minh',
    });

    // Khôi phục mạng và bấm Thử lại -> chuyển sang JA thành công KHÔNG reload trang
    blockJaChunk = false;
    await alert.getByRole('button', { name: 'Thử lại' }).click();

    await expect(page.getByRole('heading', { level: 1 })).toHaveText('接続確認');
    expect(await page.evaluate(() => document.documentElement.lang)).toBe('ja');
    expect(await page.evaluate(() => window.__ijcaProdSessionToken)).toBe(
      'NO_RELOAD_HEADER_TOKEN'
    );

    const storedAfterRetry = await page.evaluate(
      (key) => JSON.parse(window.localStorage.getItem(key)),
      STORAGE_KEY
    );
    expect(storedAfterRetry).toEqual({
      uiLang: 'ja',
      taskLang: 'ja',
      feedbackLang: 'vi',
      zone: 'Asia/Ho_Chi_Minh',
    });

    if (unexpectedNetworkFailures.length > 0) {
      console.log('[PROD_NET_AUDIT_TEST1]', JSON.stringify(unexpectedNetworkFailures));
    }
  });

  test('Prod dist/: Chặn chunk ja-*.js khi xem trước trong hộp thoại -> giữ giao diện VI + bản nháp + không ghi đè -> Thử lại thành công không reload', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1366, height: 650 });

    await page.addInitScript((key) => {
      window.localStorage.setItem(
        key,
        JSON.stringify({
          uiLang: 'vi',
          taskLang: 'ja',
          feedbackLang: 'vi',
          zone: 'Asia/Ho_Chi_Minh',
        })
      );
    }, STORAGE_KEY);

    let blockJaChunk = true;
    const requestedJaChunks = [];

    await page.route('**/assets/ja-*.js*', async (route) => {
      requestedJaChunks.push({
        url: route.request().url(),
        blocked: blockJaChunk,
      });
      if (blockJaChunk) {
        await route.abort('failed');
      } else {
        await route.continue();
      }
    });

    const unexpectedNetworkFailures = [];
    page.on('requestfailed', (req) => {
      if (!/\/assets\/ja-[^/]+\.js/.test(req.url())) {
        unexpectedNetworkFailures.push(`FAILED ${req.method()} ${req.url()} (${req.failure()?.errorText || 'unknown'})`);
      }
    });
    page.on('response', (res) => {
      if (res.status() >= 400) {
        unexpectedNetworkFailures.push(`HTTP_${res.status()} ${res.request().method()} ${res.url()}`);
      }
    });

    await page.goto('/');
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('Kiểm tra kết nối');
    await page.evaluate(() => {
      window.__ijcaProdDialogToken = 'NO_RELOAD_DIALOG_TOKEN';
    });

    // Mở hộp thoại và tạo bản nháp chưa lưu (đổi taskLang -> vi, zone -> Asia/Tokyo)
    await page.getByRole('button', { name: 'Cài đặt ngôn ngữ và múi giờ' }).click();
    const dialog = page.getByTestId('preferences-dialog');
    await expect(dialog).toBeVisible();

    const taskGroup = dialog.getByRole('radiogroup', { name: 'Ngôn ngữ tác vụ' });
    await taskGroup.getByRole('radio', { name: 'Tiếng Việt' }).click();
    await dialog.getByRole('combobox').click();
    await dialog.getByRole('textbox').fill('Asia/Tokyo');
    await dialog.getByRole('option').first().click();

    // Đổi Ngôn ngữ giao diện sang JA khi dist/assets/ja-*.js bị chặn
    const uiGroup = dialog.getByRole('radiogroup', { name: 'Ngôn ngữ giao diện' });
    await uiGroup.getByRole('radio', { name: '日本語' }).click();

    const dialogAlert = dialog.getByRole('alert');
    await expect(dialogAlert).toBeVisible();
    await expect(dialogAlert).toContainText('Không thể tải gói ngôn ngữ');
    expect(requestedJaChunks.length).toBeGreaterThanOrEqual(1);
    expect(requestedJaChunks[0].url).toMatch(/\/assets\/ja-[^/]+\.js/);

    // Giữ nguyên giao diện cũ (VI), giữ nguyên bản nháp trong hộp thoại, KHÔNG ghi đè localStorage
    await expect(dialog.getByRole('heading', { level: 2 })).toHaveText('Ngôn ngữ và múi giờ');
    expect(await page.evaluate(() => document.documentElement.lang)).toBe('vi');
    await expect(taskGroup.getByRole('radio', { name: 'Tiếng Việt' })).toHaveAttribute(
      'aria-checked',
      'true'
    );
    await expect(dialog.getByRole('combobox')).toContainText('Asia/Tokyo');

    const storedAfterFail = await page.evaluate(
      (key) => JSON.parse(window.localStorage.getItem(key)),
      STORAGE_KEY
    );
    expect(storedAfterFail).toEqual({
      uiLang: 'vi',
      taskLang: 'ja',
      feedbackLang: 'vi',
      zone: 'Asia/Ho_Chi_Minh',
    });

    // Khôi phục mạng và bấm Thử lại -> chuyển sang JA thành công, giữ bản nháp, KHÔNG reload trang
    blockJaChunk = false;
    await dialogAlert.getByRole('button', { name: 'Thử lại' }).click();

    await expect(dialog.getByRole('heading', { level: 2 })).toHaveText('言語とタイムゾーン');
    expect(await page.evaluate(() => document.documentElement.lang)).toBe('ja');
    expect(await page.evaluate(() => window.__ijcaProdDialogToken)).toBe(
      'NO_RELOAD_DIALOG_TOKEN'
    );

    // Bản nháp taskLang=Tiếng Việt và zone=Asia/Tokyo vẫn được bảo toàn sau khi Thử lại
    const jaTaskGroup = dialog.getByRole('radiogroup', { name: 'タスクの言語' });
    await expect(jaTaskGroup.getByRole('radio', { name: 'Tiếng Việt' })).toHaveAttribute(
      'aria-checked',
      'true'
    );
    await expect(dialog.getByRole('combobox')).toContainText('Asia/Tokyo');

    if (unexpectedNetworkFailures.length > 0) {
      console.log('[PROD_NET_AUDIT_TEST2]', JSON.stringify(unexpectedNetworkFailures));
    }
  });
});
