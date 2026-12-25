import { expect, test } from '@playwright/test';
import fs from 'node:fs';
import path from 'node:path';

const SCREENSHOTS_DIR = path.resolve(process.cwd(), '../docs/ijca/testing/T006/screenshots');
const METRICS_FILE = path.resolve(process.cwd(), '../docs/ijca/testing/T006/metrics.json');

fs.mkdirSync(SCREENSHOTS_DIR, { recursive: true });

const metricsData = {
  generatedAt: new Date().toISOString(),
  viewports: [],
  scenarios: [],
};

function saveMetrics() {
  fs.mkdirSync(path.dirname(METRICS_FILE), { recursive: true });
  fs.writeFileSync(METRICS_FILE, JSON.stringify(metricsData, null, 2));
}

const VIEWPORTS = [
  { id: 'desktop-1366x650', width: 1366, height: 650, isMobile: false },
  { id: 'desktop-1280x620', width: 1280, height: 620, isMobile: false },
  { id: 'tablet-768x1024', width: 768, height: 1024, isMobile: false },
  { id: 'mobile-390x844', width: 390, height: 844, isMobile: true },
  { id: 'mobile-360x800', width: 360, height: 800, isMobile: true },
];

test.describe('T006 Responsive Matrix (Desktop, Tablet, Mobile × VI/JA)', () => {
  for (const vp of VIEWPORTS) {
    for (const lang of ['vi', 'ja']) {
      test(`${vp.id} (${lang.toUpperCase()}) has zero horizontal overflow, clean header & zero console errors`, async ({
        page,
      }) => {
        await page.setViewportSize({ width: vp.width, height: vp.height });
        await page.addInitScript((initialLang) => {
          window.localStorage.setItem(
            'ijca.guest.preferences.v1',
            JSON.stringify({
              uiLang: initialLang,
              taskLang: 'ja',
              feedbackLang: 'vi',
              zone: 'Asia/Ho_Chi_Minh',
            })
          );
          window.sessionStorage.clear();
        }, lang);

        const consoleErrors = [];
        const pageErrors = [];
        const profilePutCalls = [];
        page.on('console', (msg) => {
          if (msg.type() === 'error') consoleErrors.push(msg.text());
        });
        page.on('pageerror', (err) => pageErrors.push(String(err)));
        page.on('request', (req) => {
          if (req.url().includes('/api/v1/me/profile') && req.method() === 'PUT') {
            profilePutCalls.push(req.url());
          }
        });

        await page.goto('/profile?demo=1', { waitUntil: 'networkidle' });
        await expect(page.getByTestId('profile-page-heading')).toBeVisible();
        await expect(page.getByTestId('projects-list')).toBeVisible();

        const measure = await page.evaluate(() => {
          const htmlStyle = getComputedStyle(document.documentElement);
          const bodyStyle = getComputedStyle(document.body);
          const docScrollWidth = document.documentElement.scrollWidth;
          const docClientWidth = document.documentElement.clientWidth;
          const brandEl = document.querySelector('header span');
          const brandTruncated = brandEl
            ? brandEl.scrollWidth > brandEl.clientWidth + 1
            : false;
          return {
            overflowXHtml: htmlStyle.overflowX,
            overflowXBody: bodyStyle.overflowX,
            docScrollWidth,
            docClientWidth,
            hasHorizontalOverflow: docScrollWidth > docClientWidth,
            brandTruncated,
          };
        });

        expect(measure.overflowXHtml).not.toBe('hidden');
        expect(measure.overflowXBody).not.toBe('hidden');
        expect(measure.hasHorizontalOverflow).toBe(false);
        expect(measure.brandTruncated).toBe(false);
        expect(consoleErrors).toEqual([]);
        expect(pageErrors).toEqual([]);
        expect(profilePutCalls).toEqual([]);

        if (vp.id === 'desktop-1366x650' && lang === 'vi') {
          await page.screenshot({
            path: path.join(SCREENSHOTS_DIR, 'react-T006-desktop-1366x650-vi.png'),
            fullPage: true,
          });
        }
        if (vp.id === 'mobile-390x844' && lang === 'ja') {
          await page.screenshot({
            path: path.join(SCREENSHOTS_DIR, 'react-T006-mobile-390x844-ja.png'),
            fullPage: true,
          });
        }

        metricsData.viewports.push({
          id: `${vp.id}-${lang}`,
          viewport: `${vp.width}x${vp.height}`,
          lang,
          ...measure,
          status: 'PASS',
        });
        saveMetrics();
      });
    }
  }
});

test.describe('T006 Flows: T005 Skip -> T006, TC-023, TC-024, Validation, Contradictions & I18N-04 IME', () => {
  test('T005 Skip navigates cleanly to T006; TC-023 & TC-024 verified in DEV demo with reload persistence', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1366, height: 650 });
    await page.addInitScript(() => {
      window.localStorage.clear();
    });

    // 1. Từ T005 bấm "Bỏ qua lúc này" -> thấy skip-notice -> bấm "Nhập hồ sơ & dự án" sang /profile?demo=1
    await page.goto('/onboarding/target?demo=1', { waitUntil: 'networkidle' });
    await page.getByTestId('step1-skip-btn').click();
    await expect(page.getByTestId('skip-notice')).toBeVisible();
    await page.getByTestId('skip-go-to-profile-btn').click();
    await expect(page).toHaveURL(/\/profile\?demo=1/);
    await expect(page.getByTestId('profile-demo-banner')).toBeVisible();

    // 2. TC-023: Thêm dự án nhóm mới với vai trò Backend -> lưu phiên bản v2 -> tải lại trang mở đúng dự án & không sinh kinh nghiệm đi làm
    await page.getByTestId('project-name-input').fill('API Quản lý đơn ứng tuyển');
    await page.getByTestId('project-category-TEAM').click();
    await page.getByTestId('project-team-size-input').fill('3');
    await page.getByTestId('project-role-input').fill('Backend Developer');
    await page.getByTestId('project-start-date-input').fill('2026-01');
    await page.getByTestId('project-end-date-input').fill('2026-03');
    await page
      .getByTestId('project-contribution-input')
      .fill('Xây dựng module theo dõi đơn ứng tuyển bằng Spring Boot và PostgreSQL.');
    await page.getByTestId('project-evidence-input').fill('https://github.com/example/tracker-api');
    await page.getByTestId('project-confirm-checkbox').check();
    await page.getByTestId('project-submit-btn').click();

    await expect(page.getByTestId('projects-list')).toContainText('API Quản lý đơn ứng tuyển');
    await page.getByTestId('profile-save-version-btn').click();
    await expect(page.getByTestId('profile-version-badge')).toContainText('v2');

    // Tải lại trang -> xác nhận mở lại đúng dự án đã lưu trong phiên DEV demo
    await page.reload({ waitUntil: 'networkidle' });
    await expect(page.getByTestId('profile-version-badge')).toContainText('v2');
    await expect(page.getByTestId('projects-list')).toContainText('API Quản lý đơn ứng tuyển');

    // Tab Kinh nghiệm đi làm vẫn trống (TC-023: không sinh lịch sử đi làm từ dự án nhóm)
    await page.getByTestId('profile-tab-experience').click();
    await expect(page.getByTestId('work-experience-empty')).toBeVisible();

    // 3. TC-024: Tab Dữ kiện đã đạt KHÔNG chứa JLPT N3 (AWAITING_RESULT), chỉ chứa TOEIC 780 (ACHIEVED)
    await page.getByTestId('profile-tab-achieved').click();
    await expect(page.getByTestId('achieved-excluded-certs-notice')).toBeVisible();
    await expect(page.getByTestId('achieved-certs-box')).toContainText('TOEIC 780');
    await expect(page.getByTestId('achieved-certs-box')).not.toContainText('JLPT N3');
    await expect(page.getByTestId('achieved-work-box')).toContainText('Không có lịch sử đi làm');

    metricsData.scenarios.push({ id: 't005-skip-tc023-tc024-demo-reload', status: 'PASS' });
    saveMetrics();
  });

  test('Validation (HTTPS URL, endDate < startDate), Contradictions & I18N-04 Japanese IME mid-composition preserve draft', async ({
    page,
    context,
  }) => {
    await page.setViewportSize({ width: 1366, height: 650 });
    await page.addInitScript(() => {
      window.localStorage.setItem(
        'ijca.guest.preferences.v1',
        JSON.stringify({
          uiLang: 'vi',
          taskLang: 'ja',
          feedbackLang: 'vi',
          zone: 'Asia/Ho_Chi_Minh',
        })
      );
      window.sessionStorage.clear();
    });

    await page.goto('/profile', { waitUntil: 'networkidle' });

    // 1. Validation lỗi: URL http:// và endDate < startDate
    await page.getByTestId('project-name-input').fill('Dự án kiểm tra lỗi');
    await page.getByTestId('project-contribution-input').fill('Kiểm tra hợp lệ dữ kiện.');
    await page.getByTestId('project-start-date-input').fill('2025-12');
    await page.getByTestId('project-end-date-input').fill('2025-09');
    await page.getByTestId('project-evidence-input').fill('http://not-https.example.com');
    await page.getByTestId('project-submit-btn').click();

    await expect(page.getByTestId('project-end-date-error')).toBeVisible();
    await expect(page.getByTestId('project-evidence-error')).toBeVisible();

    // 2. Contradiction: dự án PERSONAL nhưng teamSize = 3
    await page.getByTestId('project-category-PERSONAL').click();
    await page.getByTestId('project-team-size-input').fill('3');
    await page.getByTestId('project-end-date-input').fill('2026-01');
    await page.getByTestId('project-evidence-input').fill('https://github.com/example/valid');
    await page.getByTestId('project-submit-btn').click();
    await expect(page.getByTestId('profile-contradictions-banner')).toBeVisible();

    // 3. I18N-04 Japanese IME mid-composition khi đổi VI -> JA giữ nguyên bản nháp, focus và không đổi taskLang/feedbackLang/zone
    const contribInput = page.getByTestId('project-contribution-input');
    await contribInput.click();
    await contribInput.fill('API設計: ');

    const cdp = await context.newCDPSession(page);
    await cdp.send('Input.imeSetComposition', {
      text: 'よやく',
      selectionStart: 3,
      selectionEnd: 3,
    });

    // Yêu cầu đổi sang tiếng Nhật trong lúc đang ghép IME
    await page.getByRole('button', { name: '日本語' }).click();
    // Trong lúc chưa compositionend, vẫn giữ ngôn ngữ VI để không gián đoạn bộ gõ
    await expect(page.locator('html')).toHaveAttribute('lang', 'vi');

    // Kết thúc ghép IME thành 予約
    await cdp.send('Input.insertText', { text: '予約' });

    await expect(page.locator('html')).toHaveAttribute('lang', 'ja');
    await expect(contribInput).toHaveValue('API設計: 予約');

    const storedPrefs = await page.evaluate(() =>
      JSON.parse(window.localStorage.getItem('ijca.guest.preferences.v1') || '{}')
    );
    expect(storedPrefs.uiLang).toBe('ja');
    expect(storedPrefs.taskLang).toBe('ja');
    expect(storedPrefs.feedbackLang).toBe('vi');
    expect(storedPrefs.zone).toBe('Asia/Ho_Chi_Minh');

    metricsData.scenarios.push({ id: 'validation-contradictions-i18n04-ime', status: 'PASS' });
    saveMetrics();
  });
});
