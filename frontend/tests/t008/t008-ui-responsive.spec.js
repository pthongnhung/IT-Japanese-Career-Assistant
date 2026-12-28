import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { expect, test } from '@playwright/test';
import { SAMPLE_JD_NO_JLPT, SAMPLE_JD_T007 } from '../../src/constants/jobDescription.js';
import { GUEST_PREFERENCES_STORAGE_KEY } from '../../src/services/preferencesStorage.js';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const SCREENSHOT_DIR = path.resolve(__dirname, '../../../docs/ijca/testing/T008/screenshots');
const METRICS_FILE = path.resolve(__dirname, '../../../docs/ijca/testing/T008/metrics.json');

const VIEWPORTS = [
  { name: 'desktop-1280x620', width: 1280, height: 620 },
  { name: 'desktop-1366x650', width: 1366, height: 650 },
  { name: 'tablet-768x1024', width: 768, height: 1024 },
  { name: 'mobile-390x844', width: 390, height: 844 },
  { name: 'mobile-360x800', width: 360, height: 800 },
];

const collectedMetrics = [];

test.beforeAll(() => {
  fs.mkdirSync(SCREENSHOT_DIR, { recursive: true });
});

test.afterAll(() => {
  fs.writeFileSync(
    METRICS_FILE,
    JSON.stringify({ generatedAt: new Date().toISOString(), viewports: collectedMetrics }, null, 2),
    'utf8'
  );
});

test.describe('T008 Responsive UI, Per-Line Review Workflow, TC-049/050, L09 Network Guard & I18N-04 IME', () => {
  for (const vp of VIEWPORTS) {
    for (const lang of ['vi', 'ja']) {
      test(`Responsive ${vp.name} (${lang.toUpperCase()}) review state has zero overflow & zero console errors`, async ({
        page,
      }) => {
        const consoleErrors = [];
        const pageErrors = [];
        page.on('console', (msg) => {
          if (msg.type() === 'error') consoleErrors.push(msg.text());
        });
        page.on('pageerror', (err) => pageErrors.push(err.message));

        await page.setViewportSize({ width: vp.width, height: vp.height });
        await page.goto('/job-descriptions?demo=1', { waitUntil: 'networkidle' });

        if (lang === 'ja') {
          await page.getByRole('button', { name: '日本語' }).click();
          await expect(page.locator('html')).toHaveAttribute('lang', 'ja');
        } else {
          await expect(page.locator('html')).toHaveAttribute('lang', 'vi');
        }

        // Dán mẫu T007, tách nháp, xác nhận dòng 1 và bỏ dòng 3 để dựng đúng trạng thái duyệt T008
        await page.getByTestId('demo-load-t007').click();
        await page.getByTestId('jd-submit-btn').click();
        const cards = page.getByTestId('jd-requirement-card');
        await expect(cards).toHaveCount(3);

        await cards.nth(0).getByTestId('jd-req-confirm-btn').click();
        await cards.nth(2).getByTestId('jd-req-remove-btn').click();
        await cards.nth(0).click();
        await expect(page.getByTestId('jd-source-highlight')).toBeVisible();

        const metrics = await page.evaluate(() => {
          const docEl = document.documentElement;
          const bodyStyle = getComputedStyle(document.body);
          const htmlStyle = getComputedStyle(docEl);
          const header = document.querySelector('header');
          return {
            innerWidth: window.innerWidth,
            innerHeight: window.innerHeight,
            clientWidth: docEl.clientWidth,
            scrollWidth: docEl.scrollWidth,
            overflowX: docEl.scrollWidth - docEl.clientWidth,
            htmlOverflowX: htmlStyle.overflowX,
            bodyOverflowX: bodyStyle.overflowX,
            headerHeight: header ? Math.round(header.getBoundingClientRect().height) : 0,
          };
        });

        collectedMetrics.push({ viewport: vp.name, lang, ...metrics });

        expect(metrics.overflowX).toBeLessThanOrEqual(0);
        expect(metrics.htmlOverflowX).not.toBe('hidden');
        expect(metrics.bodyOverflowX).not.toBe('hidden');
        expect(consoleErrors).toEqual([]);
        expect(pageErrors).toEqual([]);

        if (
          (vp.name === 'desktop-1366x650' && lang === 'vi') ||
          (vp.name === 'desktop-1280x620' && lang === 'vi') ||
          (vp.name === 'mobile-390x844' && lang === 'ja') ||
          (vp.name === 'mobile-360x800' && lang === 'ja')
        ) {
          await page.screenshot({
            path: path.join(SCREENSHOT_DIR, `react-T008-${vp.name}-${lang}.png`),
            fullPage: true,
          });
        }
      });
    }
  }

  test('Full T008 review flow (confirm, edit->reconfirm, remove, undo, filters, approve v2, inspect v1) with L09 network & storage isolation', async ({
    page,
  }) => {
    const capturedRequests = [];
    const consoleLogs = [];
    page.on('request', (req) => {
      capturedRequests.push({
        method: req.method(),
        url: req.url(),
        resourceType: req.resourceType(),
        headers: req.headers(),
        postData: req.postData() || '',
      });
    });
    page.on('console', (msg) => consoleLogs.push(msg.text()));

    await page.setViewportSize({ width: 1366, height: 650 });
    await page.goto('/job-descriptions?demo=1', { waitUntil: 'networkidle' });

    await page.getByTestId('demo-load-t007').click();
    await page.getByTestId('jd-submit-btn').click();

    const cards = page.getByTestId('jd-requirement-card');
    await expect(cards).toHaveCount(3);

    // Chưa xử lý dòng nào -> nút Chốt bị khóa (không tự duyệt hay tự bỏ dòng chờ)
    const approveBtn = page.getByTestId('jd-approve-btn');
    await expect(approveBtn).toBeDisabled();
    await expect(page.getByTestId('jd-review-summary')).toContainText('0');

    // 1. Xác nhận dòng 1 (Java MUST), sau đó sửa lại -> PHẢI quay về pending yêu cầu xác nhận lại
    await cards.nth(0).getByTestId('jd-req-confirm-btn').click();
    await expect(cards.nth(0)).toHaveAttribute('data-review-status', 'confirmed');

    await cards.nth(0).getByTestId('jd-req-edit-btn').click();
    await cards.nth(0).getByTestId('jd-req-edit-text').fill('Kiến thức nền tảng về Java (đã rà soát)');
    await cards.nth(0).getByTestId('jd-req-edit-save-btn').click();
    await expect(cards.nth(0)).toHaveAttribute('data-review-status', 'pending');
    await expect(approveBtn).toBeDisabled();

    // Xác nhận lại dòng 1
    await cards.nth(0).getByTestId('jd-req-confirm-btn').click();
    await expect(cards.nth(0)).toHaveAttribute('data-review-status', 'confirmed');

    // 2. Sửa dòng 2 (Spring Boot) từ PREFERRED -> MUST và xác nhận
    await cards.nth(1).getByTestId('jd-req-edit-btn').click();
    await cards.nth(1).getByTestId('jd-req-edit-category').selectOption('MUST');
    await cards.nth(1).getByTestId('jd-req-edit-text').fill('Kinh nghiệm phát triển Spring Boot');
    await cards.nth(1).getByTestId('jd-req-edit-save-btn').click();
    await expect(cards.nth(1)).toHaveAttribute('data-category', 'MUST');
    await cards.nth(1).getByTestId('jd-req-confirm-btn').click();
    await expect(cards.nth(1)).toHaveAttribute('data-review-status', 'confirmed');

    // 3. Bỏ dòng 3 (N2), thử Hoàn tác về pending, rồi Bỏ lại
    await cards.nth(2).getByTestId('jd-req-remove-btn').click();
    await expect(cards.nth(2)).toHaveAttribute('data-review-status', 'removed');
    await cards.nth(2).getByTestId('jd-req-undo-btn').click();
    await expect(cards.nth(2)).toHaveAttribute('data-review-status', 'pending');
    await expect(approveBtn).toBeDisabled();
    await cards.nth(2).getByTestId('jd-req-remove-btn').click();
    await expect(cards.nth(2)).toHaveAttribute('data-review-status', 'removed');

    // 4. Kiểm tra bộ lọc trạng thái (Đã xác nhận = 2, Đã bỏ = 1, Còn chờ = 0)
    await page.getByTestId('jd-review-filter-confirmed').click();
    await expect(page.getByTestId('jd-requirement-card')).toHaveCount(2);
    await page.getByTestId('jd-review-filter-removed').click();
    await expect(page.getByTestId('jd-requirement-card')).toHaveCount(1);
    await page.getByTestId('jd-review-filter-all').click();
    await expect(page.getByTestId('jd-requirement-card')).toHaveCount(3);

    // 5. Hết dòng còn chờ -> chốt phiên bản v2 thành công
    await expect(approveBtn).toBeEnabled();
    await approveBtn.click();

    await expect(page.getByTestId('jd-approve-feedback')).toHaveAttribute('data-feedback-type', 'success');
    await expect(page.getByTestId('jd-status-pill')).toContainText('v2');
    await expect(page.getByTestId('jd-requirement-card')).toHaveCount(2);

    // 6. Xem lại bản cũ v1 trong lịch sử -> vẫn đủ 3 dòng nháp nguyên vẹn (UX-04)
    await page.getByTestId('jd-version-chip-v1').click();
    await expect(page.getByTestId('jd-history-readonly-banner')).toBeVisible();
    await expect(page.getByTestId('jd-requirement-card')).toHaveCount(3);
    await page.getByTestId('jd-back-to-latest-btn').click();
    await expect(page.getByTestId('jd-requirement-card')).toHaveCount(2);

    // 7. L09 kiểm soát mạng & quyền riêng tư trong chế độ demo: 0 API/outbound, 0 storage/log leak
    const isAllowedStatic = (r) => {
      if (r.method !== 'GET') return false;
      try {
        const u = new URL(r.url);
        if (
          u.origin === 'http://localhost:5173' &&
          !u.pathname.startsWith('/api/') &&
          !u.pathname.startsWith('/internal/') &&
          !u.pathname.startsWith('/actuator/')
        ) {
          return true;
        }
        if (u.origin === 'https://fonts.googleapis.com' && r.resourceType === 'stylesheet') return true;
        if (u.origin === 'https://fonts.gstatic.com' && r.resourceType === 'font') return true;
      } catch {
        return false;
      }
      return false;
    };

    expect(capturedRequests.filter((r) => !isAllowedStatic(r))).toEqual([]);
    const needles = ['バックエンド開発インターン', 'Kiến thức nền tảng về Java', 'careers.example.co.jp'];
    const leaked = capturedRequests.filter((r) => {
      const dump = `${r.url}\n${JSON.stringify(r.headers)}\n${r.postData}`;
      return needles.some((n) => dump.includes(n));
    });
    expect(leaked).toEqual([]);

    const storageDump = await page.evaluate(() => ({
      local: JSON.stringify(window.localStorage),
      session: JSON.stringify(window.sessionStorage),
      href: window.location.href,
    }));
    expect(storageDump.local).not.toContain('バックエンド開発インターン');
    expect(storageDump.session).not.toContain('バックエンド開発インターン');
    expect(storageDump.href).not.toContain('バックエンド');
    expect(consoleLogs.join('\n')).not.toContain('バックエンド開発インターン');
  });

  test('TC-050 in T008 review: blocks promoting evidence-less UNCLEAR Japanese level to MUST/PREFERRED and keeps empty quote', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1366, height: 650 });
    await page.goto('/job-descriptions?demo=1', { waitUntil: 'networkidle' });

    await page.getByTestId('jd-textarea').fill(SAMPLE_JD_NO_JLPT);
    await page.getByTestId('jd-permission-checkbox').check();
    await page.getByTestId('jd-submit-btn').click();

    const jpCard = page.locator('[data-testid="jd-requirement-card"][data-skill-code="JAPANESE_LEVEL"]');
    await expect(jpCard).toHaveCount(1);
    await expect(jpCard).toHaveAttribute('data-category', 'UNCLEAR');

    await jpCard.getByTestId('jd-req-edit-btn').click();
    await jpCard.getByTestId('jd-req-edit-category').selectOption('MUST');
    await jpCard.getByTestId('jd-req-edit-save-btn').click();
    await expect(jpCard.getByTestId('jd-req-edit-error')).toBeVisible();

    // Giữ UNCLEAR và xác nhận hợp lệ -> vẫn không tự gán N2 và giữ nguyên không có quote
    await jpCard.getByTestId('jd-req-edit-category').selectOption('UNCLEAR');
    await jpCard.getByTestId('jd-req-edit-save-btn').click();
    await jpCard.getByTestId('jd-req-confirm-btn').click();
    await expect(jpCard).toHaveAttribute('data-review-status', 'confirmed');
    await expect(jpCard.getByTestId('jd-requirement-no-quote')).toBeVisible();
  });

  test('I18N-04 IME during inline requirement edit preserves text, focus, and taskLang/feedbackLang/zone on VI -> JA switch', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1280, height: 620 });
    await page.goto('/job-descriptions?demo=1', { waitUntil: 'networkidle' });

    await page.getByTestId('demo-load-t007').click();
    await page.getByTestId('jd-submit-btn').click();

    const firstCard = page.getByTestId('jd-requirement-card').first();
    await firstCard.getByTestId('jd-req-edit-btn').click();
    const editInput = firstCard.getByTestId('jd-req-edit-text');
    await editInput.click();
    await editInput.fill('Java設計：');

    const cdp = await page.context().newCDPSession(page);
    await cdp.send('Input.imeSetComposition', {
      text: 'よやく',
      selectionStart: 3,
      selectionEnd: 3,
    });

    await page.getByRole('button', { name: '日本語' }).click();
    await expect(editInput).toBeFocused();
    await expect(page.locator('html')).toHaveAttribute('lang', 'vi');

    await cdp.send('Input.insertText', { text: '予約' });

    await expect(page.locator('html')).toHaveAttribute('lang', 'ja');
    await expect(editInput).toHaveValue('Java設計：予約');
    await expect(editInput).toBeFocused();

    const storedPrefs = await page.evaluate((key) => {
      try {
        return JSON.parse(window.localStorage.getItem(key) || '{}');
      } catch {
        return {};
      }
    }, GUEST_PREFERENCES_STORAGE_KEY);
    expect(storedPrefs.uiLang).toBe('ja');
    expect(storedPrefs.taskLang).toBe('ja');
    expect(storedPrefs.feedbackLang).toBe('vi');
    expect(storedPrefs.zone).toBe('Asia/Ho_Chi_Minh');
  });
});
