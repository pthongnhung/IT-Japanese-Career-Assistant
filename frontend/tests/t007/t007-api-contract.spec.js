import { expect, test } from '@playwright/test';
import { SAMPLE_JD_T007 } from '../../src/constants/jobDescription.js';

const HARNESS_URL = '/tests/e2e/fixtures/t007-contract-harness.html?mode=auth';

test.describe('T007 API-025 & API-015 Contract Tests (Mocked HTTP)', () => {
  test('POST 202 shows processing (not complete) then polls GET /api/v1/jobs/{id} until SUCCEEDED; payload strictly matches schema', async ({
    page,
  }) => {
    const postRequests = [];
    let pollCount = 0;

    await page.route('**/api/v1/job-descriptions', async (route) => {
      const req = route.request();
      postRequests.push({
        method: req.method(),
        headers: req.headers(),
        body: req.postDataJSON(),
      });
      await route.fulfill({
        status: 202,
        contentType: 'application/json',
        body: JSON.stringify({
          jdVersionId: '11111111-1111-4111-8111-111111111111',
          jobId: '22222222-2222-4222-8222-222222222222',
        }),
      });
    });

    const expectedQuote = 'Javaの基礎知識は必須です';
    const expectedStart = SAMPLE_JD_T007.indexOf(expectedQuote);
    const expectedEnd = expectedStart + expectedQuote.length;

    await page.route('**/api/v1/jobs/*', async (route) => {
      pollCount += 1;
      if (pollCount === 1) {
        await new Promise((r) => setTimeout(r, 120));
        await route.fulfill({
          status: 200,
          contentType: 'application/json',
          body: JSON.stringify({
            jobId: '22222222-2222-4222-8222-222222222222',
            state: 'QUEUED',
            retryAfter: 1,
          }),
        });
        return;
      }
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          jobId: '22222222-2222-4222-8222-222222222222',
          state: 'SUCCEEDED',
          result: {
            jdVersionId: '11111111-1111-4111-8111-111111111111',
            rootId: '11111111-1111-4111-8111-111111111111',
            rev: 1,
            originalText: SAMPLE_JD_T007,
            sourceUrl: 'https://careers.example.co.jp/jobs/backend',
            taskLang: 'ja',
            feedbackLang: 'vi',
            approvedAt: null,
            draft: true,
            requirements: [
              {
                id: '33333333-3333-4333-8333-333333333331',
                seq: 1,
                category: 'MUST',
                text: 'Yêu cầu bắt buộc về Java',
                quote: expectedQuote,
                startOffset: expectedStart,
                endOffset: expectedEnd,
                skillCode: 'JAVA',
                draft: true,
              },
            ],
          },
        }),
      });
    });

    await page.goto(HARNESS_URL, { waitUntil: 'networkidle' });
    await page.getByTestId('jd-textarea').fill(SAMPLE_JD_T007);
    await page.getByTestId('jd-source-url').fill('https://careers.example.co.jp/jobs/backend');
    await page.getByTestId('jd-permission-checkbox').check();

    await page.getByTestId('jd-submit-btn').click();

    // Ngay sau 202 (trong khi GET lần 1 trả QUEUED), UI hiển thị đang xử lý — chưa hiển thị hoàn tất
    await expect(page.getByTestId('jd-processing-banner')).toBeVisible();

    // Khi poll lần 2 trả SUCCEEDED -> hiển thị danh sách nháp & tô sáng nguồn
    await expect(page.getByTestId('jd-requirements-list')).toBeVisible();
    await expect(page.getByTestId('jd-source-highlight')).toHaveText('Javaの基礎知識は必須です');

    expect(postRequests).toHaveLength(1);
    const { headers, body } = postRequests[0];
    expect(headers['authorization']).toBe('Bearer mock-jwt-token-t007-only-for-playwright');
    expect(headers['idempotency-key'].length).toBeGreaterThanOrEqual(16);
    expect(headers['idempotency-key'].length).toBeLessThanOrEqual(128);
    expect(Object.keys(body).sort()).toEqual(['feedbackLang', 'sourceUrl', 'taskLang', 'text']);
    expect(body.ownerId).toBeUndefined();
    expect(body.text).toBe(SAMPLE_JD_T007);
    expect(pollCount).toBe(2);
  });

  test('Network retry reuses exact same Idempotency-Key and preserves draft', async ({ page }) => {
    const keys = [];
    let attempt = 0;

    await page.route('**/api/v1/job-descriptions', async (route) => {
      attempt += 1;
      keys.push(route.request().headers()['idempotency-key']);
      if (attempt === 1) {
        await route.abort('failed');
        return;
      }
      await route.fulfill({
        status: 202,
        contentType: 'application/json',
        body: JSON.stringify({
          jdVersionId: '11111111-1111-4111-8111-111111111111',
          jobId: '22222222-2222-4222-8222-222222222222',
        }),
      });
    });

    const expectedQuote = 'Javaの基礎知識は必須です';
    const expectedStart = SAMPLE_JD_T007.indexOf(expectedQuote);
    const expectedEnd = expectedStart + expectedQuote.length;

    await page.route('**/api/v1/jobs/*', async (route) => {
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          jobId: '22222222-2222-4222-8222-222222222222',
          state: 'SUCCEEDED',
          result: {
            jdVersionId: '11111111-1111-4111-8111-111111111111',
            originalText: SAMPLE_JD_T007,
            draft: true,
            requirements: [],
          },
        }),
      });
    });

    await page.goto(HARNESS_URL, { waitUntil: 'networkidle' });
    await page.getByTestId('jd-textarea').fill(SAMPLE_JD_T007);
    await page.getByTestId('jd-permission-checkbox').check();
    await page.getByTestId('jd-submit-btn').click();

    await expect(page.getByTestId('jd-api-feedback')).toHaveAttribute('data-feedback-type', 'network');
    await expect(page.getByTestId('jd-textarea')).toHaveValue(SAMPLE_JD_T007);

    await page.getByTestId('jd-retry-btn').click();
    await expect(page.getByTestId('jd-requirements-list')).toBeVisible();

    expect(keys).toHaveLength(2);
    expect(keys[0]).toBe(keys[1]);
  });

  test('Handles BR-005 (422 target incomplete), BR-006 (403 permission), BR-004 (404 job), 409 conflict & double-submit lock', async ({
    page,
  }) => {
    let scenario = 'BR005';
    let postCount = 0;
    let releasePendingPost = null;

    await page.route('**/api/v1/job-descriptions', async (route) => {
      postCount += 1;
      if (scenario === 'BR005') {
        await route.fulfill({
          status: 422,
          contentType: 'application/problem+json',
          body: JSON.stringify({ code: 'CAREER_TARGET_INCOMPLETE', messageKey: 'career.target.incomplete' }),
        });
      } else if (scenario === 'BR006') {
        await route.fulfill({
          status: 403,
          contentType: 'application/problem+json',
          body: JSON.stringify({ code: 'CONTENT_PERMISSION_REQUIRED', messageKey: 'jd.content_permission.required' }),
        });
      } else if (scenario === 'CONFLICT409') {
        await route.fulfill({
          status: 409,
          contentType: 'application/problem+json',
          body: JSON.stringify({ code: 'IDEMPOTENCY_CONFLICT', messageKey: 'idempotency.conflict' }),
        });
      } else {
        await new Promise((resolve) => {
          releasePendingPost = resolve;
        });
        await route.fulfill({
          status: 202,
          contentType: 'application/json',
          body: JSON.stringify({
            jdVersionId: '11111111-1111-4111-8111-111111111111',
            jobId: '22222222-2222-4222-8222-222222222222',
          }),
        });
      }
    });

    const expectedQuote = 'Javaの基礎知識は必須です';
    const expectedStart = SAMPLE_JD_T007.indexOf(expectedQuote);
    const expectedEnd = expectedStart + expectedQuote.length;

    await page.route('**/api/v1/jobs/*', async (route) => {
      await route.fulfill({
        status: 404,
        contentType: 'application/problem+json',
        body: JSON.stringify({ code: 'RESOURCE_NOT_FOUND', messageKey: 'job.not_found' }),
      });
    });

    await page.goto(HARNESS_URL, { waitUntil: 'networkidle' });
    await page.getByTestId('jd-textarea').fill(SAMPLE_JD_T007);
    await page.getByTestId('jd-permission-checkbox').check();

    // 1. BR-005 422
    await page.getByTestId('jd-submit-btn').click();
    await expect(page.getByTestId('jd-api-feedback')).toHaveAttribute('data-feedback-type', 'targetIncomplete');
    await page.getByTestId('jd-goto-target-btn').click();
    await expect(page.getByTestId('harness-events')).toContainText('NAV_TARGET');

    // 2. BR-006 403
    scenario = 'BR006';
    await page.getByTestId('jd-submit-btn').click();
    await expect(page.getByTestId('jd-api-feedback')).toHaveAttribute('data-feedback-type', 'permissionDenied');

    // 3. 409 Conflict
    scenario = 'CONFLICT409';
    await page.getByTestId('jd-submit-btn').click();
    await expect(page.getByTestId('jd-api-feedback')).toHaveAttribute('data-feedback-type', 'idempotencyConflict');

    // 4. Double-submit lock + 404 on GET /api/v1/jobs/{id} (BR-004)
    scenario = 'JOB404';
    const beforeDoubleClick = postCount;
    const submitBtn = page.getByTestId('jd-submit-btn');
    await submitBtn.click();
    await expect(submitBtn).toBeDisabled();
    // Bấm cưỡng bức lần 2 ngay trong lúc request đầu tiên đang bay
    await submitBtn.click({ force: true });
    await page.evaluate(() => {
      const form = document.querySelector('form');
      form?.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
    });
    expect(postCount - beforeDoubleClick).toBe(1);
    releasePendingPost?.();
    await expect(page.getByTestId('jd-api-feedback')).toHaveAttribute('data-feedback-type', 'notFound');
    expect(postCount - beforeDoubleClick).toBe(1);
  });
});
