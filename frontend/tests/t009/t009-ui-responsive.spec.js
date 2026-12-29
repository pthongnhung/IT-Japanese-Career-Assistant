import fs from 'node:fs';
import path from 'node:path';
import { expect, test } from '@playwright/test';
import { GUEST_PREFERENCES_STORAGE_KEY } from '../../src/services/preferencesStorage.js';
import { SAMPLE_JD_T009_TC051 } from '../../src/utils/jdMatching.js';

const VIEWPORTS = [
  { name: 'desktop-1280x620', width: 1280, height: 620, capture: 'vi' },
  { name: 'desktop-1366x650', width: 1366, height: 650, capture: 'vi' },
  { name: 'tablet-768x1024', width: 768, height: 1024, capture: null },
  { name: 'mobile-390x844', width: 390, height: 844, capture: 'ja' },
  { name: 'mobile-360x800', width: 360, height: 800, capture: 'ja' },
];

const OUT_DIR = path.resolve(process.cwd(), '../docs/ijca/testing/T009');
const SCREENSHOT_DIR = path.join(OUT_DIR, 'screenshots');
const collectedMetrics = [];

async function extractApproveAndMatchTc051(page) {
  await page.getByTestId('jd-textarea').fill(SAMPLE_JD_T009_TC051);
  await page.getByTestId('jd-permission-checkbox').check();
  await page.getByTestId('jd-submit-btn').click();

  const cards = page.getByTestId('jd-requirement-card');
  await expect(cards.first()).toBeVisible();

  const count = await cards.count();
  for (let i = 0; i < count; i += 1) {
    const confirmBtn = cards.nth(i).getByTestId('jd-req-confirm-btn');
    if (await confirmBtn.isVisible()) {
      await confirmBtn.click();
    }
  }

  await page.getByTestId('jd-approve-btn').click();
  await expect(page.getByTestId('jd-match-panel')).toBeVisible();
  await page.getByTestId('jd-match-btn').click();
  await expect(page.getByTestId('jd-match-summary-card')).toBeVisible();
}

test.describe('T009 Responsive UI, TC-051/TC-052, BR-033, L09 Isolation & I18N-04 IME', () => {
  test.beforeAll(() => {
    fs.mkdirSync(SCREENSHOT_DIR, { recursive: true });
  });

  test.afterAll(() => {
    fs.mkdirSync(OUT_DIR, { recursive: true });
    fs.writeFileSync(
      path.join(OUT_DIR, 'metrics.json'),
      JSON.stringify({ generatedAt: new Date().toISOString(), viewports: collectedMetrics }, null, 2),
      'utf8'
    );
  });

  for (const vp of VIEWPORTS) {
    for (const lang of ['vi', 'ja']) {
      test(`Responsive ${vp.name} (${lang.toUpperCase()}) matching state has zero overflow, correct locale % & zero console errors`, async ({
        page,
      }) => {
        const consoleErrors = [];
        page.on('console', (msg) => {
          if (msg.type() === 'error') consoleErrors.push(msg.text());
        });
        page.on('pageerror', (err) => consoleErrors.push(err.message));

        await page.setViewportSize({ width: vp.width, height: vp.height });
        await page.goto('/job-descriptions?demo=1', { waitUntil: 'networkidle' });

        if (lang === 'ja') {
          await page.getByRole('button', { name: '日本語' }).click();
          await expect(page.locator('html')).toHaveAttribute('lang', 'ja');
        } else {
          await expect(page.locator('html')).toHaveAttribute('lang', 'vi');
        }

        await extractApproveAndMatchTc051(page);

        // TC-051: 2.5 / 3 -> 83,3% (VI) và 83.3% (JA)
        const expectedScore = lang === 'ja' ? '83.3%' : '83,3%';
        await expect(page.getByTestId('jd-match-score')).toHaveText(expectedScore);
        await expect(page.getByTestId('jd-match-disclaimer')).toBeVisible();

        const metrics = await page.evaluate(() => {
          const htmlStyle = window.getComputedStyle(document.documentElement);
          const bodyStyle = window.getComputedStyle(document.body);
          const header = document.querySelector('header');
          return {
            innerWidth: window.innerWidth,
            innerHeight: window.innerHeight,
            clientWidth: document.documentElement.clientWidth,
            scrollWidth: document.documentElement.scrollWidth,
            overflowX: Math.max(0, document.documentElement.scrollWidth - document.documentElement.clientWidth),
            htmlOverflowX: htmlStyle.overflowX,
            bodyOverflowX: bodyStyle.overflowX,
            headerHeight: header ? Math.round(header.getBoundingClientRect().height) : 0,
          };
        });

        collectedMetrics.push({ viewport: vp.name, lang, ...metrics });

        expect(metrics.overflowX).toBe(0);
        expect(metrics.htmlOverflowX).not.toBe('hidden');
        expect(metrics.bodyOverflowX).not.toBe('hidden');
        expect(consoleErrors).toEqual([]);

        if (vp.capture === lang) {
          await page.getByTestId('jd-match-panel').scrollIntoViewIfNeeded();
          await page.screenshot({
            path: path.join(SCREENSHOT_DIR, `react-T009-${vp.name}-${lang}.png`),
            fullPage: true,
          });
        }
      });
    }
  }

  test('TC-051, TC-052 (N/A never 0%), 0% clear missing, BR-033 stale/deleted hiding & L09 network/storage isolation', async ({
    page,
  }) => {
    const observedRequests = [];
    const consoleLogs = [];
    page.on('request', (req) => {
      observedRequests.push({
        method: req.method(),
        url: req.url(),
        postData: req.postData() || '',
      });
    });
    page.on('console', (msg) => consoleLogs.push(msg.text()));

    await page.setViewportSize({ width: 1366, height: 650 });
    await page.goto('/job-descriptions?demo=1', { waitUntil: 'networkidle' });

    await extractApproveAndMatchTc051(page);

    // 1. TC-051 (VI -> 83,3%, 2,5 / 3; chuyển sang JA -> 83.3%, 2.5 / 3 không mất kết quả)
    await expect(page.getByTestId('jd-match-score')).toHaveText('83,3%');
    await expect(page.getByTestId('jd-match-fraction')).toContainText('2,5 / 3');
    await expect(page.getByTestId('jd-match-matched-part').first()).toContainText('SELECT');
    await expect(page.getByTestId('jd-match-missing-part').first()).toContainText('JOIN');

    await page.getByRole('button', { name: '日本語' }).click();
    await expect(page.locator('html')).toHaveAttribute('lang', 'ja');
    await expect(page.getByTestId('jd-match-score')).toHaveText('83.3%');
    await expect(page.getByTestId('jd-match-fraction')).toContainText('2.5 / 3');

    await page.getByRole('button', { name: 'Tiếng Việt' }).click();
    await expect(page.locator('html')).toHaveAttribute('lang', 'vi');
    await expect(page.getByTestId('jd-match-score')).toHaveText('83,3%');

    // 2. BR-033: Nguồn thay đổi -> hiện cảnh báo kết quả cũ & yêu cầu chạy lại
    await page.getByTestId('jd-demo-simulate-stale-btn').click();
    await expect(page.getByTestId('jd-match-stale-banner')).toBeVisible();
    await expect(page.getByTestId('jd-match-stale-banner')).toHaveAttribute('data-source-deleted', 'false');

    // 3. BR-033: Nguồn bị xóa -> ẩn bằng chứng phụ thuộc & báo sourceDeleted
    await page.getByTestId('jd-demo-simulate-delete-btn').click();
    await expect(page.getByTestId('jd-match-stale-banner')).toHaveAttribute('data-source-deleted', 'true');
    await expect(page.getByTestId('jd-match-hidden-note').first()).toBeVisible();

    // 4. Hồ sơ trống với yêu cầu rõ ràng -> 0,0% (không phải N/A)
    await page.getByTestId('jd-demo-profile-select').selectOption('empty');
    await page.getByTestId('jd-match-btn').click();
    await expect(page.getByTestId('jd-match-score')).toHaveText('0,0%');
    await expect(page.getByTestId('jd-match-na-card')).toHaveCount(0);

    // 5. TC-052: Chốt phiên bản v3 CHỈ giữ lại mục UNCLEAR -> hiển thị N/A (tuyệt đối không 0%) kèm câu hỏi xác minh
    const cards = page.getByTestId('jd-requirement-card');
    const cardCount = await cards.count();
    for (let i = 0; i < cardCount; i += 1) {
      const cat = await cards.nth(i).getAttribute('data-category');
      if (cat !== 'UNCLEAR') {
        await cards.nth(i).getByTestId('jd-req-remove-btn').click();
      }
    }
    await page.getByTestId('jd-approve-btn').click();
    // Sau khi chốt v3, kết quả đối chiếu cũ của v2 phải báo stale theo BR-033
    await expect(page.getByTestId('jd-match-stale-banner')).toBeVisible();

    await page.getByTestId('jd-match-btn').click();
    await expect(page.getByTestId('jd-match-score')).toHaveText('N/A');
    await expect(page.getByTestId('jd-match-na-card')).toBeVisible();
    await expect(page.getByTestId('jd-match-question').first()).toBeVisible();

    // 6. L09 kiểm soát mạng & cô lập bộ nhớ: 0 lệnh POST/PUT API, 0 rò rỉ JD trong storage/URL/console
    const apiRequests = observedRequests.filter((r) => r.url.includes('/api/v1/'));
    expect(apiRequests).toEqual([]);
    const jdLeakRequests = observedRequests.filter((r) => r.postData.includes('Javaの基礎知識'));
    expect(jdLeakRequests).toEqual([]);

    const storageAudit = await page.evaluate(() => {
      const ls = Object.entries(localStorage).map(([k, v]) => `${k}=${v}`).join('\n');
      const ss = Object.entries(sessionStorage).map(([k, v]) => `${k}=${v}`).join('\n');
      return { ls, ss, href: window.location.href };
    });
    expect(storageAudit.ls).not.toContain('Javaの基礎知識');
    expect(storageAudit.ls).not.toContain('demo-match-');
    expect(storageAudit.ss).not.toContain('Javaの基礎知識');
    expect(storageAudit.href).not.toContain('Java');
    expect(consoleLogs.join('\n')).not.toContain('Javaの基礎知識');
  });

  test('I18N-04: Japanese IME composition while match panel is open preserves text, focus, match result & taskLang/feedbackLang/zone', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1366, height: 650 });
    await page.goto('/job-descriptions?demo=1', { waitUntil: 'networkidle' });

    await extractApproveAndMatchTc051(page);
    await expect(page.getByTestId('jd-match-score')).toHaveText('83,3%');

    const firstCard = page.getByTestId('jd-requirement-card').first();
    await firstCard.getByTestId('jd-req-edit-btn').click();
    const editInput = firstCard.getByTestId('jd-req-edit-text');
    await editInput.click();
    await editInput.fill('Java経験');

    const cdp = await page.context().newCDPSession(page);
    await cdp.send('Input.imeSetComposition', {
      text: 'よやく',
      selectionStart: 3,
      selectionEnd: 3,
    });

    await page.getByRole('button', { name: '日本語' }).click();
    // Trong lúc đang ghép IME, chưa đổi ngôn ngữ UI để tránh ngắt IME
    await expect(page.locator('html')).toHaveAttribute('lang', 'vi');

    await cdp.send('Input.insertText', { text: '予約' });
    await expect(page.locator('html')).toHaveAttribute('lang', 'ja');
    await expect(editInput).toBeFocused();
    await expect(editInput).toHaveValue('Java経験予約');
    await expect(page.getByTestId('jd-match-score')).toHaveText('83.3%');

    const savedPrefs = await page.evaluate((key) => {
      const raw = localStorage.getItem(key);
      return raw ? JSON.parse(raw) : null;
    }, GUEST_PREFERENCES_STORAGE_KEY);
    expect(savedPrefs).toMatchObject({
      uiLang: 'ja',
      taskLang: 'ja',
      feedbackLang: 'vi',
      zone: 'Asia/Ho_Chi_Minh',
    });
  });
});
