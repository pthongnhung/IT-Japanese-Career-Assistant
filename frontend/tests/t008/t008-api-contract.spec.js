import { expect, test } from '@playwright/test';
import { SAMPLE_JD_T007 } from '../../src/constants/jobDescription.js';

const HARNESS_URL = '/tests/e2e/fixtures/t007-contract-harness.html?mode=auth';

const V1_ID = '11111111-1111-4111-8111-111111111111';
const V2_ID = '11111111-1111-4111-8111-111111111112';
const V3_ID = '11111111-1111-4111-8111-111111111113';
const JOB_ID = '22222222-2222-4222-8222-222222222222';
const REQ_JAVA_ID = '33333333-3333-4333-8333-333333333331';
const REQ_SPRING_ID = '33333333-3333-4333-8333-333333333332';
const REQ_V2_JAVA_ID = '44444444-4444-4444-8444-444444444441';

const JAVA_QUOTE = 'Javaの基礎知識は必須です';
const SPRING_QUOTE = 'Spring Bootを使った開発経験';

function buildV1JobResponse() {
  const jStart = SAMPLE_JD_T007.indexOf(JAVA_QUOTE);
  const sStart = SAMPLE_JD_T007.indexOf(SPRING_QUOTE);
  return {
    jobId: JOB_ID,
    state: 'SUCCEEDED',
    result: {
      jdVersionId: V1_ID,
      rootId: V1_ID,
      rev: 1,
      originalText: SAMPLE_JD_T007,
      sourceUrl: 'https://careers.example.co.jp/jobs/backend',
      taskLang: 'ja',
      feedbackLang: 'vi',
      approvedAt: null,
      draft: true,
      requirements: [
        {
          id: REQ_JAVA_ID,
          seq: 1,
          category: 'MUST',
          text: 'Yêu cầu bắt buộc về Java',
          quote: JAVA_QUOTE,
          startOffset: jStart,
          endOffset: jStart + JAVA_QUOTE.length,
          skillCode: 'JAVA',
          draft: true,
        },
        {
          id: REQ_SPRING_ID,
          seq: 2,
          category: 'PREFERRED',
          text: 'Ưu tiên kinh nghiệm Spring Boot',
          quote: SPRING_QUOTE,
          startOffset: sStart,
          endOffset: sStart + SPRING_QUOTE.length,
          skillCode: 'SPRING_BOOT',
          draft: true,
        },
      ],
    },
  };
}

test.describe('T008 AUX-013 PUT /api/v1/job-descriptions/{id}/requirements Contract Tests (HTTP Mock)', () => {
  test('Sends strict AUX-013 payload (confirmed only, no extra fields), retries network with same Idempotency-Key & chains v1 -> v2 -> v3', async ({
    page,
  }) => {
    const putCalls = [];
    let failFirstPut = true;

    await page.route('**/api/v1/job-descriptions', async (route) => {
      await route.fulfill({
        status: 202,
        contentType: 'application/json',
        body: JSON.stringify({ jdVersionId: V1_ID, jobId: JOB_ID }),
      });
    });

    await page.route('**/api/v1/jobs/*', async (route) => {
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify(buildV1JobResponse()),
      });
    });

    await page.route('**/api/v1/job-descriptions/*/requirements', async (route) => {
      const req = route.request();
      putCalls.push({
        url: req.url(),
        headers: req.headers(),
        body: req.postDataJSON(),
      });

      if (failFirstPut) {
        failFirstPut = false;
        await route.abort('failed');
        return;
      }

      const isV2Base = req.url().includes(V2_ID);
      const jStart = SAMPLE_JD_T007.indexOf(JAVA_QUOTE);
      await route.fulfill({
        status: 200,
        headers: { ETag: isV2Base ? '"v3"' : '"v2"' },
        contentType: 'application/json',
        body: JSON.stringify({
          jdVersionId: isV2Base ? V3_ID : V2_ID,
          rootId: V1_ID,
          parentId: isV2Base ? V2_ID : V1_ID,
          rev: isV2Base ? 3 : 2,
          originalText: SAMPLE_JD_T007,
          sourceUrl: 'https://careers.example.co.jp/jobs/backend',
          taskLang: 'ja',
          feedbackLang: 'vi',
          approvedAt: '2026-12-28T06:00:00Z',
          draft: false,
          requirements: [
            {
              id: isV2Base ? '55555555-5555-4555-8555-555555555551' : REQ_V2_JAVA_ID,
              sourceRequirementId: isV2Base ? REQ_V2_JAVA_ID : REQ_JAVA_ID,
              seq: 1,
              category: 'MUST',
              text: req.postDataJSON().requirements[0].text,
              quote: JAVA_QUOTE,
              startOffset: jStart,
              endOffset: jStart + JAVA_QUOTE.length,
              skillCode: 'JAVA',
              draft: false,
            },
          ],
          decisions: [],
          confirmedCount: isV2Base ? 0 : 1,
          editedCount: isV2Base ? 1 : 0,
          removedCount: isV2Base ? 0 : 1,
          addedCount: 0,
        }),
      });
    });

    await page.goto(HARNESS_URL, { waitUntil: 'networkidle' });
    await page.getByTestId('jd-textarea').fill(SAMPLE_JD_T007);
    await page.getByTestId('jd-permission-checkbox').check();
    await page.getByTestId('jd-submit-btn').click();

    const cards = page.getByTestId('jd-requirement-card');
    await expect(cards).toHaveCount(2);

    // Xác nhận dòng Java, bỏ dòng Spring Boot
    await cards.nth(0).getByTestId('jd-req-confirm-btn').click();
    await cards.nth(1).getByTestId('jd-req-remove-btn').click();

    // Lần 1 mất mạng -> giữ nguyên lựa chọn duyệt, bấm Thử lại giữ đúng Idempotency-Key
    await page.getByTestId('jd-approve-btn').click();
    await expect(page.getByTestId('jd-approve-feedback')).toHaveAttribute('data-feedback-type', 'network');
    await expect(cards.nth(0)).toHaveAttribute('data-review-status', 'confirmed');
    await expect(cards.nth(1)).toHaveAttribute('data-review-status', 'removed');

    await page.getByTestId('jd-approve-retry-btn').click();
    await expect(page.getByTestId('jd-approve-feedback')).toHaveAttribute('data-feedback-type', 'success');
    await expect(page.getByTestId('jd-status-pill')).toContainText('v2');

    // Kiểm tra chặt chẽ hợp đồng AUX-013 cho 2 lần PUT v1 -> v2
    expect(putCalls).toHaveLength(2);
    expect(putCalls[0].url).toContain(`/api/v1/job-descriptions/${V1_ID}/requirements`);
    expect(putCalls[0].headers['idempotency-key']).toBe(putCalls[1].headers['idempotency-key']);
    expect(putCalls[0].headers['idempotency-key'].length).toBeGreaterThanOrEqual(16);
    expect(Object.keys(putCalls[0].body)).toEqual(['requirements']);
    expect(putCalls[0].body.requirements).toHaveLength(1);
    expect(Object.keys(putCalls[0].body.requirements[0]).sort()).toEqual([
      'category',
      'id',
      'quote',
      'text',
    ]);
    expect(putCalls[0].body.requirements[0].id).toBe(REQ_JAVA_ID);

    // Chỉnh sửa tiếp trên v2 -> chốt v3 gửi PUT với {id} = V2_ID (rev > 1)
    const v2Card = page.getByTestId('jd-requirement-card').first();
    await v2Card.getByTestId('jd-req-edit-btn').click();
    await v2Card.getByTestId('jd-req-edit-text').fill('Java bắt buộc (bản v3)');
    await v2Card.getByTestId('jd-req-edit-save-btn').click();
    await v2Card.getByTestId('jd-req-confirm-btn').click();
    await page.getByTestId('jd-approve-btn').click();

    await expect(page.getByTestId('jd-status-pill')).toContainText('v3');
    expect(putCalls).toHaveLength(3);
    expect(putCalls[2].url).toContain(`/api/v1/job-descriptions/${V2_ID}/requirements`);
    expect(putCalls[2].body.requirements[0].id).toBe(REQ_V2_JAVA_ID);
  });

  test('Handles 409 VERSION_CONFLICT, 412 VERSION_CONFLICT, 403 permission, 404 not found, 409 IDEMPOTENCY_CONFLICT & double-submit lock while preserving draft', async ({
    page,
  }) => {
    let scenario = 'CONFLICT_409';
    let putCount = 0;
    let releasePendingPut = null;

    await page.route('**/api/v1/job-descriptions', async (route) => {
      await route.fulfill({
        status: 202,
        contentType: 'application/json',
        body: JSON.stringify({ jdVersionId: V1_ID, jobId: JOB_ID }),
      });
    });

    await page.route('**/api/v1/jobs/*', async (route) => {
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify(buildV1JobResponse()),
      });
    });

    await page.route('**/api/v1/job-descriptions/*/requirements', async (route) => {
      putCount += 1;
      if (scenario === 'CONFLICT_409') {
        await route.fulfill({
          status: 409,
          contentType: 'application/problem+json',
          body: JSON.stringify({ code: 'VERSION_CONFLICT', messageKey: 'jd.version.conflict' }),
        });
      } else if (scenario === 'CONFLICT_412') {
        await route.fulfill({
          status: 412,
          contentType: 'application/problem+json',
          body: JSON.stringify({ code: 'VERSION_CONFLICT', messageKey: 'jd.version.conflict' }),
        });
      } else if (scenario === 'FORBIDDEN_403') {
        await route.fulfill({
          status: 403,
          contentType: 'application/problem+json',
          body: JSON.stringify({
            code: 'CONTENT_PERMISSION_REQUIRED',
            messageKey: 'jd.content_permission.required',
          }),
        });
      } else if (scenario === 'IDEM_409') {
        await route.fulfill({
          status: 409,
          contentType: 'application/problem+json',
          body: JSON.stringify({ code: 'IDEMPOTENCY_CONFLICT', messageKey: 'idempotency.conflict' }),
        });
      } else {
        await new Promise((resolve) => {
          releasePendingPut = resolve;
        });
        await route.fulfill({
          status: 404,
          contentType: 'application/problem+json',
          body: JSON.stringify({ code: 'RESOURCE_NOT_FOUND', messageKey: 'jd.not_found' }),
        });
      }
    });

    await page.goto(HARNESS_URL, { waitUntil: 'networkidle' });
    await page.getByTestId('jd-textarea').fill(SAMPLE_JD_T007);
    await page.getByTestId('jd-permission-checkbox').check();
    await page.getByTestId('jd-submit-btn').click();

    const cards = page.getByTestId('jd-requirement-card');
    // Chỉnh nhẹ tiêu chí dòng 1 rồi xác nhận để kiểm chứng giữ cả nội dung chỉnh sửa sau 409 và 412
    await cards.nth(0).getByTestId('jd-req-edit-btn').click();
    await cards.nth(0).getByTestId('jd-req-edit-text').fill('Java bắt buộc (bản nháp chưa lưu)');
    await cards.nth(0).getByTestId('jd-req-edit-save-btn').click();
    await cards.nth(0).getByTestId('jd-req-confirm-btn').click();
    await cards.nth(1).getByTestId('jd-req-remove-btn').click();

    const approveBtn = page.getByTestId('jd-approve-btn');

    // 1. 409 VERSION_CONFLICT -> giữ nguyên trạng thái duyệt & nội dung chỉnh sửa
    await approveBtn.click();
    await expect(page.getByTestId('jd-approve-feedback')).toHaveAttribute('data-feedback-type', 'conflict');
    await expect(cards.nth(0)).toHaveAttribute('data-review-status', 'confirmed');
    await expect(cards.nth(0)).toContainText('Java bắt buộc (bản nháp chưa lưu)');
    await expect(cards.nth(1)).toHaveAttribute('data-review-status', 'removed');

    // 2. 412 VERSION_CONFLICT (BR-030) -> T008-L04: xác minh giữ nguyên bản nháp sau 412
    scenario = 'CONFLICT_412';
    await approveBtn.click();
    await expect(page.getByTestId('jd-approve-feedback')).toHaveAttribute('data-feedback-type', 'conflict');
    await expect(cards.nth(0)).toHaveAttribute('data-review-status', 'confirmed');
    await expect(cards.nth(0)).toContainText('Java bắt buộc (bản nháp chưa lưu)');
    await expect(cards.nth(1)).toHaveAttribute('data-review-status', 'removed');
    await expect(page.getByTestId('jd-textarea')).toHaveValue(SAMPLE_JD_T007);

    // 3. 403 CONTENT_PERMISSION_REQUIRED
    scenario = 'FORBIDDEN_403';
    await approveBtn.click();
    await expect(page.getByTestId('jd-approve-feedback')).toHaveAttribute(
      'data-feedback-type',
      'permissionDenied'
    );

    // 4. 409 IDEMPOTENCY_CONFLICT
    scenario = 'IDEM_409';
    await approveBtn.click();
    await expect(page.getByTestId('jd-approve-feedback')).toHaveAttribute(
      'data-feedback-type',
      'idempotencyConflict'
    );

    // 5. Double-submit lock + 404 RESOURCE_NOT_FOUND
    scenario = 'NOT_FOUND_404';
    const before = putCount;
    await approveBtn.click();
    await expect(approveBtn).toBeDisabled();
    await approveBtn.click({ force: true });
    expect(putCount - before).toBe(1);
    releasePendingPut?.();
    await expect(page.getByTestId('jd-approve-feedback')).toHaveAttribute('data-feedback-type', 'notFound');
    expect(putCount - before).toBe(1);
  });
});
