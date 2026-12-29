import { expect, test } from '@playwright/test';
import fs from 'node:fs';
import path from 'node:path';
import { GUEST_PREFERENCES_STORAGE_KEY } from '../../src/services/preferencesStorage.js';
import { DEMO_APPROVED_JDS, DEMO_PROFILE_VERSIONS } from '../../src/utils/cvBuilder.js';

const SCREENSHOT_DIR = path.resolve(process.cwd(), '../docs/ijca/testing/T010/screenshots');

const VIEWPORTS = [
  { name: 'mobile-360x800', width: 360, height: 800 },
  { name: 'mobile-390x844', width: 390, height: 844 },
  { name: 'mobile-430x932', width: 430, height: 932 },
  { name: 'tablet-768x1024', width: 768, height: 1024 },
  { name: 'desktop-1280x620', width: 1280, height: 620 },
  { name: 'desktop-1366x650', width: 1366, height: 650 },
  { name: 'desktop-1536x730', width: 1536, height: 730 },
  { name: 'desktop-1920x1080', width: 1920, height: 1080 },
];

test.beforeAll(() => {
  fs.mkdirSync(SCREENSHOT_DIR, { recursive: true });
});

async function assertNoHorizontalOverflow(page) {
  const metrics = await page.evaluate(() => {
    const htmlStyle = window.getComputedStyle(document.documentElement);
    const bodyStyle = window.getComputedStyle(document.body);
    return {
      overflowX: document.documentElement.scrollWidth - document.documentElement.clientWidth,
      htmlOverflowX: htmlStyle.overflowX,
      bodyOverflowX: bodyStyle.overflowX,
    };
  });
  expect(metrics.htmlOverflowX).not.toBe('hidden');
  expect(metrics.bodyOverflowX).not.toBe('hidden');
  expect(metrics.overflowX).toBeLessThanOrEqual(0);
}

const ALLOWED_GOOGLE_FONT_FAMILIES = new Set([
  'Be Vietnam Pro:wght@400;500;600;700',
  'IBM Plex Mono:wght@400;500',
  'Noto Sans JP:wght@400;500;600;700',
]);
const ALLOWED_GSTATIC_FONT_PATH =
  /^\/s\/(bevietnampro|ibmplexmono|notosansjp)\/[A-Za-z0-9/_.-]+\.woff2$/;

const CV_SENSITIVE_MARKERS = [
  'Công ty A',
  'Công ty B',
  '福岡BrSE',
  'CV sai ngôn ngữ',
  'Hệ thống quản lý học tập',
  'TOEIC 780',
  'Java 21',
];

function isAllowedDeclaredGoogleFontRequest(req) {
  if (req.method() !== 'GET') {
    return false;
  }
  const parsed = new URL(req.url());
  if (parsed.protocol !== 'https:') {
    return false;
  }
  const resourceType = req.resourceType();

  if (parsed.hostname === 'fonts.googleapis.com') {
    if (resourceType !== 'stylesheet' || parsed.pathname !== '/css2') {
      return false;
    }
    const keys = Array.from(new Set(Array.from(parsed.searchParams.keys())));
    if (!keys.every((k) => k === 'family' || k === 'display')) {
      return false;
    }
    const families = parsed.searchParams.getAll('family');
    if (families.length === 0) {
      return false;
    }
    const display = parsed.searchParams.get('display');
    if (display !== null && display !== 'swap') {
      return false;
    }
    return families.every((fam) => ALLOWED_GOOGLE_FONT_FAMILIES.has(fam));
  }

  if (parsed.hostname === 'fonts.gstatic.com') {
    return (
      resourceType === 'font' &&
      ALLOWED_GSTATIC_FONT_PATH.test(parsed.pathname) &&
      parsed.search === ''
    );
  }

  return false;
}

function findLeakedCvDataInRequest(req) {
  const url = req.url();
  const headers = req.headers();
  const headerBlob = Object.entries(headers)
    .map(([k, v]) => `${k}:${v}`)
    .join('\n');
  const postData = req.postData() || '';
  const combined = `${url}\n${decodeURIComponentSafe(url)}\n${headerBlob}\n${postData}`;

  for (const marker of CV_SENSITIVE_MARKERS) {
    if (combined.includes(marker)) {
      return marker;
    }
  }
  return null;
}

function decodeURIComponentSafe(value) {
  try {
    return decodeURIComponent(value);
  } catch {
    return value;
  }
}

test.describe('T010 CV Builder UI & DEV Demo (VI/JA Responsive)', () => {
  test('DEV demo: zero network/storage leak, TC-037 multi-CV & independent copy, TC-038 422, 409 deprecated, BR-007 evidence isolation', async ({
    page,
  }) => {
    const consoleErrors = [];
    const forbiddenRequests = [];
    const leakedDataRequests = [];
    const allowedFontRequests = [];

    page.on('console', (msg) => {
      if (msg.type() === 'error') {
        consoleErrors.push(msg.text());
      }
    });

    // Theo dõi mọi request từ trước khi mở trang demo:
    // - Chỉ cho phép tài nguyên tĩnh cục bộ localhost/127.0.0.1 và HTTPS GET font/stylesheet đã khai báo trong index.html
    // - Kiểm tra URL, query, headers (gồm Referer) và body của MỌI request để phát hiện rò rỉ dữ liệu CV
    // - Nghiêm cấm 100% mọi API nghiệp vụ (/api/v1/...) trong chế độ DEV demo
    page.on('request', (req) => {
      const url = req.url();
      const parsed = new URL(url);

      const leakedMarker = findLeakedCvDataInRequest(req);
      if (leakedMarker) {
        leakedDataRequests.push(`LEAK(${leakedMarker}):${req.method()}:${url}`);
      }

      if (parsed.pathname.startsWith('/api/')) {
        forbiddenRequests.push(`API:${req.method()}:${url}`);
        return;
      }

      if (parsed.hostname === 'localhost' || parsed.hostname === '127.0.0.1') {
        return;
      }

      if (isAllowedDeclaredGoogleFontRequest(req)) {
        allowedFontRequests.push(`${req.resourceType()}:${url}`);
        return;
      }

      forbiddenRequests.push(`EXTERNAL(${req.resourceType()}):${req.method()}:${url}`);
    });

    await page.setViewportSize({ width: 1366, height: 650 });
    await page.goto('/cvs?demo=1', { waitUntil: 'networkidle' });

    await expect(page.getByTestId('cv-demo-badge')).toBeVisible();
    await expect(page.getByTestId('cv-list-empty')).toBeVisible();

    // Kiểm tra bằng chứng trong preview: có dự án học tập tách riêng khỏi kinh nghiệm trống, có TOEIC, ẩn JLPT N3 kết quả chờ & Rust chưa xác nhận
    const previewText = await page.getByTestId('cv-preview-panel').innerText();
    expect(previewText).toContain('Hệ thống quản lý học tập');
    expect(previewText).toContain('Tách riêng khỏi kinh nghiệm đi làm');
    expect(previewText).toContain('Chưa có kinh nghiệm đi làm đã xác nhận');
    expect(previewText).toContain('TOEIC 780');
    expect(previewText).not.toContain('Dự án nháp chưa xác nhận');
    expect(previewText).not.toContain('Rust (chưa xác nhận)');
    expect(previewText).not.toContain('Kubernetes');

    // 1. TC-038: Chọn mẫu Rirekisho (Chỉ JA) nhưng giữ ngôn ngữ Tiếng Việt -> báo lỗi 422 và KHÔNG tạo CV
    await page.getByTestId('cv-name-input').fill('CV sai ngôn ngữ TC-038');
    await page.getByTestId('template-card-rirekisho-jp-v1').click();
    await expect(page.getByTestId('template-lang-mismatch-hint')).toBeVisible();
    await page.getByTestId('submit-create-cv-btn').click();
    await expect(page.getByTestId('cv-error-banner')).toHaveAttribute(
      'data-error-code',
      'TEMPLATE_LANGUAGE_UNSUPPORTED'
    );
    await expect(page.getByTestId('cv-list-empty')).toBeVisible();

    // 2. Mẫu ngừng phát hành (409 TEMPLATE_DEPRECATED): đề xuất thay thế, KHÔNG tự đổi mẫu
    await page.getByTestId('toggle-legacy-template').check();
    await page.getByTestId('template-card-it-legacy-v0').click();
    await page.getByTestId('submit-create-cv-btn').click();
    await expect(page.getByTestId('cv-error-banner')).toHaveAttribute(
      'data-error-code',
      'TEMPLATE_DEPRECATED'
    );
    // Vẫn giữ lựa chọn cũ trước khi người dùng bấm nút chuyển mẫu đề xuất
    await expect(
      page.getByTestId('template-card-it-legacy-v0').locator('input[type="radio"]')
    ).toBeChecked();
    await page.getByTestId('apply-replacement-template-btn').click();
    await expect(
      page.getByTestId('template-card-it-standard-bilingual-v1').locator('input[type="radio"]')
    ).toBeChecked();

    // 3. Hồ sơ 0 dữ kiện đã xác nhận -> 422 PROFILE_NO_CONFIRMED_FACTS
    await page.getByTestId('cv-profile-select').selectOption(DEMO_PROFILE_VERSIONS[1].id);
    await page.getByTestId('submit-create-cv-btn').click();
    await expect(page.getByTestId('cv-error-banner')).toHaveAttribute(
      'data-error-code',
      'PROFILE_NO_CONFIRMED_FACTS'
    );
    await expect(page.getByTestId('cv-list-empty')).toBeVisible();

    // Quay lại hồ sơ có dữ kiện đã xác nhận
    await page.getByTestId('cv-profile-select').selectOption(DEMO_PROFILE_VERSIONS[0].id);

    // 4. TC-037: Tạo CV 1 gắn JD 1 (VI)
    await page.getByTestId('cv-name-input').fill('CV Java Backend — Công ty A');
    await page.getByTestId('cv-jd-select').selectOption(DEMO_APPROVED_JDS[0].id);
    await page.getByTestId('task-lang-vi').click();
    await page.getByTestId('submit-create-cv-btn').click();
    await expect(page.getByTestId('cv-success-banner')).toBeVisible();

    const firstArticle = page.locator('[data-testid^="cv-item-"]').first();
    const cv1Id = await firstArticle.getAttribute('data-cv-id');
    expect(cv1Id).toBeTruthy();

    // 5. TC-037: Tạo CV 2 gắn JD 2 (JA + Rirekisho)
    await page.getByTestId('cv-name-input').fill('履歴書 — 福岡BrSE案件');
    await page.getByTestId('template-card-rirekisho-jp-v1').click();
    await page.getByTestId('task-lang-ja').click();
    await page.getByTestId('cv-jd-select').selectOption(DEMO_APPROVED_JDS[1].id);
    await page.getByTestId('submit-create-cv-btn').click();

    const allArticlesAfter2 = page.locator('[data-testid^="cv-item-"]');
    await expect(allArticlesAfter2).toHaveCount(2);
    const cv2Id = await allArticlesAfter2.first().getAttribute('data-cv-id');
    expect(cv2Id).not.toBe(cv1Id);

    // Chụp ảnh Desktop VI (1366x650) so khớp Stitch
    await assertNoHorizontalOverflow(page);
    await page.screenshot({
      path: path.join(SCREENSHOT_DIR, 'react-T010-desktop-1366x650-vi.png'),
      fullPage: true,
    });

    // 6. TC-037: Sao chép CV 1 sang CV 3 độc lập cho JD 2 và kiểm tra CV 1 không thay đổi
    await page.getByTestId(`copy-cv-btn-${cv1Id}`).click();
    await expect(page.getByTestId('cv-copying-notice')).toBeVisible();
    await page.getByTestId('cv-name-input').fill('CV Java Backend — Bản sao Công ty B');
    await page.getByTestId('cv-jd-select').selectOption(DEMO_APPROVED_JDS[1].id);
    await page.getByTestId('submit-create-cv-btn').click();

    await expect(page.locator('[data-testid^="cv-item-"]')).toHaveCount(3);
    const cv3Id = await page.locator('[data-testid^="cv-item-"]').first().getAttribute('data-cv-id');
    expect(cv3Id).not.toBe(cv1Id);
    expect(cv3Id).not.toBe(cv2Id);

    // CV 1 vẫn nguyên tên gốc & không bị gắn nhãn Bản sao
    const cv1Card = page.getByTestId(`cv-item-${cv1Id}`);
    await expect(cv1Card).toContainText('CV Java Backend — Công ty A');
    await expect(cv1Card.getByTestId('cv-copied-badge')).toHaveCount(0);

    // Tìm kiếm theo tên
    await page.getByTestId('cv-search-input').fill('福岡');
    await expect(page.locator('[data-testid^="cv-item-"]')).toHaveCount(1);
    await page.getByTestId('cv-search-input').fill('');
    await expect(page.locator('[data-testid^="cv-item-"]')).toHaveCount(3);

    // Xác minh zero API nghiệp vụ, zero miền ngoài bất thường, zero rò rỉ dữ liệu CV qua URL/headers/Referer/body/storage/console
    expect(forbiddenRequests).toEqual([]);
    expect(leakedDataRequests).toEqual([]);
    expect(consoleErrors).toEqual([]);
    expect(page.url()).not.toContain('Công ty A');
    const storageCheck = await page.evaluate((prefKey) => {
      const unexpectedLocalKeys = Object.keys(localStorage).filter((k) => k !== prefKey);
      const sessionKeys = Object.keys(sessionStorage);
      return { unexpectedLocalKeys, sessionKeys };
    }, GUEST_PREFERENCES_STORAGE_KEY);
    expect(storageCheck.unexpectedLocalKeys).toEqual([]);
    expect(storageCheck.sessionKeys).toEqual([]);
  });

  test('I18N-04 (Chromium CDP IME) & T010-L06 (dynamic VI -> JA -> VI banners): defers uiLang during composition, commits after compositionend without losing draft/focus/cursor/scroll/taskLang/feedbackLang, and re-translates banners without translating CV names', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1366, height: 650 });
    await page.addInitScript(() => window.localStorage.clear());
    await page.goto('/cvs?demo=1', { waitUntil: 'networkidle' });

    const header = page.locator('header');
    const nameInput = page.getByTestId('cv-name-input');

    // A. Kiểm tra hồi quy T010-L06 với banner lỗi 422 (VI -> JA -> VI)
    await nameInput.fill('CV Kiểm Thử Banner');
    await page.getByTestId('template-card-rirekisho-jp-v1').click();
    await page.getByTestId('task-lang-vi').click();
    await page.getByTestId('submit-create-cv-btn').click();
    await expect(page.getByTestId('cv-error-banner')).toContainText(
      'Mẫu CV không hỗ trợ ngôn ngữ đã chọn (422)'
    );

    await header.getByRole('button', { name: '日本語', exact: true }).click();
    await expect(page.getByTestId('cv-error-banner')).toContainText(
      '選択した言語はテンプレート非対応です (422)'
    );
    await header.getByRole('button', { name: 'Tiếng Việt', exact: true }).click();
    await expect(page.getByTestId('cv-error-banner')).toContainText(
      'Mẫu CV không hỗ trợ ngôn ngữ đã chọn (422)'
    );

    // B. Kiểm tra hồi quy T010-L06 với banner thành công tạo CV (VI -> JA -> VI) — KHÔNG dịch tên CV
    await page.getByTestId('task-lang-ja').click();
    await page.getByTestId('submit-create-cv-btn').click();
    await expect(page.getByTestId('cv-success-banner')).toContainText(
      'Đã tạo CV độc lập "CV Kiểm Thử Banner".'
    );
    await header.getByRole('button', { name: '日本語', exact: true }).click();
    await expect(page.getByTestId('cv-success-banner')).toContainText(
      '独立したCV「CV Kiểm Thử Banner」を作成しました。'
    );
    await header.getByRole('button', { name: 'Tiếng Việt', exact: true }).click();
    await expect(page.getByTestId('cv-success-banner')).toContainText(
      'Đã tạo CV độc lập "CV Kiểm Thử Banner".'
    );

    // C. Kiểm tra I18N-04 bằng Chromium CDP IME gốc (giống T004C)
    await expect(page.getByTestId('task-lang-ja')).toHaveAttribute('aria-pressed', 'true');
    const feedbackLangBefore = await page.evaluate((prefKey) => {
      const raw = localStorage.getItem(prefKey);
      return raw ? JSON.parse(raw).feedbackLang : 'vi';
    }, GUEST_PREFERENCES_STORAGE_KEY);

    const prefix = '履歴書—';
    await nameInput.click();
    await nameInput.fill(prefix);

    await page.evaluate(() => {
      const input = document.querySelector('[data-testid="cv-name-input"]');
      input.focus();
      input.setSelectionRange(input.value.length, input.value.length);
      // T010-L07: Cuộn 12px để scrollY != 0 nhưng nút ngôn ngữ trên Header (64px) vẫn nằm trọn trong viewport
      window.scrollTo(0, 12);
      window.__t010NoReloadMarker = 'ALIVE_MID_IME';
    });
    const preClickScrollCheck = await page.evaluate(() => {
      const jaBtn = document.querySelector('header button[aria-label="日本語"]');
      const rect = jaBtn ? jaBtn.getBoundingClientRect() : null;
      return {
        scrollY: window.scrollY,
        btnInViewport: Boolean(rect && rect.top >= 0 && rect.bottom <= window.innerHeight),
      };
    });
    expect(preClickScrollCheck.scrollY).toBeGreaterThan(0);
    expect(preClickScrollCheck.btnInViewport).toBe(true);
    const scrollBefore = preClickScrollCheck.scrollY;

    const cdp = await page.context().newCDPSession(page);

    // 1. Bắt đầu ghép ký tự tiếng Nhật "とうきょう" (chưa kết thúc composition)
    await cdp.send('Input.imeSetComposition', {
      text: 'とうきょう',
      selectionStart: 5,
      selectionEnd: 5,
    });

    // 2. Bấm đổi uiLang VI -> JA trên Header NGAY KHI đang ghép IME
    await header.getByRole('button', { name: '日本語', exact: true }).click();

    // Trong composition: theo I18N-04, uiLang giữ nguyên 'vi' (chờ compositionend), giữ focus, vị trí cuộn & không reload
    const duringComposition = await page.evaluate(() => ({
      activeTestId: document.activeElement?.getAttribute('data-testid'),
      htmlLang: document.documentElement.lang,
      heading: document.querySelector('h1')?.textContent,
      scrollY: window.scrollY,
      noReload: window.__t010NoReloadMarker === 'ALIVE_MID_IME',
    }));
    expect(duringComposition.noReload).toBe(true);
    expect(duringComposition.activeTestId).toBe('cv-name-input');
    expect(duringComposition.htmlLang).toBe('vi');
    expect(duringComposition.heading).toContain('Tạo và quản lý CV');
    expect(Math.abs(duringComposition.scrollY - scrollBefore)).toBeLessThanOrEqual(2);

    // 3. Chốt ký tự "東京" (compositionend) -> UI tự động chuyển sang JA không reload
    await cdp.send('Input.insertText', { text: '東京' });

    await expect(page.locator('html')).toHaveAttribute('lang', 'ja');
    await expect(page.getByRole('heading', { level: 1 })).toContainText('履歴書・CV作成と管理');

    const expectedFinalName = `${prefix}東京`;
    await expect(nameInput).toHaveValue(expectedFinalName);
    await expect(page.getByTestId('task-lang-ja')).toHaveAttribute('aria-pressed', 'true');

    const afterCommit = await page.evaluate((prefKey) => {
      const input = document.querySelector('[data-testid="cv-name-input"]');
      const raw = localStorage.getItem(prefKey);
      return {
        noReload: window.__t010NoReloadMarker === 'ALIVE_MID_IME',
        activeTestId: document.activeElement?.getAttribute('data-testid'),
        value: input.value,
        selectionStart: input.selectionStart,
        selectionEnd: input.selectionEnd,
        scrollY: window.scrollY,
        feedbackLang: raw ? JSON.parse(raw).feedbackLang : 'vi',
      };
    }, GUEST_PREFERENCES_STORAGE_KEY);

    expect(afterCommit.noReload).toBe(true);
    expect(afterCommit.activeTestId).toBe('cv-name-input');
    expect(afterCommit.value).toBe(expectedFinalName);
    expect(afterCommit.selectionStart).toBe(expectedFinalName.length);
    expect(afterCommit.selectionEnd).toBe(expectedFinalName.length);
    expect(Math.abs(afterCommit.scrollY - scrollBefore)).toBeLessThanOrEqual(2);
    expect(afterCommit.feedbackLang).toBe(feedbackLangBefore);

    await cdp.detach();

    // 4. Đổi lại về Tiếng Việt -> vẫn giữ bản nháp, taskLang=ja, feedbackLang và banner thành công quay về VI
    await header.getByRole('button', { name: 'Tiếng Việt', exact: true }).click();
    await expect(page.getByRole('heading', { level: 1 })).toContainText('Tạo và quản lý CV');
    await expect(nameInput).toHaveValue(expectedFinalName);
    await expect(page.getByTestId('task-lang-ja')).toHaveAttribute('aria-pressed', 'true');
    await expect(page.getByTestId('cv-success-banner')).toContainText(
      'Đã tạo CV độc lập "CV Kiểm Thử Banner".'
    );
  });

  test('Responsive layout matrix (8 viewports x VI/JA) with zero overflow and Mobile JA screenshot', async ({
    page,
  }) => {
    const consoleErrors = [];
    page.on('console', (msg) => {
      if (msg.type() === 'error') {
        consoleErrors.push(msg.text());
      }
    });

    await page.setViewportSize({ width: 1366, height: 650 });
    await page.goto('/cvs?demo=1', { waitUntil: 'networkidle' });

    // Tạo sẵn 2 CV mẫu để kiểm tra bố cục danh sách thực tế ở mọi kích thước
    await page.getByTestId('cv-name-input').fill('CV Java Backend — Công ty A');
    await page.getByTestId('submit-create-cv-btn').click();
    await page.getByTestId('cv-name-input').fill('履歴書 — 福岡BrSE案件');
    await page.getByTestId('template-card-rirekisho-jp-v1').click();
    await page.getByTestId('task-lang-ja').click();
    await page.getByTestId('submit-create-cv-btn').click();

    const header = page.locator('header');

    for (const vp of VIEWPORTS) {
      await page.setViewportSize({ width: vp.width, height: vp.height });

      // VI (luôn dùng nút uiLang trong Header với accessible name chính xác)
      await header.getByRole('button', { name: 'Tiếng Việt', exact: true }).click();
      await expect(page.getByRole('heading', { level: 1 })).toContainText('Tạo và quản lý CV');
      await assertNoHorizontalOverflow(page);

      if (vp.name === 'desktop-1280x620') {
        await page.screenshot({
          path: path.join(SCREENSHOT_DIR, 'react-T010-desktop-1280x620-vi.png'),
          fullPage: true,
        });
      }

      // JA
      await header.getByRole('button', { name: '日本語', exact: true }).click();
      await expect(page.getByRole('heading', { level: 1 })).toContainText('履歴書・CV作成と管理');
      await assertNoHorizontalOverflow(page);

      if (vp.name === 'mobile-390x844') {
        await page.screenshot({
          path: path.join(SCREENSHOT_DIR, 'react-T010-mobile-390x844-ja.png'),
          fullPage: true,
        });
      }
      if (vp.name === 'mobile-360x800') {
        await page.screenshot({
          path: path.join(SCREENSHOT_DIR, 'react-T010-mobile-360x800-ja.png'),
          fullPage: true,
        });
      }
    }

    expect(consoleErrors).toEqual([]);
  });
});
