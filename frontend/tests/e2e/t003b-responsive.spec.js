import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { expect, test } from '@playwright/test';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const TESTING_DIR = path.resolve(__dirname, '../../../docs/ijca/testing/T003B/after');
const SCREENSHOT_DIR = path.join(TESTING_DIR, 'screenshots');
const METRICS_FILE = path.join(TESTING_DIR, 'metrics.json');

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
    switchLabel: 'Tiếng Việt',
    pageTitle: 'Kiểm tra kết nối',
    recheckLabel: 'Kiểm tra lại kết nối',
    checkingLabel: 'Đang kiểm tra…',
    statusSectionTitle: 'Trạng thái kết nối',
    connectedBadge: 'Đã kết nối',
    errorBadge: 'Không thể kết nối',
    overallHealthyPart: '3/3 thành phần đã kết nối',
    overallErrorPart: 'Không thể kết nối tới Backend API',
    overallDegradedPart: 'Phát hiện sự cố kết nối cơ sở dữ liệu',
    accordionTitle: 'Phản hồi JSON từ API',
    copyLabel: 'Sao chép',
    copiedLabel: 'Đã sao chép',
  },
  {
    code: 'ja',
    switchLabel: '日本語',
    pageTitle: '接続確認',
    recheckLabel: '接続を再確認',
    checkingLabel: '確認中…',
    statusSectionTitle: '接続状態',
    connectedBadge: '接続済み',
    errorBadge: '接続できません',
    overallHealthyPart: '3/3 コンポーネント接続済み',
    overallErrorPart: 'Backend API に接続できません',
    overallDegradedPart: 'データベース接続に問題があります',
    accordionTitle: 'API レスポンス詳細',
    copyLabel: 'コピー',
    copiedLabel: 'コピーしました',
  },
];

const allMetrics = {
  generatedAt: new Date().toISOString(),
  viewportRuns: [],
  stateChecks: [],
};

function ensureDirs() {
  fs.mkdirSync(SCREENSHOT_DIR, { recursive: true });
}

function persistViewportRun(entry) {
  ensureDirs();
  let current = { generatedAt: new Date().toISOString(), viewportRuns: [], stateChecks: [] };
  if (fs.existsSync(METRICS_FILE)) {
    try {
      current = JSON.parse(fs.readFileSync(METRICS_FILE, 'utf8'));
    } catch {
      // Giữ cấu trúc mặc định nếu file chưa hợp lệ
    }
  }
  current.generatedAt = new Date().toISOString();
  current.viewportRuns = (current.viewportRuns || []).filter(
    (r) => !(r.viewport === entry.viewport && r.lang === entry.lang)
  );
  current.viewportRuns.push(entry);
  fs.writeFileSync(METRICS_FILE, JSON.stringify(current, null, 2), 'utf8');
}

function persistStateCheck(entry) {
  ensureDirs();
  let current = { generatedAt: new Date().toISOString(), viewportRuns: [], stateChecks: [] };
  if (fs.existsSync(METRICS_FILE)) {
    try {
      current = JSON.parse(fs.readFileSync(METRICS_FILE, 'utf8'));
    } catch {
      // Giữ cấu trúc mặc định nếu file chưa hợp lệ
    }
  }
  current.generatedAt = new Date().toISOString();
  current.stateChecks = (current.stateChecks || []).filter((s) => s.scenario !== entry.scenario);
  current.stateChecks.push(entry);
  fs.writeFileSync(METRICS_FILE, JSON.stringify(current, null, 2), 'utf8');
}

async function disableOverflowXHidden(page) {
  const before = await page.evaluate(() => ({
    htmlOverflowX: getComputedStyle(document.documentElement).overflowX,
    bodyOverflowX: getComputedStyle(document.body).overflowX,
  }));

  await page.addStyleTag({
    content: `
      html, body {
        overflow-x: visible !important;
      }
    `,
  });

  const after = await page.evaluate(() => ({
    htmlOverflowX: getComputedStyle(document.documentElement).overflowX,
    bodyOverflowX: getComputedStyle(document.body).overflowX,
  }));

  return { before, after };
}

async function collectLayoutMetrics(page) {
  return page.evaluate(() => {
    const viewportWidth = window.innerWidth;
    const viewportHeight = window.innerHeight;
    const docEl = document.documentElement;
    const docScrollWidth = docEl.scrollWidth;
    const docClientWidth = docEl.clientWidth;
    const bodyScrollWidth = document.body.scrollWidth;
    const bodyClientWidth = document.body.clientWidth;

    const header = document.querySelector('header');
    const headerRect = header ? header.getBoundingClientRect() : null;
    const brandSpan = header ? header.querySelector('div > div:first-child > span:last-child') : null;
    const langGroup = header ? header.querySelector('[role="group"]') : null;
    const langButtons = langGroup ? Array.from(langGroup.querySelectorAll('button')) : [];

    const recheckBtn = document.querySelector('main section button');
    const overallStrip = document.querySelector('[role="status"]');
    const statusSection = document.querySelectorAll('main > section')[1];
    const accordionSection = document.querySelectorAll('main > section')[2];
    const accordionBtn = accordionSection ? accordionSection.querySelector('button[aria-controls="api-response-panel"]') : null;

    // Quét tất cả phần tử con nhìn thấy trong header & main để phát hiện tràn vượt viewportWidth
    const overflowingElements = [];
    let maxElementRight = 0;
    const allNodes = Array.from(document.querySelectorAll('header, header *, main, main *'));
    for (const el of allNodes) {
      const style = getComputedStyle(el);
      if (style.display === 'none' || style.visibility === 'hidden') continue;
      // Bỏ qua nội dung bên trong thẻ <pre> có overflow-auto riêng
      if (el.closest('pre')) continue;
      const rect = el.getBoundingClientRect();
      if (rect.width === 0 || rect.height === 0) continue;
      if (rect.right > maxElementRight) {
        maxElementRight = rect.right;
      }
      if (rect.right > viewportWidth + 1) {
        overflowingElements.push({
          tag: el.tagName.toLowerCase(),
          text: (el.textContent || '').trim().slice(0, 60),
          right: Math.round(rect.right * 10) / 10,
          viewportWidth,
          overflowPx: Math.round((rect.right - viewportWidth) * 10) / 10,
        });
      }
    }

    // Quét các phần tử chữ bị cắt nội dung (scrollWidth > clientWidth)
    const clippedTexts = [];
    const textNodes = Array.from(
      document.querySelectorAll('header span, header button, main h1, main h2, main p, main span, main button')
    );
    for (const el of textNodes) {
      const style = getComputedStyle(el);
      if (style.display === 'none' || style.visibility === 'hidden') continue;
      if (el.closest('pre')) continue;
      const hasOverflowClip =
        style.overflowX === 'hidden' ||
        style.overflow === 'hidden' ||
        style.textOverflow === 'ellipsis';
      if (hasOverflowClip && el.scrollWidth > el.clientWidth + 1) {
        clippedTexts.push({
          tag: el.tagName.toLowerCase(),
          className: typeof el.className === 'string' ? el.className.slice(0, 80) : '',
          text: (el.textContent || '').trim().slice(0, 80),
          scrollWidth: el.scrollWidth,
          clientWidth: el.clientWidth,
          clippedPx: el.scrollWidth - el.clientWidth,
        });
      }
    }

    // Kiểm tra chồng lấn giữa các khối chính
    const rectOverlap = (a, b) => {
      if (!a || !b) return false;
      const horizontal = a.left < b.right - 1 && a.right > b.left + 1;
      const vertical = a.top < b.bottom - 1 && a.bottom > b.top + 1;
      return horizontal && vertical;
    };

    const overlaps = [];
    const brandContainer = header ? header.querySelector('div > div:first-child') : null;
    if (brandContainer && langGroup && rectOverlap(brandContainer.getBoundingClientRect(), langGroup.getBoundingClientRect())) {
      overlaps.push('Header brand container overlaps language switcher');
    }

    if (langButtons.length === 2 && rectOverlap(langButtons[0].getBoundingClientRect(), langButtons[1].getBoundingClientRect())) {
      overlaps.push('Language switcher buttons overlap each other');
    }

    // Kiểm tra chồng lấn bên trong mỗi hàng dịch vụ (hỗ trợ cả flex cũ lẫn grid 3 phần tử mới)
    const serviceRowEls = statusSection
      ? Array.from(statusSection.querySelectorAll(':scope > div.divide-y > div'))
      : [];
    const serviceRowsMetrics = serviceRowEls.map((row, idx) => {
      const leftBlock = row.children[0];
      const badgeEl = row.querySelector('span.inline-flex.shrink-0.items-center.gap-1\\.5') || row.children[1];
      const techSpan = row.querySelector('span.font-mono');
      const leftRect = leftBlock?.getBoundingClientRect();
      const badgeRect = badgeEl?.getBoundingClientRect();
      const techRect = techSpan?.getBoundingClientRect();

      if (rectOverlap(leftRect, badgeRect)) {
        overlaps.push(`ServiceRow #${idx + 1} left block overlaps status badge`);
      }
      if (rectOverlap(leftRect, techRect)) {
        overlaps.push(`ServiceRow #${idx + 1} left block overlaps technical info`);
      }
      if (rectOverlap(techRect, badgeRect)) {
        overlaps.push(`ServiceRow #${idx + 1} technical info overlaps status badge`);
      }

      const techStyle = techSpan ? getComputedStyle(techSpan) : null;
      return {
        index: idx + 1,
        name: leftBlock?.querySelector('div > span:first-child')?.textContent?.trim() || '',
        rowHeight: Math.round(row.getBoundingClientRect().height),
        techPaddingLeftPx: techStyle ? parseFloat(techStyle.paddingLeft) : 0,
        techText: techSpan?.textContent?.trim() || '',
        techWidthPx: techRect ? Math.round(techRect.width) : 0,
        techWordBreak: techStyle ? techStyle.wordBreak : '',
        badgeRightPx: badgeRect ? Math.round(badgeRect.right) : 0,
        badgeTopOffsetFromRowPx: badgeRect ? Math.round(badgeRect.top - row.getBoundingClientRect().top) : 0,
        techLineCountEstimate:
          techRect && techStyle
            ? Math.max(1, Math.round(techRect.height / (parseFloat(techStyle.lineHeight) || 16)))
            : 1,
      };
    });

    // Kiểm tra chồng lấn và rớt dòng của Accordion header
    const accordionMetrics = (() => {
      if (!accordionBtn) return null;
      const titleGroup = accordionBtn.children[0];
      const toggleSpan = accordionBtn.children[1];
      const chipsGroup = accordionBtn.children[2] || null;
      const titleRect = titleGroup?.getBoundingClientRect();
      const toggleRect = toggleSpan?.getBoundingClientRect();
      const chipsRect = chipsGroup?.getBoundingClientRect();
      if (rectOverlap(titleRect, toggleRect)) {
        overlaps.push('Accordion header title overlaps toggle label');
      }
      if (chipsRect && rectOverlap(titleRect, chipsRect)) {
        overlaps.push('Accordion header title overlaps endpoint chips');
      }
      if (chipsRect && rectOverlap(toggleRect, chipsRect)) {
        overlaps.push('Accordion header toggle label overlaps endpoint chips');
      }
      return {
        buttonHeight: Math.round(accordionBtn.getBoundingClientRect().height),
        toggleWrappedToNewLine:
          titleRect && toggleRect ? toggleRect.top >= titleRect.bottom - 2 : false,
        toggleBottomOffsetFromTitleTop:
          titleRect && toggleRect ? Math.round(toggleRect.top - titleRect.top) : 0,
      };
    })();

    // Kiểm tra trạng thái JSON panel khi đang mở
    const apiPanel = document.getElementById('api-response-panel');
    let expandedPanelMetrics = null;
    if (apiPanel) {
      const panels = Array.from(apiPanel.children);
      const rects = panels.map((p) => p.getBoundingClientRect());
      const preEls = Array.from(apiPanel.querySelectorAll('pre'));
      expandedPanelMetrics = {
        panelCount: panels.length,
        stackedVertically:
          rects.length === 2 ? rects[1].top >= rects[0].bottom - 1 : false,
        sideBySide:
          rects.length === 2 ? Math.abs(rects[0].top - rects[1].top) < 5 : false,
        panelWidths: rects.map((r) => Math.round(r.width)),
        preMetrics: preEls.map((pre) => ({
          scrollWidth: pre.scrollWidth,
          clientWidth: pre.clientWidth,
          scrollsInternally: pre.scrollWidth > pre.clientWidth + 1,
          rectRight: Math.round(pre.getBoundingClientRect().right),
        })),
      };
    }

    const accordionBottom = accordionSection
      ? Math.round(accordionSection.getBoundingClientRect().bottom)
      : 0;

    return {
      viewportWidth,
      viewportHeight,
      docScrollWidth,
      docClientWidth,
      bodyScrollWidth,
      bodyClientWidth,
      hasHorizontalOverflow: docScrollWidth > docClientWidth || bodyScrollWidth > bodyClientWidth,
      maxElementRight: Math.round(maxElementRight * 10) / 10,
      overflowingElements,
      clippedTexts,
      overlaps,
      header: {
        height: headerRect ? Math.round(headerRect.height) : 0,
        brandText: brandSpan ? brandSpan.textContent?.trim() : '',
        brandScrollWidth: brandSpan ? brandSpan.scrollWidth : 0,
        brandClientWidth: brandSpan ? brandSpan.clientWidth : 0,
        brandTruncated: brandSpan
          ? brandSpan.scrollWidth > brandSpan.clientWidth + 1 ||
            getComputedStyle(brandSpan).textOverflow === 'ellipsis'
          : false,
        langButtonsHeights: langButtons.map((b) => Math.round(b.getBoundingClientRect().height)),
        langButtonsWidths: langButtons.map((b) => Math.round(b.getBoundingClientRect().width)),
      },
      recheckButtonHeight: recheckBtn ? Math.round(recheckBtn.getBoundingClientRect().height) : 0,
      overallStripHeight: overallStrip ? Math.round(overallStrip.getBoundingClientRect().height) : 0,
      serviceRows: serviceRowsMetrics,
      accordionHeader: accordionMetrics,
      expandedPanelMetrics,
      collapsedFitsAboveTheFold: accordionBottom <= viewportHeight,
      contentBottomPx: accordionBottom,
    };
  });
}

test.beforeAll(() => {
  ensureDirs();
});

test.describe('T003B Responsive UI Audit (8 Viewports x VI/JA)', () => {
  for (const vp of VIEWPORTS) {
    for (const lang of LANGUAGES) {
      test(`${vp.group.toUpperCase()} ${vp.label} [${lang.code.toUpperCase()}] - layout, overflow, JSON & copy`, async ({ page }) => {
        const consoleErrors = [];
        const pageErrors = [];
        const failedRequests = [];
        const apiResponses = [];

        page.on('console', (msg) => {
          if (msg.type() === 'error') {
            consoleErrors.push(msg.text());
          }
        });
        page.on('pageerror', (err) => {
          pageErrors.push(String(err));
        });
        page.on('requestfailed', (req) => {
          failedRequests.push(`${req.method()} ${req.url()} (${req.failure()?.errorText || 'failed'})`);
        });
        page.on('response', (res) => {
          if (res.url().includes('/internal/system-check') || res.url().includes('/actuator/health')) {
            apiResponses.push({ url: res.url(), status: res.status() });
          }
        });

        await page.setViewportSize({ width: vp.width, height: vp.height });
        await page.goto('/', { waitUntil: 'networkidle' });

        // Đợi kết nối thực tế tới Backend + PostgreSQL hoàn tất
        await expect(page.locator('[role="status"]')).toContainText('3/3');

        // Chuyển sang ngôn ngữ cần kiểm thử
        if (lang.code === 'ja') {
          await page.getByRole('button', { name: '日本語' }).click();
        } else {
          await page.getByRole('button', { name: 'Tiếng Việt' }).click();
        }

        // Kiểm tra ngôn ngữ & nội dung chính
        await expect(page.locator('html')).toHaveAttribute('lang', lang.code);
        await expect(page.locator('h1')).toHaveText(lang.pageTitle);
        await expect(page.locator('h2')).toHaveText(lang.statusSectionTitle);
        await expect(page.locator('[role="status"]')).toContainText(lang.overallHealthyPart);
        const connectedCount = await page.getByText(lang.connectedBadge, { exact: true }).count();
        expect(connectedCount).toBe(3);

        // Tạm vô hiệu hóa overflow-x: hidden trên html/body để phát hiện lỗi bị che giấu
        const overflowOverride = await disableOverflowXHidden(page);

        // Đo bố cục trạng thái mặc định (JSON thu gọn)
        const accordionButton = page.locator('button[aria-controls="api-response-panel"]');
        await expect(accordionButton).toHaveAttribute('aria-expanded', 'false');

        const collapsedMetrics = await collectLayoutMetrics(page);

        // Chụp ảnh thực tế trạng thái mặc định cho mọi viewport x ngôn ngữ
        const defaultScreenshotName = `${vp.group}-${vp.label}-${lang.code}.png`;
        await page.screenshot({
          path: path.join(SCREENSHOT_DIR, defaultScreenshotName),
          fullPage: true,
        });

        // Kiểm tra nút kiểm tra lại kết nối (gọi API thực tế)
        const beforeApiCount = apiResponses.length;
        const recheckButton = page.getByRole('button', { name: lang.recheckLabel });
        await expect(recheckButton).toBeVisible();
        await recheckButton.click();
        await expect.poll(() => apiResponses.length).toBeGreaterThanOrEqual(beforeApiCount + 2);
        await expect(page.locator('[role="status"]')).toContainText(lang.overallHealthyPart);

        // Mở Accordion JSON và kiểm tra bố cục + tràn ngang khi mở
        await accordionButton.click();
        await expect(accordionButton).toHaveAttribute('aria-expanded', 'true');
        await expect(page.locator('#api-response-panel')).toBeVisible();

        const expandedMetrics = await collectLayoutMetrics(page);

        // Chụp thêm ảnh trạng thái mở JSON ở các kích thước đại diện (Mobile 360, 390, Tablet 768, Desktop 1366)
        let expandedScreenshotName = null;
        if (['360x800', '390x844', '768x1024', '1366x650'].includes(vp.label)) {
          expandedScreenshotName = `${vp.group}-${vp.label}-${lang.code}-json-open.png`;
          await page.screenshot({
            path: path.join(SCREENSHOT_DIR, expandedScreenshotName),
            fullPage: true,
          });
        }

        // Kiểm tra chức năng sao chép JSON trên panel đầu tiên (/internal/system-check)
        const firstCopyBtn = page.locator('#api-response-panel button').first();
        await expect(firstCopyBtn).toContainText(lang.copyLabel);
        await firstCopyBtn.click();
        await expect(firstCopyBtn).toContainText(lang.copiedLabel);

        const clipboardText = await page.evaluate(() => navigator.clipboard.readText());
        let clipboardValidJson = false;
        let clipboardHasStatusUp = false;
        try {
          const parsed = JSON.parse(clipboardText);
          clipboardValidJson = typeof parsed === 'object' && parsed !== null;
          clipboardHasStatusUp = parsed.status === 'UP';
        } catch {
          clipboardValidJson = false;
        }

        // Đóng lại Accordion JSON
        await accordionButton.click();
        await expect(accordionButton).toHaveAttribute('aria-expanded', 'false');

        const api200All = apiResponses.length >= 4 && apiResponses.every((r) => r.status === 200);

        // Lưu đường dẫn ảnh mới trong thư mục after/
        persistViewportRun({
          group: vp.group,
          viewport: vp.label,
          width: vp.width,
          height: vp.height,
          lang: lang.code,
          screenshot: `docs/ijca/testing/T003B/after/screenshots/${defaultScreenshotName}`,
          expandedScreenshot: expandedScreenshotName
            ? `docs/ijca/testing/T003B/after/screenshots/${expandedScreenshotName}`
            : null,
          overflowOverride,
          collapsedMetrics,
          expandedMetrics: {
            docScrollWidth: expandedMetrics.docScrollWidth,
            docClientWidth: expandedMetrics.docClientWidth,
            hasHorizontalOverflow: expandedMetrics.hasHorizontalOverflow,
            maxElementRight: expandedMetrics.maxElementRight,
            overflowingElements: expandedMetrics.overflowingElements,
            clippedTexts: expandedMetrics.clippedTexts,
            overlaps: expandedMetrics.overlaps,
            expandedPanelMetrics: expandedMetrics.expandedPanelMetrics,
          },
          copyJson: {
            buttonChangedToCopied: true,
            clipboardValidJson,
            clipboardHasStatusUp,
          },
          consoleErrors,
          pageErrors,
          failedRequests,
          apiResponseCount: apiResponses.length,
          api200All,
        });

        // Assertions chức năng & kỹ thuật bắt buộc
        expect(consoleErrors, 'Không được có lỗi Console').toEqual([]);
        expect(pageErrors, 'Không được có lỗi PageError').toEqual([]);
        expect(failedRequests, 'Không được có request mạng thất bại').toEqual([]);
        expect(api200All, 'Các API thật phải trả về HTTP 200').toBe(true);
        expect(clipboardValidJson && clipboardHasStatusUp, 'Clipboard phải chứa JSON hợp lệ status=UP').toBe(true);
        expect(collapsedMetrics.hasHorizontalOverflow, 'Không tràn ngang khi JSON đóng (đã tắt overflow-x: hidden)').toBe(false);
        expect(expandedMetrics.hasHorizontalOverflow, 'Không tràn ngang khi JSON mở (đã tắt overflow-x: hidden)').toBe(false);
        expect(collapsedMetrics.overlaps, 'Không có phần tử chồng lấn khi JSON đóng').toEqual([]);
        expect(expandedMetrics.overlaps, 'Không có phần tử chồng lấn khi JSON mở').toEqual([]);

        // Regression assertions bổ sung cho 8 vấn đề đã phát hiện ở vòng kiểm thử trước
        expect(overflowOverride.before.htmlOverflowX, 'html không được dùng overflow-x: hidden').not.toBe('hidden');
        expect(overflowOverride.before.bodyOverflowX, 'body không được dùng overflow-x: hidden').not.toBe('hidden');
        expect(
          collapsedMetrics.header.brandTruncated,
          `Tên ứng dụng trên Header bị cắt cụt (${collapsedMetrics.header.brandScrollWidth}px > ${collapsedMetrics.header.brandClientWidth}px)`
        ).toBe(false);
        expect(collapsedMetrics.clippedTexts, 'Không được cắt nội dung ở trạng thái đóng').toEqual([]);
        expect(expandedMetrics.clippedTexts, 'Không được cắt endpoint hoặc nội dung ở trạng thái mở JSON').toEqual([]);
        expect(
          collapsedMetrics.serviceRows.every((r) => r.techWordBreak !== 'break-all'),
          'ServiceRow không được dùng break-all cắt giữa từ như Health/Actuator'
        ).toBe(true);
        expect(
          collapsedMetrics.accordionHeader?.toggleWrappedToNewLine,
          'Nhãn Mở xem chi tiết / 詳細を表示 phải thẳng hàng với tiêu đề Accordion'
        ).toBe(false);

        if (vp.group === 'mobile') {
          expect(collapsedMetrics.header.height, 'Header Mobile mục tiêu ~56px (+1px border)').toBeLessThanOrEqual(58);
          expect(collapsedMetrics.recheckButtonHeight, 'Nút CTA trên Mobile phải >= 44px').toBeGreaterThanOrEqual(44);
          expect(
            collapsedMetrics.header.langButtonsHeights.every((h) => h >= 44),
            'Vùng chạm nút chuyển ngôn ngữ trên Mobile phải >= 44px'
          ).toBe(true);
          expect(
            collapsedMetrics.accordionHeader?.buttonHeight,
            'Chiều cao tiêu đề Accordion trên Mobile phải gọn hơn (< 120px)'
          ).toBeLessThan(120);
          expect(expandedMetrics.expandedPanelMetrics?.stackedVertically, 'Hai panel JSON phải xếp dọc trên Mobile').toBe(true);
          const badgeRights = collapsedMetrics.serviceRows.map((r) => r.badgeRightPx);
          expect(Math.max(...badgeRights) - Math.min(...badgeRights), 'Badge 3 hàng ServiceRow phải thẳng cột phải trên Mobile').toBeLessThanOrEqual(2);
        }

        if (vp.group === 'tablet') {
          expect(expandedMetrics.expandedPanelMetrics?.stackedVertically, 'Hai panel JSON xếp dọc trên Tablet 768px').toBe(true);
          const badgeRights = collapsedMetrics.serviceRows.map((r) => r.badgeRightPx);
          expect(Math.max(...badgeRights) - Math.min(...badgeRights), 'Badge 3 hàng ServiceRow phải thẳng cột phải trên Tablet').toBeLessThanOrEqual(2);
        }

        if (vp.group === 'desktop') {
          expect(collapsedMetrics.header.height, 'Header Desktop giữ nguyên 64px (+1px border)').toBeGreaterThanOrEqual(64);
          expect(collapsedMetrics.header.height, 'Header Desktop giữ nguyên 64px (+1px border)').toBeLessThanOrEqual(66);
          expect(collapsedMetrics.collapsedFitsAboveTheFold, 'Desktop phải hiển thị trọn 1 màn hình khi JSON thu gọn').toBe(true);
          expect(expandedMetrics.expandedPanelMetrics?.sideBySide, 'Desktop hiển thị 2 panel JSON song song').toBe(true);
        }
      });
    }
  }
});

test.describe('T003B Mocked Network States (Loading, Error, Degraded) - VI & JA', () => {
  test('Loading state (mocked delay) on Mobile 390x844 [VI & JA]', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 });

    let releaseRequests;
    const gate = new Promise((resolve) => {
      releaseRequests = resolve;
    });

    await page.route('**/internal/system-check', async (route) => {
      await gate;
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          status: 'UP',
          service: 'ijca-backend',
          database: { connected: true, product: 'PostgreSQL', version: '16.4', databaseName: 'ijca_db' },
        }),
      });
    });

    await page.route('**/actuator/health', async (route) => {
      await gate;
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({ status: 'UP' }),
      });
    });

    await page.goto('/', { waitUntil: 'domcontentloaded' });
    await disableOverflowXHidden(page);

    // Kiểm tra trạng thái Loading tiếng Việt
    await expect(page.locator('[role="status"]')).toContainText('Đang kiểm tra kết nối');
    const recheckBtn = page.locator('main section button').first();
    await expect(recheckBtn).toBeDisabled();
    await expect(recheckBtn).toContainText('Đang kiểm tra…');

    const loadingViScreenshot = 'state-loading-390x844-vi.png';
    await page.screenshot({ path: path.join(SCREENSHOT_DIR, loadingViScreenshot), fullPage: true });
    const loadingViMetrics = await collectLayoutMetrics(page);

    // Chuyển sang tiếng Nhật ngay trong lúc đang Loading
    await page.getByRole('button', { name: '日本語' }).click();
    await expect(page.locator('[role="status"]')).toContainText('接続状態を確認しています');
    await expect(recheckBtn).toBeDisabled();
    await expect(recheckBtn).toContainText('確認中…');

    const loadingJaScreenshot = 'state-loading-390x844-ja.png';
    await page.screenshot({ path: path.join(SCREENSHOT_DIR, loadingJaScreenshot), fullPage: true });

    // Mở khóa mock để request hoàn tất sạch sẽ
    releaseRequests();
    await expect(page.locator('[role="status"]')).toContainText('3/3 コンポーネント接続済み');
    await expect(recheckBtn).toBeEnabled();

    persistStateCheck({
      scenario: 'loading-390x844',
      viVerified: true,
      jaVerified: true,
      hasHorizontalOverflow: loadingViMetrics.hasHorizontalOverflow,
      screenshots: [
        `docs/ijca/testing/T003B/after/screenshots/${loadingViScreenshot}`,
        `docs/ijca/testing/T003B/after/screenshots/${loadingJaScreenshot}`,
      ],
    });
  });

  test('Backend unreachable error state (mocked abort) on Mobile 390x844 [VI & JA]', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 });

    await page.route('**/internal/system-check', (route) => route.abort('failed'));
    await page.route('**/actuator/health', (route) => route.abort('failed'));

    await page.goto('/', { waitUntil: 'networkidle' });
    await disableOverflowXHidden(page);

    // Kiểm tra trạng thái lỗi tiếng Việt
    await expect(page.locator('[role="status"]')).toContainText('Không thể kết nối tới Backend API');
    await expect(page.locator('[role="alert"]')).toBeVisible();
    await expect(page.getByText('Không thể kết nối', { exact: true })).toHaveCount(2);

    const errViMetrics = await collectLayoutMetrics(page);
    const errViScreenshot = 'state-error-backend-390x844-vi.png';
    await page.screenshot({ path: path.join(SCREENSHOT_DIR, errViScreenshot), fullPage: true });

    // Chuyển sang tiếng Nhật
    await page.getByRole('button', { name: '日本語' }).click();
    await expect(page.locator('[role="status"]')).toContainText('Backend API に接続できません');
    await expect(page.locator('[role="alert"]')).toBeVisible();
    await expect(page.getByText('接続できません', { exact: true })).toHaveCount(2);

    const errJaMetrics = await collectLayoutMetrics(page);
    const errJaScreenshot = 'state-error-backend-390x844-ja.png';
    await page.screenshot({ path: path.join(SCREENSHOT_DIR, errJaScreenshot), fullPage: true });

    const backendErrorDetailInVi = errViMetrics.serviceRows[1]?.techText || '';
    const backendErrorDetailInJa = errJaMetrics.serviceRows[1]?.techText || '';

    // Kiểm tra JSON Accordion khi lỗi không rò rỉ chuỗi tiếng Việt cứng
    const accordionButton = page.locator('button[aria-controls="api-response-panel"]');
    await accordionButton.click();
    const errorJsonText = await page.locator('#api-response-panel pre').first().innerText();
    await accordionButton.click();

    persistStateCheck({
      scenario: 'error-backend-390x844',
      viVerified: true,
      jaVerified: true,
      viOverflow: errViMetrics.hasHorizontalOverflow,
      jaOverflow: errJaMetrics.hasHorizontalOverflow,
      backendErrorDetailInVi,
      backendErrorDetailInJa,
      errorJsonContainsNetworkCode: errorJsonText.includes('NETWORK_ERROR'),
      screenshots: [
        `docs/ijca/testing/T003B/after/screenshots/${errViScreenshot}`,
        `docs/ijca/testing/T003B/after/screenshots/${errJaScreenshot}`,
      ],
    });

    expect(errViMetrics.hasHorizontalOverflow).toBe(false);
    expect(errJaMetrics.hasHorizontalOverflow).toBe(false);
    expect(backendErrorDetailInVi, 'Không hiển thị Failed to fetch thô ở bản VI').not.toContain('Failed to fetch');
    expect(backendErrorDetailInVi, 'Thông báo lỗi mạng bản VI phải qua i18n').toBe('Không thể kết nối tới máy chủ Backend');
    expect(backendErrorDetailInJa, 'Không hiển thị Failed to fetch thô ở bản JA').not.toContain('Failed to fetch');
    expect(backendErrorDetailInJa, 'Thông báo lỗi mạng bản JA phải bằng tiếng Nhật').toBe('Backend サーバーに接続できません');
    expect(errorJsonText, 'JSON lỗi phải chuẩn hóa bằng mã lỗi kỹ thuật, không chứa chuỗi Việt cứng').toContain('NETWORK_ERROR');
    expect(errorJsonText).not.toContain('Không thể kết nối');
  });

  test('Database degraded state (mocked DB down) on Mobile 390x844 [VI & JA]', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 });

    await page.route('**/internal/system-check', (route) =>
      route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          status: 'DEGRADED',
          service: 'ijca-backend',
          database: {
            connected: false,
            product: 'PostgreSQL',
            version: '16.4',
            databaseName: 'ijca_db',
          },
        }),
      })
    );
    await page.route('**/actuator/health', (route) =>
      route.fulfill({
        status: 503,
        contentType: 'application/json',
        body: JSON.stringify({ status: 'DOWN' }),
      })
    );

    await page.goto('/', { waitUntil: 'networkidle' });
    await disableOverflowXHidden(page);

    // VI
    await expect(page.locator('[role="status"]')).toContainText('Phát hiện sự cố kết nối cơ sở dữ liệu');
    await expect(page.locator('[role="alert"]')).toBeVisible();
    await expect(page.getByText('Suy giảm', { exact: true })).toHaveCount(1);
    await expect(page.getByText('Không thể kết nối', { exact: true })).toHaveCount(1);
    const degViMetrics = await collectLayoutMetrics(page);
    const degViScreenshot = 'state-degraded-db-390x844-vi.png';
    await page.screenshot({ path: path.join(SCREENSHOT_DIR, degViScreenshot), fullPage: true });

    // JA
    await page.getByRole('button', { name: '日本語' }).click();
    await expect(page.locator('[role="status"]')).toContainText('データベース接続に問題があります');
    await expect(page.locator('[role="alert"]')).toBeVisible();
    await expect(page.getByText('一部障害', { exact: true })).toHaveCount(1);
    await expect(page.getByText('接続できません', { exact: true })).toHaveCount(1);
    const degJaMetrics = await collectLayoutMetrics(page);
    const degJaScreenshot = 'state-degraded-db-390x844-ja.png';
    await page.screenshot({ path: path.join(SCREENSHOT_DIR, degJaScreenshot), fullPage: true });

    persistStateCheck({
      scenario: 'degraded-db-390x844',
      viVerified: true,
      jaVerified: true,
      viOverflow: degViMetrics.hasHorizontalOverflow,
      jaOverflow: degJaMetrics.hasHorizontalOverflow,
      screenshots: [
        `docs/ijca/testing/T003B/after/screenshots/${degViScreenshot}`,
        `docs/ijca/testing/T003B/after/screenshots/${degJaScreenshot}`,
      ],
    });

    expect(degViMetrics.hasHorizontalOverflow).toBe(false);
    expect(degJaMetrics.hasHorizontalOverflow).toBe(false);
  });
});
