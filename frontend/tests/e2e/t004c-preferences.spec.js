import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { expect, test } from '@playwright/test';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const TESTING_DIR = path.resolve(__dirname, '../../../docs/ijca/testing/T004C');
const SCREENSHOT_DIR = path.join(TESTING_DIR, 'screenshots');
const METRICS_FILE = path.join(TESTING_DIR, 'metrics.json');
const STORAGE_KEY = 'ijca.guest.preferences.v1';

const VIEWPORTS = [
  { group: 'mobile', label: '360x800', width: 360, height: 800 },
  { group: 'mobile', label: '390x844', width: 390, height: 844 },
  { group: 'mobile', label: '430x932', width: 430, height: 932 },
  { group: 'tablet', label: '768x1024', width: 768, height: 1024 },
  { group: 'desktop', label: '1280x620', width: 1280, height: 620 },
  { group: 'desktop', label: '1366x650', width: 1366, height: 650 },
  { group: 'desktop', label: '1536x730', width: 1536, height: 730 },
  { group: 'desktop', label: '1920x1080', width: 1920, height: 1080 },
];

const LANGUAGES = [
  {
    code: 'vi',
    settingsAria: 'Cài đặt ngôn ngữ và múi giờ',
    dialogTitle: 'Ngôn ngữ và múi giờ',
    desktopSubtitle: 'Chọn ngôn ngữ và múi giờ bạn muốn dùng.',
    saveLabel: 'Lưu thay đổi',
    cancelLabel: 'Hủy',
    guestNotice: 'Tùy chọn được lưu trên thiết bị này.',
  },
  {
    code: 'ja',
    settingsAria: '言語とタイムゾーンの設定',
    dialogTitle: '言語とタイムゾーン',
    desktopSubtitle: '使用する言語とタイムゾーンを選択してください。',
    saveLabel: '変更を保存',
    cancelLabel: 'キャンセル',
    guestNotice: '設定はこの端末に保存されます。',
  },
];

function ensureDirs() {
  fs.mkdirSync(SCREENSHOT_DIR, { recursive: true });
}

function persistMetric(section, entry) {
  ensureDirs();
  let data = { generatedAt: new Date().toISOString(), viewports: [], scenarios: [] };
  if (fs.existsSync(METRICS_FILE)) {
    try {
      data = JSON.parse(fs.readFileSync(METRICS_FILE, 'utf8'));
    } catch {
      // ignore invalid json
    }
  }
  data.generatedAt = new Date().toISOString();
  if (section === 'viewports') {
    data.viewports = (data.viewports || []).filter(
      (item) => !(item.viewport === entry.viewport && item.lang === entry.lang)
    );
    data.viewports.push(entry);
  } else {
    data.scenarios = (data.scenarios || []).filter((item) => item.id !== entry.id);
    data.scenarios.push(entry);
  }
  fs.writeFileSync(METRICS_FILE, JSON.stringify(data, null, 2), 'utf8');
}

test.beforeAll(() => {
  ensureDirs();
});

test.describe('T004C Preferences Dialog Responsive Matrix (8 Viewports x VI/JA)', () => {
  for (const vp of VIEWPORTS) {
    for (const lang of LANGUAGES) {
      test(`${vp.group.toUpperCase()} ${vp.label} [${lang.code.toUpperCase()}] - modal/sheet, checkmarks, touch targets & zero overflow`, async ({
        page,
      }) => {
        const consoleErrors = [];
        const pageErrors = [];
        const unauthorizedPrefCalls = [];

        page.on('console', (msg) => {
          if (msg.type() === 'error') consoleErrors.push(msg.text());
        });
        page.on('pageerror', (err) => pageErrors.push(String(err)));
        page.on('request', (req) => {
          if (req.url().includes('/api/v1/me/preferences')) {
            unauthorizedPrefCalls.push(req.url());
          }
        });

        await page.setViewportSize({ width: vp.width, height: vp.height });
        await page.goto('/', { waitUntil: 'networkidle' });
        await expect(page.locator('[role="status"]').first()).toContainText('3/3');

        if (lang.code === 'ja') {
          await page.getByRole('button', { name: '日本語' }).click();
          await expect(page.locator('html')).toHaveAttribute('lang', 'ja');
        }

        // Mở hộp thoại cài đặt từ biểu tượng bánh răng trên Header
        const gearBtn = page.getByRole('button', { name: lang.settingsAria });
        await expect(gearBtn).toBeVisible();
        await gearBtn.click();

        const dialog = page.getByTestId('preferences-dialog');
        await expect(dialog).toBeVisible();
        await expect(dialog).toContainText(lang.dialogTitle);
        await expect(dialog).toContainText(lang.guestNotice);

        const saveBtn = dialog.getByRole('button', { name: lang.saveLabel });
        const cancelBtn = dialog.getByRole('button', { name: lang.cancelLabel });
        await expect(saveBtn).toBeVisible();
        await expect(cancelBtn).toBeVisible();

        if (vp.group !== 'mobile') {
          await expect(dialog).toContainText(lang.desktopSubtitle);
        }

        const metrics = await page.evaluate(() => {
          const dlg = document.querySelector('[data-testid="preferences-dialog"]');
          const dlgRect = dlg.getBoundingClientRect();
          const saveButton = dlg.querySelector('div.border-t button:last-child');
          const cancelButton = dlg.querySelector('div.border-t button:first-child');
          const radios = Array.from(dlg.querySelectorAll('[role="radio"]'));
          const checkedRadios = radios.filter((el) => el.getAttribute('aria-checked') === 'true');
          const checkedWithCheckIcon = checkedRadios.filter((el) => Boolean(el.querySelector('svg')));

          const clipped = [];
          for (const el of dlg.querySelectorAll('h2, p, span, button')) {
            const st = getComputedStyle(el);
            if (st.display === 'none' || st.visibility === 'hidden') continue;
            if (
              (st.overflowX === 'hidden' || st.textOverflow === 'ellipsis') &&
              el.scrollWidth > el.clientWidth + 1
            ) {
              clipped.push((el.textContent || '').trim());
            }
          }

          return {
            viewportWidth: window.innerWidth,
            viewportHeight: window.innerHeight,
            docScrollWidth: document.documentElement.scrollWidth,
            docClientWidth: document.documentElement.clientWidth,
            htmlOverflowX: getComputedStyle(document.documentElement).overflowX,
            bodyOverflowX: getComputedStyle(document.body).overflowX,
            dialogWidth: Math.round(dlgRect.width),
            dialogHeight: Math.round(dlgRect.height),
            dialogBottom: Math.round(dlgRect.bottom),
            saveVisibleInViewport:
              saveButton.getBoundingClientRect().bottom <= window.innerHeight + 1,
            cancelVisibleInViewport:
              cancelButton.getBoundingClientRect().bottom <= window.innerHeight + 1,
            saveHeight: Math.round(saveButton.getBoundingClientRect().height),
            cancelHeight: Math.round(cancelButton.getBoundingClientRect().height),
            minRadioHeight: Math.min(...radios.map((r) => Math.round(r.getBoundingClientRect().height))),
            checkedRadioCount: checkedRadios.length,
            checkedWithIconCount: checkedWithCheckIcon.length,
            clippedTexts: clipped,
          };
        });

        // Chụp ảnh thực tế cho các kích thước đại diện Desktop, Tablet và Mobile ở cả VI & JA
        let screenshotRel = null;
        if (['360x800', '390x844', '768x1024', '1366x650'].includes(vp.label)) {
          const filename = `t004c-${vp.group}-${vp.label}-${lang.code}.png`;
          await page.screenshot({
            path: path.join(SCREENSHOT_DIR, filename),
            fullPage: false,
          });
          screenshotRel = `docs/ijca/testing/T004C/screenshots/${filename}`;
        }

        persistMetric('viewports', {
          group: vp.group,
          viewport: vp.label,
          lang: lang.code,
          screenshot: screenshotRel,
          ...metrics,
          consoleErrorCount: consoleErrors.length,
          unauthorizedPrefCallCount: unauthorizedPrefCalls.length,
        });

        expect(consoleErrors, 'Không phát sinh lỗi Console').toEqual([]);
        expect(pageErrors, 'Không phát sinh PageError').toEqual([]);
        expect(unauthorizedPrefCalls, 'Khách chưa đăng nhập KHÔNG được tự gọi API /api/v1/me/preferences').toEqual([]);
        expect(metrics.htmlOverflowX).not.toBe('hidden');
        expect(metrics.bodyOverflowX).not.toBe('hidden');
        expect(metrics.docScrollWidth, 'Không tràn ngang toàn trang').toBeLessThanOrEqual(metrics.docClientWidth);
        expect(metrics.clippedTexts, 'Không cắt chữ trong hộp thoại').toEqual([]);
        expect(metrics.checkedRadioCount, '3 nhóm ngôn ngữ có 3 tùy chọn đang chọn').toBe(3);
        expect(metrics.checkedWithIconCount, 'Cả 3 ngôn ngữ đang chọn đều có dấu check').toBe(3);
        expect(metrics.saveVisibleInViewport, 'Nút Lưu luôn truy cập được trong viewport').toBe(true);
        expect(metrics.cancelVisibleInViewport, 'Nút Hủy luôn truy cập được trong viewport').toBe(true);

        if (vp.group === 'mobile') {
          expect(metrics.dialogBottom, 'Mobile Bottom Sheet chạm sát cạnh dưới').toBeGreaterThanOrEqual(vp.height - 2);
          expect(metrics.saveHeight, 'Nút Lưu Mobile >= 44px').toBeGreaterThanOrEqual(44);
          expect(metrics.cancelHeight, 'Nút Hủy Mobile >= 44px').toBeGreaterThanOrEqual(44);
          expect(metrics.minRadioHeight, 'Vùng chạm segmented control Mobile >= 44px').toBeGreaterThanOrEqual(44);
        } else {
          expect(metrics.dialogWidth, 'Desktop Modal rộng khoảng 480–520px').toBeGreaterThanOrEqual(470);
          expect(metrics.dialogWidth, 'Desktop Modal rộng khoảng 480–520px').toBeLessThanOrEqual(520);
        }

        // Đóng bằng phím Escape và xác nhận trả focus về nút bánh răng Header
        await page.keyboard.press('Escape');
        await expect(dialog).toBeHidden();
        await expect(gearBtn).toBeFocused();
      });
    }
  }
});

test.describe('T004C Functional, Persistence, Timezone, Offline, TC-019, TC-020 & API 412', () => {
  test('Save 4 independent fields, reload persistence, cancel rollback & corrupted localStorage recovery', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1366, height: 650 });

    // 1. Khôi phục an toàn khi localStorage bị hỏng
    await page.addInitScript((key) => {
      if (!window.sessionStorage.getItem('corrupt-tested')) {
        window.localStorage.setItem(key, '{broken-json');
        window.sessionStorage.setItem('corrupt-tested', '1');
      }
    }, STORAGE_KEY);

    await page.goto('/', { waitUntil: 'networkidle' });
    await expect(page.locator('html')).toHaveAttribute('lang', 'vi');
    await expect(page.getByTestId('checked-timestamp')).toHaveAttribute('data-timezone', 'Asia/Ho_Chi_Minh');

    // 2. Mở cài đặt, xem trước JA, rồi nhấn Hủy -> khôi phục VI & chưa ghi đè localStorage
    const gearBtn = page.getByRole('button', { name: 'Cài đặt ngôn ngữ và múi giờ' });
    await gearBtn.click();
    const dialog = page.getByTestId('preferences-dialog');
    const radioGroups = dialog.getByRole('radiogroup');

    await radioGroups.nth(0).getByRole('radio', { name: '日本語' }).click();
    await expect(page.locator('html')).toHaveAttribute('lang', 'ja');
    await expect(dialog).toContainText('言語とタイムゾーン');

    await dialog.getByRole('button', { name: 'キャンセル' }).click();
    await expect(dialog).toBeHidden();
    await expect(page.locator('html')).toHaveAttribute('lang', 'vi');
    await expect(gearBtn).toBeFocused();

    // 3. Mở lại, cấu hình 4 trường độc lập: uiLang=ja, taskLang=ja, feedbackLang=vi, zone=Asia/Tokyo -> Lưu
    await gearBtn.click();
    await radioGroups.nth(0).getByRole('radio', { name: '日本語' }).click();
    await radioGroups.nth(1).getByRole('radio', { name: '日本語' }).click();
    await radioGroups.nth(2).getByRole('radio', { name: 'Tiếng Việt' }).click();

    // Tìm kiếm múi giờ Tokyo trong combobox
    const tzCombobox = dialog.getByRole('combobox');
    await tzCombobox.click();
    const searchInput = dialog.getByRole('textbox');
    await searchInput.fill('Tokyo');
    await dialog.getByRole('option').first().click();
    await expect(tzCombobox).toContainText('Asia/Tokyo');

    // Kiểm tra thời điểm hiển thị trước khi lưu (Asia/Ho_Chi_Minh) và sau khi lưu (Asia/Tokyo)
    const beforeTime = await page.getByTestId('checked-timestamp').innerText();
    await dialog.getByRole('button', { name: '変更を保存' }).click();
    await expect(dialog).toBeHidden();
    await expect(page.getByTestId('preferences-toast')).toBeVisible();
    await expect(page.getByTestId('checked-timestamp')).toHaveAttribute('data-timezone', 'Asia/Tokyo');
    const afterTime = await page.getByTestId('checked-timestamp').innerText();
    expect(afterTime).not.toBe(beforeTime);

    // Kiểm tra dữ liệu localStorage chỉ chứa đúng 4 trường hợp lệ
    const stored = await page.evaluate((key) => JSON.parse(window.localStorage.getItem(key)), STORAGE_KEY);
    expect(stored).toEqual({
      uiLang: 'ja',
      taskLang: 'ja',
      feedbackLang: 'vi',
      zone: 'Asia/Tokyo',
    });

    // 4. Refresh trang -> khôi phục đủ 4 trường
    await page.reload({ waitUntil: 'networkidle' });
    await expect(page.locator('html')).toHaveAttribute('lang', 'ja');
    await expect(page.getByTestId('checked-timestamp')).toHaveAttribute('data-timezone', 'Asia/Tokyo');

    // Mở cài đặt xác nhận feedbackLang vẫn là vi (độc lập với uiLang=ja và taskLang=ja)
    await page.getByRole('button', { name: '言語とタイムゾーンの設定' }).click();
    const groupsAfterReload = page.getByTestId('preferences-dialog').getByRole('radiogroup');
    await expect(groupsAfterReload.nth(0).getByRole('radio', { name: '日本語' })).toHaveAttribute('aria-checked', 'true');
    await expect(groupsAfterReload.nth(1).getByRole('radio', { name: '日本語' })).toHaveAttribute('aria-checked', 'true');
    await expect(groupsAfterReload.nth(2).getByRole('radio', { name: 'Tiếng Việt' })).toHaveAttribute('aria-checked', 'true');

    persistMetric('scenarios', {
      id: 'persistence-cancel-timezone-search',
      status: 'PASS',
      stored,
    });
  });

  test('Timezone shift preserves raw UTC ISO inside JSON response while shifting displayed time by +2h', async ({
    page,
  }) => {
    const fixedUtc = '2026-12-16T05:00:00.000Z';
    await page.route('**/internal/system-check', (route) =>
      route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          application: 'IT Japanese Career Assistant',
          status: 'UP',
          timestampUtc: fixedUtc,
          database: { connected: true, product: 'PostgreSQL', version: '16.16', databaseName: 'ijca_db' },
        }),
      })
    );
    await page.route('**/actuator/health', (route) =>
      route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify({ status: 'UP' }) })
    );

    await page.addInitScript((fixed) => {
      const OrigDate = Date;
      // Giữ thời điểm checkedAt cố định để đo chính xác chênh lệch +2 giờ giữa UTC+7 và UTC+9
      class FixedDate extends OrigDate {
        constructor(...args) {
          if (args.length === 0) super(fixed);
          else super(...args);
        }
        static now() {
          return new OrigDate(fixed).getTime();
        }
      }
      window.Date = FixedDate;
    }, fixedUtc);

    await page.setViewportSize({ width: 1366, height: 650 });
    await page.goto('/', { waitUntil: 'networkidle' });

    // 05:00:00Z tại Asia/Ho_Chi_Minh (UTC+7) -> 12:00:00
    await expect(page.getByTestId('checked-timestamp')).toContainText('12:00:00');

    // Đổi múi giờ sang Asia/Tokyo (UTC+9) -> 14:00:00
    await page.getByRole('button', { name: 'Cài đặt ngôn ngữ và múi giờ' }).click();
    const dialog = page.getByTestId('preferences-dialog');
    await dialog.getByRole('combobox').click();
    await dialog.getByRole('textbox').fill('Asia/Tokyo');
    await dialog.getByRole('option').first().click();
    await dialog.getByRole('button', { name: 'Lưu thay đổi' }).click();

    await expect(page.getByTestId('checked-timestamp')).toContainText('14:00:00');

    // Mở JSON Accordion xác nhận timestampUtc gốc không hề bị sửa đổi
    await page.locator('button[aria-controls="api-response-panel"]').click();
    await expect(page.locator('#api-response-panel pre').first()).toContainText(fixedUtc);

    persistMetric('scenarios', {
      id: 'timezone-display-shift-preserves-utc',
      status: 'PASS',
      utc: fixedUtc,
      vnDisplay: '12:00:00',
      jpDisplay: '14:00:00',
    });
  });

  test('Offline switching works cleanly once both translation bundles are cached', async ({ page, context }) => {
    await page.setViewportSize({ width: 390, height: 844 });
    await page.goto('/', { waitUntil: 'networkidle' });

    // Tải trước gói JA khi đang online
    await page.getByRole('button', { name: '日本語' }).click();
    await expect(page.locator('html')).toHaveAttribute('lang', 'ja');

    // Chuyển sang offline hoàn toàn
    await context.setOffline(true);

    // Chuyển lại VI -> JA hoàn toàn từ bộ nhớ đệm
    await page.getByRole('button', { name: 'Tiếng Việt' }).click();
    await expect(page.locator('html')).toHaveAttribute('lang', 'vi');
    await page.getByRole('button', { name: '日本語' }).click();
    await expect(page.locator('html')).toHaveAttribute('lang', 'ja');

    // Mở hộp thoại cài đặt offline xác nhận có thông báo offline và vẫn lưu local được
    await page.getByRole('button', { name: '言語とタイムゾーンの設定' }).click();
    const dialog = page.getByTestId('preferences-dialog');
    await expect(dialog).toContainText('オフライン状態です');
    await dialog.getByRole('button', { name: '変更を保存' }).click();
    await expect(dialog).toBeHidden();

    await context.setOffline(false);

    persistMetric('scenarios', {
      id: 'offline-cached-language-switch',
      status: 'PASS',
    });
  });

  test('TC-019: Switching UI from VI to JA preserves Japanese answer draft, cursor/selection, scroll, IME & feedbackLang=VI', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1366, height: 650 });
    await page.goto('/tests/e2e/fixtures/t004c-harness.html?mode=guest', { waitUntil: 'networkidle' });

    // Xác nhận trạng thái ban đầu: uiLang=vi, taskLang=ja, feedbackLang=vi
    await expect(page.getByTestId('pref-uiLang')).toHaveText('uiLang=vi');
    await expect(page.getByTestId('pref-taskLang')).toHaveText('taskLang=ja');
    await expect(page.getByTestId('pref-feedbackLang')).toHaveText('feedbackLang=vi');

    const japaneseAnswer = 'Spring BootとPostgreSQLで予約管理システムを開発しました。';
    const textarea = page.getByTestId('draft-answer');
    await textarea.click();
    await textarea.fill(japaneseAnswer);

    // Đặt vùng chọn văn bản, vị trí cuộn và mô phỏng sự kiện bộ gõ IME Nhật
    await page.evaluate(() => {
      const ta = document.querySelector('[data-testid="draft-answer"]');
      ta.focus();
      ta.setSelectionRange(11, 21);
      ta.dispatchEvent(new CompositionEvent('compositionstart', { bubbles: true, data: 'よやく' }));
      ta.dispatchEvent(new CompositionEvent('compositionend', { bubbles: true, data: '予約' }));
      const scroller = document.querySelector('[data-testid="scroll-container"]');
      scroller.scrollTop = 140;
      window.__noReloadMarker = 'ALIVE_WITHOUT_RELOAD';
    });

    // Đổi UI từ VI -> JA trên Header (không reload trang)
    await page.getByRole('button', { name: '日本語' }).click();
    await expect(page.locator('html')).toHaveAttribute('lang', 'ja');
    await expect(page.getByTestId('harness-heading')).toContainText('接続確認');

    // Xác minh TC-019: giữ nguyên bản nháp, vùng chọn, scroll, IME, feedbackLang=vi, taskLang=ja và snapshot tác vụ cũ
    await expect(textarea).toHaveValue(japaneseAnswer);
    await expect(page.getByTestId('pref-uiLang')).toHaveText('uiLang=ja');
    await expect(page.getByTestId('pref-taskLang')).toHaveText('taskLang=ja');
    await expect(page.getByTestId('pref-feedbackLang')).toHaveText('feedbackLang=vi');
    await expect(page.getByTestId('pref-zone')).toHaveText('zone=Asia/Ho_Chi_Minh');
    await expect(page.getByTestId('frozen-task-snapshot')).toContainText('taskLang=ja, feedbackLang=vi');

    const preservedState = await page.evaluate(() => {
      const ta = document.querySelector('[data-testid="draft-answer"]');
      const scroller = document.querySelector('[data-testid="scroll-container"]');
      return {
        noReload: window.__noReloadMarker === 'ALIVE_WITHOUT_RELOAD',
        selectionStart: ta.selectionStart,
        selectionEnd: ta.selectionEnd,
        scrollTop: scroller.scrollTop,
        imeLog: document.querySelector('[data-testid="ime-log"]').textContent,
      };
    });

    expect(preservedState.noReload).toBe(true);
    expect(preservedState.selectionStart).toBe(11);
    expect(preservedState.selectionEnd).toBe(21);
    expect(preservedState.scrollTop).toBe(140);
    expect(preservedState.imeLog).toBe('start,end');

    persistMetric('scenarios', {
      id: 'TC-019',
      status: 'PASS',
      preservedState,
    });
  });

  test('TC-020: Failed dynamic translation bundle load keeps previous VI UI, preserves draft, avoids overwriting saved preferences & recovers on Retry', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1366, height: 650 });

    // Chặn gói bản dịch tiếng Nhật (nhánh tải thực tế qua Vite dynamic import)
    await page.route('**/i18n/bundles/ja*', (route) => route.abort('failed'));

    await page.goto('/tests/e2e/fixtures/t004c-harness.html?mode=guest', { waitUntil: 'networkidle' });

    const draftText = 'Bản nháp quan trọng đang nhập dở khi mất mạng tải gói JA';
    await page.getByTestId('draft-answer').fill(draftText);

    // Lưu trước cấu hình ban đầu vào localStorage để đối chiếu không bị ghi đè
    await page.evaluate((key) => {
      window.localStorage.setItem(
        key,
        JSON.stringify({ uiLang: 'vi', taskLang: 'ja', feedbackLang: 'vi', zone: 'Asia/Ho_Chi_Minh' })
      );
    }, STORAGE_KEY);

    // Thử đổi ngôn ngữ giao diện sang JA -> tải gói thất bại thật
    await page.getByRole('button', { name: '日本語' }).click();

    await expect(page.getByTestId('harness-lang-error')).toBeVisible();
    await expect(page.locator('html')).toHaveAttribute('lang', 'vi');
    await expect(page.getByTestId('draft-answer')).toHaveValue(draftText);
    await expect(page.getByTestId('pref-uiLang')).toHaveText('uiLang=vi');

    const storedAfterFail = await page.evaluate(
      (key) => JSON.parse(window.localStorage.getItem(key)),
      STORAGE_KEY
    );
    expect(storedAfterFail.uiLang).toBe('vi');

    // Phục hồi mạng và nhấn nút Thử lại -> tải gói JA thành công, vẫn giữ nguyên bản nháp
    await page.unroute('**/i18n/bundles/ja*');
    await page.getByTestId('harness-retry-lang').click();

    await expect(page.getByTestId('harness-lang-error')).toBeHidden();
    await expect(page.locator('html')).toHaveAttribute('lang', 'ja');
    await expect(page.getByTestId('draft-answer')).toHaveValue(draftText);

    const storedAfterRetry = await page.evaluate(
      (key) => JSON.parse(window.localStorage.getItem(key)),
      STORAGE_KEY
    );
    expect(storedAfterRetry.uiLang).toBe('ja');
    expect(storedAfterRetry.feedbackLang).toBe('vi');

    persistMetric('scenarios', {
      id: 'TC-020',
      status: 'PASS',
      verifiedRealDynamicImportFailureAndRetry: true,
    });
  });

  test('Authenticated API client handles ETag, Idempotency-Key, HTTP 412 conflict without losing draft & explicit guest sync opt-in', async ({
    page,
  }) => {
    const capturedRequests = [];
    let putCount = 0;

    await page.route('**/api/v1/me/preferences', async (route) => {
      const req = route.request();
      const headers = req.headers();
      capturedRequests.push({
        method: req.method(),
        authorization: headers['authorization'] || null,
        idempotencyKey: headers['idempotency-key'] || null,
        ifMatch: headers['if-match'] || null,
        ifNoneMatch: headers['if-none-match'] || null,
        body: req.postDataJSON(),
      });

      if (req.method() === 'OPTIONS') {
        await route.fulfill({
          status: 204,
          headers: {
            'Access-Control-Allow-Origin': '*',
            'Access-Control-Allow-Methods': 'GET, PUT, OPTIONS',
            'Access-Control-Allow-Headers': '*',
          },
        });
        return;
      }

      const corsHeaders = {
        'Access-Control-Allow-Origin': '*',
        'Access-Control-Expose-Headers': 'ETag',
      };

      if (req.method() === 'GET') {
        await route.fulfill({
          status: 200,
          headers: { ...corsHeaders, ETag: '"v2"', 'Content-Type': 'application/json' },
          body: JSON.stringify({
            uiLang: 'vi',
            taskLang: 'ja',
            feedbackLang: 'vi',
            zone: 'Asia/Ho_Chi_Minh',
          }),
        });
        return;
      }

      putCount += 1;
      if (putCount === 1) {
        // Lần lưu đầu mô phỏng xung đột phiên bản 412 (BR-030)
        await route.fulfill({
          status: 412,
          headers: { ...corsHeaders, 'Content-Type': 'application/problem+json' },
          body: JSON.stringify({
            code: 'VERSION_CONFLICT',
            messageKey: 'preferences.version.mismatch',
            traceId: 'tr-mock-412',
            fields: ['If-Match'],
            retryable: false,
          }),
        });
        return;
      }

      const payload = req.postDataJSON();
      await route.fulfill({
        status: 200,
        headers: { ...corsHeaders, ETag: '"v3"', 'Content-Type': 'application/json' },
        body: JSON.stringify(payload),
      });
    });

    await page.setViewportSize({ width: 1366, height: 650 });
    await page.goto('/tests/e2e/fixtures/t004c-harness.html?mode=account-mock', {
      waitUntil: 'networkidle',
    });

    await page.getByRole('button', { name: 'Cài đặt ngôn ngữ và múi giờ' }).click();
    const dialog = page.getByTestId('preferences-dialog');

    // Đổi múi giờ sang Asia/Tokyo và bấm Lưu -> gặp 412
    await dialog.getByRole('combobox').click();
    await dialog.getByRole('textbox').fill('Asia/Tokyo');
    await dialog.getByRole('option').first().click();
    await dialog.getByRole('button', { name: 'Lưu thay đổi' }).click();

    // Hộp thoại vẫn mở, hiển thị cảnh báo 412 và GIỮ NGUYÊN bản nháp Asia/Tokyo
    await expect(dialog).toBeVisible();
    await expect(dialog).toContainText('Tùy chọn đã thay đổi ở nơi khác');
    await expect(dialog.getByRole('combobox')).toContainText('Asia/Tokyo');

    // Kiểm tra header tuân thủ hợp đồng T004A (Authorization, Idempotency-Key >= 16, If-Match: "v1")
    expect(capturedRequests[0].method).toBe('PUT');
    expect(capturedRequests[0].idempotencyKey.length).toBeGreaterThanOrEqual(16);
    expect(capturedRequests[0].ifMatch).toBe('"v1"');
    expect(capturedRequests[0].ifNoneMatch).toBeNull();

    // Tải phiên bản mới nhất (nhận ETag "v2"), chọn lại Asia/Tokyo và lưu thành công ("v3")
    await dialog.getByRole('button', { name: 'Tải phiên bản mới nhất' }).click();
    await dialog.getByRole('combobox').click();
    await dialog.getByRole('textbox').fill('Asia/Tokyo');
    await dialog.getByRole('option').first().click();
    await dialog.getByRole('button', { name: 'Lưu thay đổi' }).click();

    await expect(dialog).toBeHidden();
    await expect(page.getByTestId('pref-zone')).toHaveText('zone=Asia/Tokyo');
    expect(capturedRequests[2].ifMatch).toBe('"v2"');

    // Kiểm tra opt-in đồng bộ khách -> tài khoản (chỉ gửi PUT khi userConfirmedSync=true)
    const countBeforeOptOut = capturedRequests.length;
    const optOutRes = await page.evaluate(() =>
      window.__ijcaTestSyncGuest({ userConfirmedSync: false, isCreate: true })
    );
    expect(optOutRes.synced).toBe(false);
    expect(capturedRequests.length).toBe(countBeforeOptOut);

    const optInRes = await page.evaluate(() =>
      window.__ijcaTestSyncGuest({ userConfirmedSync: true, isCreate: true })
    );
    expect(optInRes.synced).toBe(true);
    expect(capturedRequests[capturedRequests.length - 1].ifNoneMatch).toBe('*');
    expect(capturedRequests[capturedRequests.length - 1].ifMatch).toBeNull();

    persistMetric('scenarios', {
      id: 'api-client-etag-idempotency-412-and-optin-sync',
      status: 'PASS',
      requestCount: capturedRequests.length,
    });
  });

  test('Edge case: Chuyển đổi ngôn ngữ liên tục (VI → JA trễ → VI) không bị gói cũ ghi đè lựa chọn mới', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1366, height: 650 });
    await page.addInitScript(() => window.localStorage.clear());

    let releaseJaChunk;
    const jaChunkRequested = new Promise((resolve) => {
      page.route('**/src/i18n/bundles/ja.js*', async (route) => {
        resolve();
        await new Promise((r) => {
          releaseJaChunk = r;
        });
        await route.continue();
      });
    });

    await page.goto('/');
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('Kiểm tra kết nối');

    // Người dùng bấm JA (gói đang tải chậm), sau đó đổi ý bấm ngay lại Tiếng Việt
    await page.getByRole('button', { name: '日本語' }).click();
    await jaChunkRequested;
    await page.getByRole('button', { name: 'Tiếng Việt' }).click();

    // Bây giờ gói JA trễ mới tải xong về trình duyệt
    releaseJaChunk();
    await page.waitForTimeout(350);

    // Giao diện và localStorage PHẢI giữ nguyên lựa chọn mới nhất là Tiếng Việt (không bị JA ghi đè)
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('Kiểm tra kết nối');
    const htmlLang = await page.evaluate(() => document.documentElement.lang);
    expect(htmlLang).toBe('vi');
    const stored = await page.evaluate(() =>
      JSON.parse(window.localStorage.getItem('ijca.guest.preferences.v1') || 'null')
    );
    expect(stored?.uiLang).toBe('vi');

    persistMetric('scenarios', {
      id: 'rapid-consecutive-language-switch-no-stale-overwrite',
      status: 'PASS',
      finalUiLang: htmlLang,
    });
  });

  test('Edge case: Hủy hộp thoại khi gói dịch đang tải không để gói trễ đổi giao diện hay ghi đè tùy chọn', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1366, height: 650 });
    await page.addInitScript(() => window.localStorage.clear());

    let releaseJaChunk;
    const jaChunkRequested = new Promise((resolve) => {
      page.route('**/src/i18n/bundles/ja.js*', async (route) => {
        resolve();
        await new Promise((r) => {
          releaseJaChunk = r;
        });
        await route.continue();
      });
    });

    await page.goto('/');
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('Kiểm tra kết nối');

    // Mở hộp thoại, bấm xem trước JA (đang tải chậm), rồi nhấn Hủy ngay khi gói chưa về
    await page.getByRole('button', { name: 'Cài đặt ngôn ngữ và múi giờ' }).click();
    const dialog = page.getByTestId('preferences-dialog');
    await expect(dialog).toBeVisible();

    const uiGroup = dialog.getByRole('radiogroup', { name: 'Ngôn ngữ giao diện' });
    await uiGroup.getByRole('radio', { name: '日本語' }).click();
    await jaChunkRequested;

    // Nhấn Hủy khi gói JA vẫn đang tải
    await dialog.getByRole('button', { name: 'Hủy' }).click();
    await expect(dialog).toBeHidden();

    // Cho gói JA trễ hoàn tất tải về
    releaseJaChunk();
    await page.waitForTimeout(350);

    // Giao diện vẫn phải là Tiếng Việt và localStorage chưa bị ghi đè sang ja
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('Kiểm tra kết nối');
    expect(await page.evaluate(() => document.documentElement.lang)).toBe('vi');
    const rawStored = await page.evaluate(() =>
      window.localStorage.getItem('ijca.guest.preferences.v1')
    );
    expect(rawStored).toBeNull();

    persistMetric('scenarios', {
      id: 'cancel-while-translation-bundle-loading',
      status: 'PASS',
    });
  });

  test('Edge case: localStorage bị từ chối quyền ghi hoặc QuotaExceededError xử lý an toàn', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1366, height: 650 });
    const pageErrors = [];
    page.on('pageerror', (err) => pageErrors.push(err.message));

    await page.addInitScript(() => {
      const originalSetItem = Storage.prototype.setItem;
      window.__ijcaBlockStorageWrite = true;
      Storage.prototype.setItem = function patchedSetItem(key, value) {
        if (window.__ijcaBlockStorageWrite && key === 'ijca.guest.preferences.v1') {
          throw new DOMException('QuotaExceededError', 'QuotaExceededError');
        }
        return originalSetItem.call(this, key, value);
      };
    });

    await page.goto('/');
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('Kiểm tra kết nối');

    // 1. Chuyển ngôn ngữ nhanh trên Header khi localStorage đầy -> vẫn đổi được trên bộ nhớ, KHÔNG báo nhầm lỗi tải gói
    await page.getByRole('button', { name: '日本語' }).click();
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('接続確認');
    await expect(page.getByText('Không thể tải gói ngôn ngữ')).toHaveCount(0);

    // Đổi về VI để kiểm tra hộp thoại lưu gặp lỗi ghi localStorage
    await page.getByRole('button', { name: 'Tiếng Việt' }).click();
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('Kiểm tra kết nối');

    // 2. Trong hộp thoại: chỉnh sửa bản nháp rồi nhấn Lưu -> hiển thị thông báo lỗi lưu, KHÔNG đóng hộp thoại và giữ nguyên bản nháp
    await page.getByRole('button', { name: 'Cài đặt ngôn ngữ và múi giờ' }).click();
    const dialog = page.getByTestId('preferences-dialog');
    const taskGroup = dialog.getByRole('radiogroup', { name: 'Ngôn ngữ tác vụ' });
    await taskGroup.getByRole('radio', { name: 'Tiếng Việt' }).click();
    await dialog.getByRole('button', { name: 'Lưu thay đổi' }).click();

    await expect(dialog).toBeVisible();
    await expect(dialog.getByRole('alert')).toContainText('Không thể lưu tùy chọn');
    await expect(taskGroup.getByRole('radio', { name: 'Tiếng Việt' })).toHaveAttribute(
      'aria-checked',
      'true'
    );
    expect(pageErrors).toEqual([]);

    persistMetric('scenarios', {
      id: 'localstorage-quota-exceeded-safe-handling',
      status: 'PASS',
    });
  });

  test('I18N-04 IME mid-composition: Đổi UI VI → JA khi bộ gõ Nhật đang ghép よやく rồi chốt 予約 không mất/nhân đôi chữ, giữ focus, con trỏ, cuộn và tùy chọn', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1366, height: 650 });
    await page.addInitScript(() => window.localStorage.clear());
    await page.goto('/tests/e2e/fixtures/t004c-harness.html?mode=guest', { waitUntil: 'networkidle' });

    await expect(page.getByTestId('pref-uiLang')).toHaveText('uiLang=vi');
    await expect(page.getByTestId('pref-taskLang')).toHaveText('taskLang=ja');
    await expect(page.getByTestId('pref-feedbackLang')).toHaveText('feedbackLang=vi');
    await expect(page.getByTestId('pref-zone')).toHaveText('zone=Asia/Ho_Chi_Minh');

    const textarea = page.getByTestId('draft-answer');
    const prefix = 'Spring Bootで';
    await textarea.click();
    await textarea.fill(prefix);

    await page.evaluate(() => {
      const ta = document.querySelector('[data-testid="draft-answer"]');
      ta.focus();
      ta.setSelectionRange(ta.value.length, ta.value.length);
      const scroller = document.querySelector('[data-testid="scroll-container"]');
      scroller.scrollTop = 140;
      window.__noReloadMarker = 'ALIVE_MID_IME';
    });

    // Dùng cơ chế IME gốc của Chromium qua CDP (Input.imeSetComposition + Input.insertText)
    const cdp = await page.context().newCDPSession(page);

    // 1. Bắt đầu ghép ký tự tiếng Nhật với "よやく" (chưa kết thúc composition)
    await cdp.send('Input.imeSetComposition', {
      text: 'よやく',
      selectionStart: 3,
      selectionEnd: 3,
    });

    await expect(page.getByTestId('ime-log')).toHaveText('start');

    // 2. Bấm nút đổi ngôn ngữ giao diện VI -> JA NGAY KHI composition vẫn đang mở
    await page.getByRole('button', { name: '日本語' }).click();

    // Đảm bảo vẫn giữ focus tại textarea và chưa làm gián đoạn composition (chưa có 'end')
    const duringComposition = await page.evaluate(() => ({
      activeTestId: document.activeElement?.getAttribute('data-testid'),
      imeLog: document.querySelector('[data-testid="ime-log"]').textContent,
      htmlLang: document.documentElement.lang,
    }));
    expect(duringComposition.activeTestId).toBe('draft-answer');
    expect(duringComposition.imeLog).toBe('start');
    // Theo I18N-04 ("Lưu xong thành phần nhập trước khi dựng lại nhãn"): nhãn chờ compositionend
    expect(duringComposition.htmlLang).toBe('vi');

    // 3. Hoàn tất nhập (convert) từ "よやく" thành "予約"
    await cdp.send('Input.insertText', { text: '予約' });

    // 4. Sau khi chốt 予約, UI tự động dựng nhãn JA không reload trang
    await expect(page.locator('html')).toHaveAttribute('lang', 'ja');
    await expect(page.getByTestId('harness-heading')).toContainText('接続確認');
    await expect(page.getByTestId('ime-log')).toHaveText('start,end');

    // 5. Xác minh nội dung chính xác (không mất, không nhân đôi よやく予約), focus, con trỏ, scroll & 3 tùy chọn còn lại
    const expectedFinalText = `${prefix}予約`;
    await expect(textarea).toHaveValue(expectedFinalText);
    await expect(page.getByTestId('pref-uiLang')).toHaveText('uiLang=ja');
    await expect(page.getByTestId('pref-taskLang')).toHaveText('taskLang=ja');
    await expect(page.getByTestId('pref-feedbackLang')).toHaveText('feedbackLang=vi');
    await expect(page.getByTestId('pref-zone')).toHaveText('zone=Asia/Ho_Chi_Minh');
    await expect(page.getByTestId('frozen-task-snapshot')).toContainText(
      'taskLang=ja, feedbackLang=vi, zone=Asia/Ho_Chi_Minh'
    );

    const afterCommit = await page.evaluate(() => {
      const ta = document.querySelector('[data-testid="draft-answer"]');
      const scroller = document.querySelector('[data-testid="scroll-container"]');
      return {
        noReload: window.__noReloadMarker === 'ALIVE_MID_IME',
        activeTestId: document.activeElement?.getAttribute('data-testid'),
        value: ta.value,
        selectionStart: ta.selectionStart,
        selectionEnd: ta.selectionEnd,
        scrollTop: scroller.scrollTop,
      };
    });

    expect(afterCommit.noReload).toBe(true);
    expect(afterCommit.activeTestId).toBe('draft-answer');
    expect(afterCommit.value).toBe(expectedFinalText);
    expect(afterCommit.selectionStart).toBe(expectedFinalText.length);
    expect(afterCommit.selectionEnd).toBe(expectedFinalText.length);
    expect(afterCommit.scrollTop).toBe(140);

    await cdp.detach();

    persistMetric('scenarios', {
      id: 'I18N-04-ime-mid-composition-cdp',
      status: 'PASS',
      method: 'Chromium CDP Input.imeSetComposition + Input.insertText',
      duringComposition,
      afterCommit,
    });
  });
});
