import fs from 'node:fs';
import path from 'node:path';
import { expect, test } from '@playwright/test';

const OUTPUT_DIR = path.resolve(process.cwd(), '../docs/ijca/testing/T005C');
const SCREENSHOTS_DIR = path.join(OUTPUT_DIR, 'screenshots');
const METRICS_FILE = path.join(OUTPUT_DIR, 'metrics.json');

const VI_SAMPLE_GOAL = 'Chuẩn bị phỏng vấn Backend Intern bằng tiếng Nhật.';
const JA_SAMPLE_GOAL = 'バックエンド開発のインターンに応募するため、日本語での面接を練習したいです。';

const VIEWPORTS = [
  { group: 'mobile', width: 360, height: 800 },
  { group: 'mobile', width: 390, height: 844 },
  { group: 'mobile', width: 430, height: 932 },
  { group: 'tablet', width: 768, height: 1024 },
  { group: 'desktop', width: 1280, height: 620 },
  { group: 'desktop', width: 1366, height: 650 },
  { group: 'desktop', width: 1536, height: 730 },
  { group: 'desktop', width: 1920, height: 1080 },
];

function persistMetric(section, entry) {
  fs.mkdirSync(OUTPUT_DIR, { recursive: true });
  let current = {
    generatedAt: new Date().toISOString(),
    viewports: [],
    uiScenarios: [],
    contractScenarios: [],
  };
  if (fs.existsSync(METRICS_FILE)) {
    try {
      const parsed = JSON.parse(fs.readFileSync(METRICS_FILE, 'utf8'));
      current = {
        ...current,
        ...parsed,
        viewports: Array.isArray(parsed.viewports) ? parsed.viewports : [],
        uiScenarios: Array.isArray(parsed.uiScenarios) ? parsed.uiScenarios : [],
        contractScenarios: Array.isArray(parsed.contractScenarios) ? parsed.contractScenarios : [],
      };
    } catch {
      // reset if corrupted
    }
  }
  current.generatedAt = new Date().toISOString();
  current[section] = current[section].filter((item) => item.id !== entry.id);
  current[section].push(entry);
  fs.writeFileSync(METRICS_FILE, JSON.stringify(current, null, 2), 'utf8');
}

async function measureLayout(page, primaryBtnTestId) {
  return page.evaluate((btnId) => {
    const htmlStyle = window.getComputedStyle(document.documentElement);
    const bodyStyle = window.getComputedStyle(document.body);
    const docScrollWidth = document.documentElement.scrollWidth;
    const docClientWidth = document.documentElement.clientWidth;
    const innerHeight = window.innerHeight;
    const scrollY = window.scrollY;

    const btn = document.querySelector(`[data-testid="${btnId}"]`);
    const btnRect = btn ? btn.getBoundingClientRect() : null;

    const progress = document.querySelector('[data-testid="career-target-progress"]');
    const progressRect = progress ? progress.getBoundingClientRect() : null;

    const header = document.querySelector('header');
    const brandSpan = header ? header.querySelectorAll('span')[1] : null;
    const brandRect = brandSpan ? brandSpan.getBoundingClientRect() : null;

    const n3 = document.querySelector('[data-testid="jp-option-N3"]');
    const n2 = document.querySelector('[data-testid="jp-option-N2"]');
    const n1 = document.querySelector('[data-testid="jp-option-N1"]');
    const jpRow2Aligned =
      n3 && n2 && n1
        ? Math.abs(n3.getBoundingClientRect().top - n1.getBoundingClientRect().top) <= 4 &&
          Math.abs(n2.getBoundingClientRect().top - n1.getBoundingClientRect().top) <= 4
        : null;

    const interactiveBtns = Array.from(
      document.querySelectorAll(
        'header button, [data-testid="career-target-card"] button[role="radio"], [data-testid="role-combobox-trigger"], [data-testid="step1-review-btn"], [data-testid="step1-skip-btn"], [data-testid="step2-save-btn"], [data-testid="step2-edit-btn"]'
      )
    );
    const minTouchHeight = interactiveBtns.reduce(
      (min, el) => Math.min(min, Math.round(el.getBoundingClientRect().height)),
      999
    );

    return {
      overflowXHtml: htmlStyle.overflowX,
      overflowXBody: bodyStyle.overflowX,
      docScrollWidth,
      docClientWidth,
      hasHorizontalOverflow: docScrollWidth > docClientWidth,
      innerHeight,
      scrollY,
      primaryBtnBottom: btnRect ? Math.round(btnRect.bottom) : null,
      primaryBtnVisibleAboveFold: btnRect ? btnRect.bottom <= innerHeight + 1 : false,
      progressBox: progressRect
        ? {
            x: Math.round(progressRect.x),
            y: Math.round(progressRect.y),
            width: Math.round(progressRect.width),
          }
        : null,
      headerHeight: header ? Math.round(header.getBoundingClientRect().height) : null,
      brandTruncated: brandSpan ? brandSpan.scrollWidth > brandSpan.clientWidth + 1 : false,
      brandLinesApprox: brandRect ? Math.round(brandRect.height / 16) : null,
      jpRow2Aligned,
      minTouchHeight,
    };
  }, primaryBtnTestId);
}

test.describe('T005C Responsive Matrix (8 Viewports × VI & JA × Step 1 & Step 2)', () => {
  test.beforeAll(() => {
    fs.mkdirSync(SCREENSHOTS_DIR, { recursive: true });
  });

  for (const vp of VIEWPORTS) {
    for (const lang of ['vi', 'ja']) {
      test(`${vp.group.toUpperCase()} ${vp.width}x${vp.height} [${lang.toUpperCase()}] — Step 1 & Step 2 layout, overflow, CTA visibility & progress alignment`, async ({
        page,
      }) => {
        await page.setViewportSize({ width: vp.width, height: vp.height });
        await page.addInitScript(() => window.localStorage.clear());

        const consoleErrors = [];
        const pageErrors = [];
        const targetApiCalls = [];
        page.on('console', (msg) => {
          if (msg.type() === 'error') consoleErrors.push(msg.text());
        });
        page.on('pageerror', (err) => pageErrors.push(err.message));
        page.on('request', (req) => {
          if (req.url().includes('/api/v1/me/target')) {
            targetApiCalls.push(`${req.method()} ${req.url()}`);
          }
        });

        await page.goto('/onboarding/target', { waitUntil: 'networkidle' });

        if (lang === 'ja') {
          await page.getByRole('button', { name: '日本語' }).click();
          await expect(page.locator('html')).toHaveAttribute('lang', 'ja');
          await expect(page.getByRole('heading', { level: 1 })).toHaveText('応募目標の設定');
        } else {
          await expect(page.getByRole('heading', { level: 1 })).toHaveText('Mục tiêu ứng tuyển');
        }

        // Đo trạng thái trống lần đầu tại scrollY = 0
        const emptyStep1Metrics = await measureLayout(page, 'step1-review-btn');
        expect(emptyStep1Metrics.overflowXHtml).not.toBe('hidden');
        expect(emptyStep1Metrics.overflowXBody).not.toBe('hidden');
        expect(emptyStep1Metrics.hasHorizontalOverflow).toBe(false);
        expect(emptyStep1Metrics.brandTruncated).toBe(false);

        if (vp.width >= 1280) {
          // Tinh chỉnh laptop: không để N1 lẻ 1 dòng và hiển thị đầy đủ nút chính ở 1366×650 & 1280×620
          expect(emptyStep1Metrics.jpRow2Aligned).toBe(true);
          expect(emptyStep1Metrics.primaryBtnVisibleAboveFold).toBe(true);
        }
        if (vp.group === 'mobile') {
          expect(emptyStep1Metrics.minTouchHeight).toBeGreaterThanOrEqual(44);
        }

        // Điền ví dụ chuẩn (VI: 50/500, JA: 38/500)
        await page.getByTestId('role-combobox-trigger').click();
        await page.getByTestId('role-search-input').fill(lang === 'ja' ? 'バックエンド' : 'Backend');
        const expectedRoleOption = lang === 'ja' ? 'バックエンドエンジニア' : 'Backend Developer';
        await page.getByRole('option', { name: expectedRoleOption }).click();
        await page.getByTestId('level-option-INTERN').click();
        await page.getByTestId('jp-option-N4').click();

        const sampleGoal = lang === 'ja' ? JA_SAMPLE_GOAL : VI_SAMPLE_GOAL;
        await page.getByTestId('goal-textarea').fill(sampleGoal);
        await expect(page.getByTestId('goal-counter')).toHaveText(
          lang === 'ja' ? '38/500' : '50/500'
        );

        await page.evaluate(() => window.scrollTo(0, 0));
        const filledStep1Metrics = await measureLayout(page, 'step1-review-btn');
        expect(filledStep1Metrics.hasHorizontalOverflow).toBe(false);
        if (vp.width >= 1280) {
          expect(filledStep1Metrics.primaryBtnVisibleAboveFold).toBe(true);
        }

        // Chụp ảnh React thực tế cho các kích thước tham chiếu (tương ứng Stitch A, C và bổ sung 1280/360)
        if (vp.width === 1366 && vp.height === 650 && lang === 'vi') {
          await page.screenshot({
            path: path.join(SCREENSHOTS_DIR, 'react-A-form-desktop-1366x650-vi.png'),
            fullPage: false,
          });
        } else if (vp.width === 390 && vp.height === 844 && lang === 'ja') {
          await page.screenshot({
            path: path.join(SCREENSHOTS_DIR, 'react-C-form-mobile-390x844-ja.png'),
            fullPage: true,
          });
        } else if (vp.width === 1280 && vp.height === 620 && lang === 'vi') {
          await page.screenshot({
            path: path.join(SCREENSHOTS_DIR, 'react-desktop-1280x620-vi.png'),
            fullPage: false,
          });
        } else if (vp.width === 360 && vp.height === 800 && lang === 'ja') {
          await page.screenshot({
            path: path.join(SCREENSHOTS_DIR, 'react-mobile-360x800-ja.png'),
            fullPage: true,
          });
        }

        // Chuyển sang Bước 2 (Xem lại)
        await page.getByTestId('step1-review-btn').click();
        await expect(page.getByTestId('career-target-step2-review')).toBeVisible();
        await expect(page.getByRole('heading', { level: 1 })).toHaveText(
          lang === 'ja' ? '応募目標の確認' : 'Xác nhận mục tiêu'
        );

        await page.evaluate(() => window.scrollTo(0, 0));
        const step2Metrics = await measureLayout(page, 'step2-save-btn');
        expect(step2Metrics.hasHorizontalOverflow).toBe(false);
        expect(step2Metrics.brandTruncated).toBe(false);

        // Thanh tiến trình 2 đoạn ngang PHẢI giữ nguyên vị trí X, Y và chiều rộng giữa Bước 1 và Bước 2
        expect(Math.abs(step2Metrics.progressBox.x - filledStep1Metrics.progressBox.x)).toBeLessThanOrEqual(1);
        expect(Math.abs(step2Metrics.progressBox.y - filledStep1Metrics.progressBox.y)).toBeLessThanOrEqual(1);
        expect(Math.abs(step2Metrics.progressBox.width - filledStep1Metrics.progressBox.width)).toBeLessThanOrEqual(1);

        if (vp.width >= 1280) {
          expect(step2Metrics.primaryBtnVisibleAboveFold).toBe(true);
        }
        if (vp.group === 'mobile') {
          expect(step2Metrics.minTouchHeight).toBeGreaterThanOrEqual(44);
        }

        if (vp.width === 1366 && vp.height === 650 && lang === 'vi') {
          await page.screenshot({
            path: path.join(SCREENSHOTS_DIR, 'react-B-review-desktop-1366x650-vi.png'),
            fullPage: false,
          });
        } else if (vp.width === 390 && vp.height === 844 && lang === 'ja') {
          await page.screenshot({
            path: path.join(SCREENSHOTS_DIR, 'react-D-review-mobile-390x844-ja.png'),
            fullPage: true,
          });
        }

        expect(consoleErrors).toEqual([]);
        expect(pageErrors).toEqual([]);
        expect(targetApiCalls).toEqual([]);

        persistMetric('viewports', {
          id: `${vp.group}-${vp.width}x${vp.height}-${lang}`,
          viewport: `${vp.width}x${vp.height}`,
          lang,
          emptyStep1: emptyStep1Metrics,
          filledStep1: filledStep1Metrics,
          step2: step2Metrics,
          status: 'PASS',
        });
      });
    }
  }
});

test.describe('T005C UI Flows, Validation, Unicode Boundaries, Skip/Edit, Keyboard & I18N-04 IME', () => {
  test('Empty first load, missing roleCode focuses combobox with profile.target.required (VI/JA), search without select, no-match & no technical codes', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1366, height: 650 });
    await page.addInitScript(() => window.localStorage.clear());

    const targetApiCalls = [];
    page.on('request', (req) => {
      if (req.url().includes('/api/v1/me/target')) {
        targetApiCalls.push(`${req.method()} ${req.url()}`);
      }
    });

    await page.goto('/onboarding/target', { waitUntil: 'networkidle' });

    // 1. Lần đầu để trống hoàn toàn, không chọn sẵn đáp án minh họa
    await expect(page.getByTestId('goal-counter')).toHaveText('0/500');
    await expect(page.getByTestId('level-option-INTERN')).toHaveAttribute('aria-checked', 'false');
    await expect(page.getByTestId('jp-option-NONE')).toHaveAttribute('aria-checked', 'false');
    await expect(page.getByTestId('jp-option-N4')).toHaveAttribute('aria-checked', 'false');

    // 2. Mở danh sách vị trí: không lộ mã BACKEND / QA_QC; tìm không thấy -> hiện trạng thái trống
    await page.getByTestId('role-combobox-trigger').click();
    const dropdownText = await page.getByTestId('role-combobox-dropdown').textContent();
    expect(dropdownText).toContain('Backend Developer');
    expect(dropdownText).not.toContain('BACKEND');
    expect(dropdownText).not.toContain('QA_QC');

    // Gõ từ khóa không khớp
    await page.getByTestId('role-search-input').fill('khong-ton-tai-xyz');
    await expect(page.getByTestId('role-no-match')).toContainText('Không tìm thấy vị trí phù hợp.');

    // Gõ từ khóa khớp ("Backend") nhưng đóng ra ngoài KHÔNG bấm chọn -> không được coi là đã chọn
    await page.getByTestId('role-search-input').fill('Backend');
    await page.keyboard.press('Escape');

    // Điền 3 trường còn lại nhưng vẫn thiếu roleCode -> bấm Xem lại
    await page.getByTestId('level-option-INTERN').click();
    await page.getByTestId('jp-option-NONE').click(); // NONE hợp lệ, khác chưa chọn
    await page.getByTestId('goal-textarea').fill(VI_SAMPLE_GOAL);
    await page.getByTestId('step1-review-btn').click();

    // Phải ở lại Bước 1, focus về ô chọn vị trí và hiển thị đúng profile.target.required
    await expect(page.getByTestId('career-target-step1-form')).toBeVisible();
    await expect(page.getByTestId('error-roleCode')).toHaveText('Hãy chọn vị trí ứng tuyển.');
    const activeTestId = await page.evaluate(() =>
      document.activeElement?.getAttribute('data-testid')
    );
    expect(activeTestId).toBe('role-combobox-trigger');

    // Đổi sang JA -> thông báo lỗi chuyển chính xác sang 希望職種を選択してください。
    await page.getByRole('button', { name: '日本語' }).click();
    await expect(page.getByTestId('error-roleCode')).toHaveText('希望職種を選択してください。');
    expect(targetApiCalls).toEqual([]);

    persistMetric('uiScenarios', {
      id: 'empty-load-role-required-focus-and-search-no-match',
      status: 'PASS',
    });
  });

  test('Goal Unicode boundaries (4/5/500/501 & emoji), NONE vs unselected, Xem ví dụ no-overwrite, Edit & Skip', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1366, height: 650 });
    await page.addInitScript(() => window.localStorage.clear());

    await page.goto('/onboarding/target', { waitUntil: 'networkidle' });

    // Chọn vị trí, cấp độ và NONE ("Chưa có nền tảng")
    await page.getByTestId('role-combobox-trigger').click();
    await page.getByRole('option', { name: 'Backend Developer' }).click();
    await page.getByTestId('level-option-INTERN').click();
    await page.getByTestId('jp-option-NONE').click();
    await expect(page.getByTestId('jp-option-NONE')).toHaveAttribute('aria-checked', 'true');

    // 4 ký tự sau trim -> lỗi
    await page.getByTestId('goal-textarea').fill('  abcd  ');
    await expect(page.getByTestId('goal-counter')).toHaveText('4/500');
    await page.getByTestId('step1-review-btn').click();
    await expect(page.getByTestId('error-goal')).toBeVisible();

    // 5 ký tự gồm emoji 🚀 (1 code point theo Java/PostgreSQL, dù UTF-16 length là 2) -> 5/500 hợp lệ!
    await page.getByTestId('goal-textarea').fill('abcd🚀');
    await expect(page.getByTestId('goal-counter')).toHaveText('5/500');

    // Mở "Xem ví dụ" khi đang có nội dung -> KHÔNG có nút chèn ghi đè, nội dung giữ nguyên
    await page.getByTestId('toggle-examples-btn').click();
    await expect(page.getByTestId('goal-examples-panel')).toBeVisible();
    await expect(page.getByTestId('insert-example-0')).toHaveCount(0);
    await expect(page.getByTestId('goal-textarea')).toHaveValue('abcd🚀');

    // 501 ký tự -> lỗi
    await page.getByTestId('goal-textarea').fill('あ'.repeat(501));
    await expect(page.getByTestId('goal-counter')).toHaveText('501/500');
    await page.getByTestId('step1-review-btn').click();
    await expect(page.getByTestId('error-goal')).toBeVisible();

    // Đúng 500 ký tự -> hợp lệ sang Bước 2
    const goal500 = 'あ'.repeat(500);
    await page.getByTestId('goal-textarea').fill(goal500);
    await expect(page.getByTestId('goal-counter')).toHaveText('500/500');
    await page.getByTestId('step1-review-btn').click();

    await expect(page.getByTestId('career-target-step2-review')).toBeVisible();
    await expect(page.getByTestId('review-jp-value')).toContainText('Chưa có nền tảng');
    await expect(page.getByTestId('review-goal-value')).toHaveText(goal500);

    // Nhấn Chỉnh sửa -> quay về Bước 1 giữ nguyên đủ 4 giá trị
    await page.getByTestId('step2-edit-btn').click();
    await expect(page.getByTestId('career-target-step1-form')).toBeVisible();
    await expect(page.getByTestId('role-combobox-trigger')).toContainText('Backend Developer');
    await expect(page.getByTestId('level-option-INTERN')).toHaveAttribute('aria-checked', 'true');
    await expect(page.getByTestId('jp-option-NONE')).toHaveAttribute('aria-checked', 'true');
    await expect(page.getByTestId('goal-textarea')).toHaveValue(goal500);

    // Bỏ qua lúc này -> không gửi PUT, hiển thị trạng thái tạm bỏ qua rõ ràng
    await page.getByTestId('step1-skip-btn').click();
    await expect(page.getByTestId('skip-notice')).toBeVisible();

    persistMetric('uiScenarios', {
      id: 'boundaries-emoji-none-examples-edit-skip',
      status: 'PASS',
    });
  });

  test('Switching VI ↔ JA & opening T004 Settings preserves draft/step/cursor/scroll without changing taskLang/feedbackLang/zone + CDP IME mid-composition (I18N-04)', async ({
    page,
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
    });

    await page.goto('/onboarding/target', { waitUntil: 'networkidle' });

    // Điền 3 lựa chọn + tiền tố tiếng Nhật trong textarea
    await page.getByTestId('role-combobox-trigger').click();
    await page.getByRole('option', { name: 'Backend Developer' }).click();
    await page.getByTestId('level-option-INTERN').click();
    await page.getByTestId('jp-option-N4').click();

    const textarea = page.getByTestId('goal-textarea');
    await textarea.click();
    await textarea.fill('Spring Bootで');

    await page.evaluate(() => {
      const ta = document.querySelector('[data-testid="goal-textarea"]');
      ta.focus();
      ta.setSelectionRange(ta.value.length, ta.value.length);
      window.__t005cNoReload = 'ALIVE';
    });

    // Kiểm thử IME mid-composition bằng Chromium CDP
    const cdp = await page.context().newCDPSession(page);
    await cdp.send('Input.imeSetComposition', {
      text: 'よやく',
      selectionStart: 3,
      selectionEnd: 3,
    });

    // Đổi ngôn ngữ giao diện VI -> JA NGAY KHI đang ghép よやく
    await page.getByRole('button', { name: '日本語' }).click();

    // Giữ nguyên focus tại textarea và chờ compositionend trước khi dựng nhãn JA (I18N-04)
    const duringIme = await page.evaluate(() => ({
      activeTestId: document.activeElement?.getAttribute('data-testid'),
      htmlLang: document.documentElement.lang,
    }));
    expect(duringIme.activeTestId).toBe('goal-textarea');
    expect(duringIme.htmlLang).toBe('vi');

    // Chốt ký tự thành 予約
    await cdp.send('Input.insertText', { text: '予約' });
    await cdp.detach();

    // Giao diện chuyển sang JA không reload, giữ nguyên nội dung không nhân đôi, giữ focus & con trỏ
    await expect(page.locator('html')).toHaveAttribute('lang', 'ja');
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('応募目標の設定');
    await expect(textarea).toHaveValue('Spring Bootで予約');

    const afterIme = await page.evaluate(() => {
      const ta = document.querySelector('[data-testid="goal-textarea"]');
      return {
        noReload: window.__t005cNoReload === 'ALIVE',
        activeTestId: document.activeElement?.getAttribute('data-testid'),
        selectionStart: ta.selectionStart,
        selectionEnd: ta.selectionEnd,
      };
    });
    expect(afterIme.noReload).toBe(true);
    expect(afterIme.activeTestId).toBe('goal-textarea');
    expect(afterIme.selectionStart).toBe('Spring Bootで予約'.length);
    expect(afterIme.selectionEnd).toBe('Spring Bootで予約'.length);

    // Xác minh taskLang, feedbackLang, zone KHÔNG bị đổi theo khi chỉ đổi uiLang
    const prefs = await page.evaluate(() =>
      JSON.parse(window.localStorage.getItem('ijca.guest.preferences.v1'))
    );
    expect(prefs).toEqual({
      uiLang: 'ja',
      taskLang: 'ja',
      feedbackLang: 'vi',
      zone: 'Asia/Ho_Chi_Minh',
    });

    // Mở rồi đóng hộp thoại cài đặt T004 -> vẫn giữ nguyên bản nháp & lựa chọn
    await page.getByRole('button', { name: '言語とタイムゾーンの設定' }).click();
    await expect(page.getByTestId('preferences-dialog')).toBeVisible();
    await page.keyboard.press('Escape');
    await expect(page.getByTestId('preferences-dialog')).toBeHidden();
    await expect(textarea).toHaveValue('Spring Bootで予約');
    await expect(page.getByTestId('role-combobox-trigger')).toContainText('バックエンドエンジニア');

    persistMetric('uiScenarios', {
      id: 'i18n-04-ime-mid-composition-and-settings-preserve-draft',
      status: 'PASS',
      method: 'Chromium CDP Input.imeSetComposition + Input.insertText',
      duringIme,
      afterIme,
    });
  });
});
