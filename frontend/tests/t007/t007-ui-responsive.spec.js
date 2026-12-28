import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { expect, test } from '@playwright/test';
import {
  SAMPLE_JD_NO_JLPT,
  SAMPLE_JD_T007,
  simulateLocalJdExtraction,
} from '../../src/constants/jobDescription.js';
import { GUEST_PREFERENCES_STORAGE_KEY } from '../../src/services/preferencesStorage.js';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const SCREENSHOT_DIR = path.resolve(__dirname, '../../../docs/ijca/testing/T007/screenshots');
const METRICS_FILE = path.resolve(__dirname, '../../../docs/ijca/testing/T007/metrics.json');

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

test.describe('T007 Responsive UI, TC-049, TC-050, Highlighting & I18N-04 IME', () => {
  for (const vp of VIEWPORTS) {
    for (const lang of ['vi', 'ja']) {
      test(`Responsive ${vp.name} (${lang.toUpperCase()}) has zero overflow, clean header & zero console errors`, async ({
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

        // Dán mẫu T007 và chạy tách nháp để chụp trạng thái có đủ danh sách + tô sáng nguồn
        await page.getByTestId('demo-load-t007').click();
        await page.getByTestId('jd-submit-btn').click();
        await expect(page.getByTestId('jd-requirements-list')).toBeVisible();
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

        // Chụp ảnh đối chiếu với Stitch cho các kích thước chính
        if (
          (vp.name === 'desktop-1366x650' && lang === 'vi') ||
          (vp.name === 'desktop-1280x620' && lang === 'vi') ||
          (vp.name === 'mobile-390x844' && lang === 'ja') ||
          (vp.name === 'mobile-360x800' && lang === 'ja')
        ) {
          await page.screenshot({
            path: path.join(SCREENSHOT_DIR, `react-T007-${vp.name}-${lang}.png`),
            fullPage: true,
          });
        }
      });
    }
  }

  test('TC-049 & repeated phrase: highlights exact [startOffset, endOffset) in verbatim JD and never sends or persists JD externally in demo mode', async ({
    page,
  }) => {
    const consoleLogs = [];
    const capturedRequests = [];
    let currentPhase = 'initial';

    // L09: Theo dõi toàn bộ request mạng ngay từ TRƯỚC khi mở trang demo
    page.on('request', (req) => {
      capturedRequests.push({
        phase: currentPhase,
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

    // Bắt đầu pha thao tác nhập và phân tích JD
    currentPhase = 'interaction';

    await page.getByTestId('demo-load-t007').click();
    await page.getByTestId('jd-submit-btn').click();

    const cards = page.getByTestId('jd-requirement-card');
    await expect(cards).toHaveCount(3);

    // Java = MUST, Spring Boot = PREFERRED, N2 = PREFERRED
    await expect(cards.nth(0)).toHaveAttribute('data-category', 'MUST');
    await expect(cards.nth(0)).toHaveAttribute('data-skill-code', 'JAVA');
    await expect(cards.nth(1)).toHaveAttribute('data-category', 'PREFERRED');
    await expect(cards.nth(1)).toHaveAttribute('data-skill-code', 'SPRING_BOOT');
    await expect(cards.nth(2)).toHaveAttribute('data-category', 'PREFERRED');
    await expect(cards.nth(2)).toHaveAttribute('data-skill-code', 'JLPT_N2');

    // Click từng yêu cầu -> tô sáng đúng lát cắt trong JD nguyên văn
    for (let i = 0; i < 3; i += 1) {
      await cards.nth(i).click();
      const start = Number(await cards.nth(i).getAttribute('data-start'));
      const end = Number(await cards.nth(i).getAttribute('data-end'));
      const mark = page.getByTestId('jd-source-highlight');
      await expect(mark).toHaveAttribute('data-start', String(start));
      await expect(mark).toHaveAttribute('data-end', String(end));
      await expect(mark).toHaveText(SAMPLE_JD_T007.slice(start, end));
    }

    // Kiểm tra không lộ nội dung JD vào localStorage, sessionStorage, URL hay console
    const storageDump = await page.evaluate(() => ({
      local: JSON.stringify(window.localStorage),
      session: JSON.stringify(window.sessionStorage),
      href: window.location.href,
    }));
    expect(storageDump.local).not.toContain('バックエンド開発インターン');
    expect(storageDump.session).not.toContain('バックエンド開発インターン');
    expect(storageDump.href).not.toContain('バックエンド');
    expect(consoleLogs.join('\n')).not.toContain('バックエンド開発インターン');

    // Kiểm tra cụm từ lặp lại 2 lần ở hai mục khác nhau -> offset tách biệt rõ ràng
    const repeatedJd =
      '[MUST]\nJava backend development.\n[PREFERRED]\nJava backend development.\nPostgreSQL và Docker là lợi thế.';
    await page.getByTestId('jd-textarea').fill(repeatedJd);
    await page.getByTestId('jd-submit-btn').click();

    const javaCards = page.locator('[data-testid="jd-requirement-card"][data-skill-code="JAVA"]');
    await expect(javaCards).toHaveCount(2);

    const start1 = Number(await javaCards.nth(0).getAttribute('data-start'));
    const end1 = Number(await javaCards.nth(0).getAttribute('data-end'));
    const start2 = Number(await javaCards.nth(1).getAttribute('data-start'));
    const end2 = Number(await javaCards.nth(1).getAttribute('data-end'));

    expect(start2).toBeGreaterThan(end1);
    await javaCards.nth(1).click();
    await expect(page.getByTestId('jd-source-highlight')).toHaveAttribute('data-start', String(start2));
    await expect(page.getByTestId('jd-source-highlight')).toHaveAttribute('data-end', String(end2));
    await expect(page.getByTestId('jd-source-highlight')).toHaveText(repeatedJd.slice(start2, end2));

    // L09: Phân loại minh bạch toàn bộ request mạng từ lúc trước khi mở trang đến hết thao tác demo
    const isAllowedStaticAsset = (r) => {
      if (r.method !== 'GET') return false;
      let parsed;
      try {
        parsed = new URL(r.url);
      } catch {
        return false;
      }
      if (
        parsed.origin === 'http://localhost:5173' &&
        !parsed.pathname.startsWith('/api/') &&
        !parsed.pathname.startsWith('/internal/') &&
        !parsed.pathname.startsWith('/actuator/')
      ) {
        return true;
      }
      if (parsed.origin === 'https://fonts.googleapis.com' && r.resourceType === 'stylesheet') {
        return true;
      }
      if (parsed.origin === 'https://fonts.gstatic.com' && r.resourceType === 'font') {
        return true;
      }
      return false;
    };

    const nonStaticRequests = capturedRequests.filter((r) => !isAllowedStaticAsset(r));
    const jdApiOrJobRequests = capturedRequests.filter(
      (r) => r.url.includes('/api/v1/job-descriptions') || r.url.includes('/api/v1/jobs')
    );
    const sourceUrlRequests = capturedRequests.filter((r) =>
      r.url.includes('careers.example.co.jp')
    );
    const sensitiveNeedles = [
      'バックエンド開発インターン',
      'Javaの基礎知識は必須です',
      'Java backend development',
      'careers.example.co.jp',
    ];
    const leakedRequests = capturedRequests.filter((r) => {
      const serialized = `${r.url}\n${JSON.stringify(r.headers)}\n${r.postData}`;
      return sensitiveNeedles.some((needle) => serialized.includes(needle));
    });

    expect(nonStaticRequests, 'Không phát sinh request bất thường / API / XHR trong chế độ demo').toEqual([]);
    expect(jdApiOrJobRequests, 'Không gửi POST JD hay polling jobs trong chế độ demo').toEqual([]);
    expect(sourceUrlRequests, 'Không truy cập sourceUrl trong chế độ demo').toEqual([]);
    expect(leakedRequests, 'Không rò rỉ nội dung JD qua URL, headers hoặc body').toEqual([]);
  });

  test('TC-050: JD omitting JLPT marks Japanese level as UNCLEAR with empty quote and never infers N2', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1366, height: 650 });
    await page.goto('/job-descriptions?demo=1', { waitUntil: 'networkidle' });

    await page.getByTestId('jd-textarea').fill(SAMPLE_JD_NO_JLPT);
    await page.getByTestId('jd-permission-checkbox').check();
    await page.getByTestId('jd-submit-btn').click();

    const cards = page.getByTestId('jd-requirement-card');
    await expect(cards.first()).toBeVisible();

    const jpCard = page.locator('[data-testid="jd-requirement-card"][data-skill-code="JAPANESE_LEVEL"]');
    await expect(jpCard).toHaveCount(1);
    await expect(jpCard).toHaveAttribute('data-category', 'UNCLEAR');
    await expect(jpCard.getByTestId('jd-requirement-no-quote')).toBeVisible();

    // Không tự suy diễn bất kỳ cấp JLPT nào
    await expect(page.locator('[data-testid="jd-requirement-card"][data-skill-code^="JLPT_"]')).toHaveCount(0);
  });

  test('Validation boundaries: 49 chars, invalid HTTP URL, missing permission checkbox', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1280, height: 620 });
    await page.goto('/job-descriptions?demo=1', { waitUntil: 'networkidle' });

    await page.getByTestId('jd-textarea').fill('a'.repeat(49));
    await page.getByTestId('jd-source-url').fill('http://not-https.example.com/job');
    await page.getByTestId('jd-submit-btn').click();

    await expect(page.getByTestId('jd-text-error')).toBeVisible();
    await expect(page.getByTestId('jd-url-error')).toBeVisible();
    await expect(page.getByTestId('jd-permission-error')).toBeVisible();

    // Đủ 50 ký tự + URL HTTPS hợp lệ + tích quyền -> chạy trích xuất thành công
    await page.getByTestId('jd-textarea').fill('Java '.repeat(10));
    await page.getByTestId('jd-source-url').fill('https://careers.example.co.jp/jobs/123');
    await page.getByTestId('jd-permission-checkbox').check();
    await page.getByTestId('jd-submit-btn').click();

    await expect(page.getByTestId('jd-text-error')).toHaveCount(0);
    await expect(page.getByTestId('jd-url-error')).toHaveCount(0);
    await expect(page.getByTestId('jd-permission-error')).toHaveCount(0);
    await expect(page.getByTestId('jd-requirements-list')).toBeVisible();
  });

  test('I18N-04: switching VI -> JA during active Japanese IME composition preserves draft, focus and text', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1280, height: 620 });
    await page.goto('/job-descriptions?demo=1', { waitUntil: 'networkidle' });

    const textarea = page.getByTestId('jd-textarea');
    await textarea.click();
    await textarea.fill('バックエンド開発インターン：');

    const cdp = await page.context().newCDPSession(page);
    await cdp.send('Input.imeSetComposition', {
      text: 'よやく',
      selectionStart: 3,
      selectionEnd: 3,
    });

    // Chuyển đổi ngôn ngữ UI từ VI sang JA ngay trong khi đang ghép IME:
    // PreferencesContext cố ý hoãn dựng lại nhãn tới sau compositionend (I18N-04) để không làm gãy phiên gõ
    await page.getByRole('button', { name: '日本語' }).click();
    await expect(textarea).toBeFocused();
    await expect(page.locator('html')).toHaveAttribute('lang', 'vi');

    // Kết thúc IME thành 予約 -> nhãn UI chuyển sang JA, giữ nguyên bản nháp + focus + các tùy chọn còn lại
    await cdp.send('Input.insertText', { text: '予約' });

    await expect(page.locator('html')).toHaveAttribute('lang', 'ja');
    const finalValue = await textarea.inputValue();
    expect(finalValue).toBe('バックエンド開発インターン：予約');
    await expect(textarea).toBeFocused();

    const storedPrefs = await page.evaluate((storageKey) => {
      try {
        return JSON.parse(window.localStorage.getItem(storageKey) || '{}');
      } catch {
        return {};
      }
    }, GUEST_PREFERENCES_STORAGE_KEY);
    expect(storedPrefs.uiLang).toBe('ja');
    expect(storedPrefs.taskLang).toBe('ja');
    expect(storedPrefs.feedbackLang).toBe('vi');
    expect(storedPrefs.zone).toBe('Asia/Ho_Chi_Minh');
  });

  test('L07 sync: Frontend local extractor recognizes MUST/[MUST]/MUST:/REQUIRED/REQUIRED QUALIFICATIONS/PREFERRED and ignores mid-sentence keywords', async () => {
    const mustHeadings = [
      'MUST',
      '[MUST]',
      'MUST:',
      'REQUIRED',
      'REQUIRED QUALIFICATIONS',
    ];
    for (const heading of mustHeadings) {
      const jd = `${heading}\nJava backend development.\nPREFERRED\nDocker container workflow.\n`;
      const extracted = simulateLocalJdExtraction(jd, 'vi');
      const javaReq = extracted.find((r) => r.skillCode === 'JAVA');
      const dockerReq = extracted.find((r) => r.skillCode === 'DOCKER');

      expect(javaReq?.category).toBe('MUST');
      expect(jd.slice(javaReq.startOffset, javaReq.endOffset)).toBe('Java backend development');
      expect(dockerReq?.category).toBe('PREFERRED');
      expect(jd.slice(dockerReq.startOffset, dockerReq.endOffset)).toBe('Docker container workflow');
    }

    const midSentenceJd =
      'PREFERRED\nOur engineering team says candidates must keep code clean.\nSpring Boot experience.\nAnother note mentions preferred style.\nPostgreSQL experience.\n';
    const midExtracted = simulateLocalJdExtraction(midSentenceJd, 'vi');
    const springReq = midExtracted.find((r) => r.skillCode === 'SPRING_BOOT');
    const pgReq = midExtracted.find((r) => r.skillCode === 'POSTGRESQL');

    expect(springReq?.category).toBe('PREFERRED');
    expect(midSentenceJd.slice(springReq.startOffset, springReq.endOffset)).toBe('Spring Boot experience');
    expect(pgReq?.category).toBe('PREFERRED');
    expect(midSentenceJd.slice(pgReq.startOffset, pgReq.endOffset)).toBe('PostgreSQL experience');
  });
});
