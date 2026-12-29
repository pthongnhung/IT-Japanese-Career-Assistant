import { expect, test } from '@playwright/test';
import { SAMPLE_JD_T009_TC051 } from '../../src/utils/jdMatching.js';

const V1_ID = '11111111-1111-4111-8111-111111111111';
const V2_ID = '11111111-1111-4111-8111-111111111112';
const V3_ID = '11111111-1111-4111-8111-111111111113';
const JOB_ID = '22222222-2222-4222-8222-222222222222';
const PROFILE_V1_ID = '66666666-6666-4666-8666-666666666661';
const TARGET_V1_ID = '77777777-7777-4777-8777-777777777771';
const MATCH_ID_1 = '88888888-8888-4888-8888-888888888881';

const REQ_V1_JAVA = '33333333-3333-4333-8333-333333333331';
const REQ_V1_SQL = '33333333-3333-4333-8333-333333333332';
const REQ_V2_JAVA = '44444444-4444-4444-8444-444444444441';
const REQ_V2_SQL = '44444444-4444-4444-8444-444444444442';

const JAVA_QUOTE = 'Javaの基礎知識は必須です';
const SQL_QUOTE = 'SQL（SELECT / JOIN）を使ったクエリ作成を歓迎します';

const HARNESS_URL = `/tests/e2e/fixtures/t007-contract-harness.html?mode=auth&profileVersionId=${PROFILE_V1_ID}&targetId=${TARGET_V1_ID}`;

function buildV1Job() {
  const jStart = SAMPLE_JD_T009_TC051.indexOf(JAVA_QUOTE);
  const sStart = SAMPLE_JD_T009_TC051.indexOf(SQL_QUOTE);
  return {
    jobId: JOB_ID,
    state: 'SUCCEEDED',
    result: {
      jdVersionId: V1_ID,
      rootId: V1_ID,
      rev: 1,
      originalText: SAMPLE_JD_T009_TC051,
      sourceUrl: null,
      taskLang: 'ja',
      feedbackLang: 'vi',
      approvedAt: null,
      draft: true,
      requirements: [
        {
          id: REQ_V1_JAVA,
          seq: 1,
          category: 'MUST',
          text: 'Yêu cầu bắt buộc Java',
          quote: JAVA_QUOTE,
          startOffset: jStart,
          endOffset: jStart + JAVA_QUOTE.length,
          skillCode: 'JAVA',
          draft: true,
        },
        {
          id: REQ_V1_SQL,
          seq: 2,
          category: 'PREFERRED',
          text: 'Ưu tiên SQL (SELECT và JOIN)',
          quote: SQL_QUOTE,
          startOffset: sStart,
          endOffset: sStart + SQL_QUOTE.length,
          skillCode: 'SQL',
          draft: true,
        },
      ],
    },
  };
}

function buildV2ApprovedResponse(isV3 = false) {
  const jStart = SAMPLE_JD_T009_TC051.indexOf(JAVA_QUOTE);
  const sStart = SAMPLE_JD_T009_TC051.indexOf(SQL_QUOTE);
  return {
    jdVersionId: isV3 ? V3_ID : V2_ID,
    rootId: V1_ID,
    parentId: isV3 ? V2_ID : V1_ID,
    rev: isV3 ? 3 : 2,
    originalText: SAMPLE_JD_T009_TC051,
    sourceUrl: null,
    taskLang: 'ja',
    feedbackLang: 'vi',
    approvedAt: '2026-12-28T14:00:00Z',
    draft: false,
    requirements: [
      {
        id: REQ_V2_JAVA,
        sourceRequirementId: REQ_V1_JAVA,
        seq: 1,
        category: 'MUST',
        text: 'Yêu cầu bắt buộc Java',
        quote: JAVA_QUOTE,
        startOffset: jStart,
        endOffset: jStart + JAVA_QUOTE.length,
        skillCode: 'JAVA',
        draft: false,
      },
      {
        id: REQ_V2_SQL,
        sourceRequirementId: REQ_V1_SQL,
        seq: 2,
        category: 'PREFERRED',
        text: 'Ưu tiên SQL (SELECT và JOIN)',
        quote: SQL_QUOTE,
        startOffset: sStart,
        endOffset: sStart + SQL_QUOTE.length,
        skillCode: 'SQL',
        draft: false,
      },
    ],
    decisions: [],
    confirmedCount: 2,
    editedCount: 0,
    removedCount: 0,
    addedCount: 0,
  };
}

function buildTc051MatchResponse() {
  return {
    matchId: MATCH_ID_1,
    jdVersionId: V2_ID,
    jdRootId: V1_ID,
    jdRev: 2,
    profileVersionId: PROFILE_V1_ID,
    profileRev: 1,
    targetId: TARGET_V1_ID,
    targetRev: 1,
    ruleVersion: 'jd-match-v1',
    numerator: 2.5,
    denominator: 3,
    score: 83.3333,
    insufficientData: false,
    insufficientDataReason: null,
    stale: false,
    sourceDeleted: false,
    hidden: false,
    rerunRequired: false,
    staleReasons: [],
    metCount: 1,
    partialCount: 1,
    needsVerificationCount: 0,
    missingEvidenceCount: 0,
    unclearCount: 0,
    items: [
      {
        itemId: '99999999-9999-4999-8999-999999999992',
        jdRequirementId: REQ_V2_SQL,
        seq: 2,
        category: 'PREFERRED',
        weight: 1,
        criterion: 'Ưu tiên SQL (SELECT và JOIN)',
        quote: SQL_QUOTE,
        status: 'PARTIAL',
        fulfillment: 0.5,
        priorityRank: 4,
        reason: 'Đã có bằng chứng xác nhận phần SELECT, còn thiếu phần JOIN.',
        matchedPart: 'SELECT',
        missingPart: 'JOIN',
        verificationQuestion: 'Bạn đã thực hành SQL phần JOIN chưa?',
        preparationAction: 'Ôn tập truy vấn JOIN.',
        evidences: [
          {
            sourceId: 'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa2',
            sourceType: 'SELF_DECLARED',
            field: 'SKILL',
            label: 'sql-select',
            locator: 'manual:skills',
            confirmed: true,
            status: null,
          },
        ],
        hiddenDueToDeletedSource: false,
      },
      {
        itemId: '99999999-9999-4999-8999-999999999991',
        jdRequirementId: REQ_V2_JAVA,
        seq: 1,
        category: 'MUST',
        weight: 2,
        criterion: 'Yêu cầu bắt buộc Java',
        quote: JAVA_QUOTE,
        status: 'MET',
        fulfillment: 1,
        priorityRank: 6,
        reason: 'Có bằng chứng Java đã xác nhận.',
        matchedPart: 'Java',
        missingPart: null,
        verificationQuestion: null,
        preparationAction: null,
        evidences: [
          {
            sourceId: 'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa1',
            sourceType: 'SELF_DECLARED',
            field: 'SKILL',
            label: 'java-core',
            locator: 'manual:skills',
            confirmed: true,
            status: null,
          },
        ],
        hiddenDueToDeletedSource: false,
      },
    ],
    createdAt: '2026-12-28T14:01:00Z',
  };
}

test.describe('T009 API-026 POST /api/v1/job-descriptions/{id}/matches Contract Tests (HTTP Mock)', () => {
  test('Sends strict API-026 payload (new v2 ids only, no sourceRequirementId or T008 extras), retries network with same Idempotency-Key & renders 83,3% VI / 83.3% JA', async ({
    page,
  }) => {
    const matchCalls = [];
    let failFirstMatch = true;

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
        body: JSON.stringify(buildV1Job()),
      });
    });

    await page.route('**/api/v1/job-descriptions/*/requirements', async (route) => {
      const isV2Base = route.request().url().includes(V2_ID);
      await route.fulfill({
        status: 200,
        headers: { ETag: isV2Base ? '"v3"' : '"v2"' },
        contentType: 'application/json',
        body: JSON.stringify(buildV2ApprovedResponse(isV2Base)),
      });
    });

    await page.route('**/api/v1/job-descriptions/*/matches', async (route) => {
      const req = route.request();
      matchCalls.push({
        url: req.url(),
        headers: req.headers(),
        body: req.postDataJSON(),
      });
      if (failFirstMatch) {
        failFirstMatch = false;
        await route.abort('failed');
        return;
      }
      await route.fulfill({
        status: 201,
        contentType: 'application/json',
        body: JSON.stringify(buildTc051MatchResponse()),
      });
    });

    await page.goto(HARNESS_URL, { waitUntil: 'networkidle' });
    await page.getByTestId('jd-textarea').fill(SAMPLE_JD_T009_TC051);
    await page.getByTestId('jd-permission-checkbox').check();
    await page.getByTestId('jd-submit-btn').click();

    const cards = page.getByTestId('jd-requirement-card');
    await expect(cards).toHaveCount(2);
    await cards.nth(0).getByTestId('jd-req-confirm-btn').click();
    await cards.nth(1).getByTestId('jd-req-confirm-btn').click();
    await page.getByTestId('jd-approve-btn').click();
    await expect(page.getByTestId('jd-match-panel')).toBeVisible();

    // Lần 1 lỗi mạng -> giữ nguyên bản đã duyệt & thử lại bằng đúng cùng Idempotency-Key
    await page.getByTestId('jd-match-btn').click();
    await expect(page.getByTestId('jd-match-feedback')).toHaveAttribute('data-feedback-type', 'network');

    await page.getByTestId('jd-match-retry-btn').click();
    await expect(page.getByTestId('jd-match-score')).toHaveText('83,3%');
    await expect(page.getByTestId('jd-match-fraction')).toContainText('2,5 / 3');

    await page.getByRole('button', { name: '日本語' }).click();
    await expect(page.getByTestId('jd-match-score')).toHaveText('83.3%');

    // Xác minh chặt chẽ hợp đồng API-026
    expect(matchCalls).toHaveLength(2);
    expect(matchCalls[0].url).toContain(`/api/v1/job-descriptions/${V2_ID}/matches`);
    expect(matchCalls[0].headers['idempotency-key']).toBe(matchCalls[1].headers['idempotency-key']);
    expect(matchCalls[0].headers['idempotency-key'].length).toBeGreaterThanOrEqual(16);

    const body = matchCalls[0].body;
    expect(Object.keys(body).sort()).toEqual(['profileVersionId', 'requirements', 'targetId']);
    expect(body.profileVersionId).toBe(PROFILE_V1_ID);
    expect(body.targetId).toBe(TARGET_V1_ID);
    expect(body.requirements).toHaveLength(2);
    // Tuyệt đối không chứa sourceRequirementId hay DTO thừa của T008; dùng đúng id bản mới v2
    expect(Object.keys(body.requirements[0]).sort()).toEqual(['category', 'id', 'quote', 'text']);
    expect(body.requirements[0].id).toBe(REQ_V2_JAVA);
    expect(body.requirements[1].id).toBe(REQ_V2_SQL);
  });

  test('Handles 403 permission, 404 not found, 409 IDEMPOTENCY_CONFLICT, 422 tampered & double-submit lock', async ({
    page,
  }) => {
    let scenario = 'FORBIDDEN_403';
    let matchCount = 0;
    let releasePending = null;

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
        body: JSON.stringify(buildV1Job()),
      });
    });

    await page.route('**/api/v1/job-descriptions/*/requirements', async (route) => {
      await route.fulfill({
        status: 200,
        headers: { ETag: '"v2"' },
        contentType: 'application/json',
        body: JSON.stringify(buildV2ApprovedResponse(false)),
      });
    });

    await page.route('**/api/v1/job-descriptions/*/matches', async (route) => {
      matchCount += 1;
      if (scenario === 'FORBIDDEN_403') {
        await route.fulfill({
          status: 403,
          contentType: 'application/problem+json',
          body: JSON.stringify({ code: 'CONTENT_PERMISSION_REQUIRED', messageKey: 'jd.content_permission.required' }),
        });
      } else if (scenario === 'NOT_FOUND_404') {
        await route.fulfill({
          status: 404,
          contentType: 'application/problem+json',
          body: JSON.stringify({ code: 'RESOURCE_NOT_FOUND', messageKey: 'profile.version.not_found' }),
        });
      } else if (scenario === 'IDEM_409') {
        await route.fulfill({
          status: 409,
          contentType: 'application/problem+json',
          body: JSON.stringify({ code: 'IDEMPOTENCY_CONFLICT', messageKey: 'idempotency.conflict' }),
        });
      } else {
        await new Promise((resolve) => {
          releasePending = resolve;
        });
        await route.fulfill({
          status: 422,
          contentType: 'application/problem+json',
          body: JSON.stringify({ code: 'MATCH_REQUIREMENTS_TAMPERED', messageKey: 'jd.match.requirements_tampered' }),
        });
      }
    });

    await page.goto(HARNESS_URL, { waitUntil: 'networkidle' });
    await page.getByTestId('jd-textarea').fill(SAMPLE_JD_T009_TC051);
    await page.getByTestId('jd-permission-checkbox').check();
    await page.getByTestId('jd-submit-btn').click();

    const cards = page.getByTestId('jd-requirement-card');
    await cards.nth(0).getByTestId('jd-req-confirm-btn').click();
    await cards.nth(1).getByTestId('jd-req-confirm-btn').click();
    await page.getByTestId('jd-approve-btn').click();

    const matchBtn = page.getByTestId('jd-match-btn');

    await matchBtn.click();
    await expect(page.getByTestId('jd-match-feedback')).toHaveAttribute('data-feedback-type', 'permissionDenied');

    scenario = 'NOT_FOUND_404';
    await matchBtn.click();
    await expect(page.getByTestId('jd-match-feedback')).toHaveAttribute('data-feedback-type', 'notFound');

    scenario = 'IDEM_409';
    await matchBtn.click();
    await expect(page.getByTestId('jd-match-feedback')).toHaveAttribute('data-feedback-type', 'idempotencyConflict');

    // Khóa double-submit + 422
    scenario = 'VALIDATION_422';
    const before = matchCount;
    await matchBtn.click();
    await expect(matchBtn).toBeDisabled();
    await matchBtn.click({ force: true });
    expect(matchCount - before).toBe(1);
    releasePending?.();
    await expect(page.getByTestId('jd-match-feedback')).toHaveAttribute('data-feedback-type', 'validation');
    expect(matchCount - before).toBe(1);
  });
});
