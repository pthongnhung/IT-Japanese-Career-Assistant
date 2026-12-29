import { expect, test } from '@playwright/test';
import {
  DEMO_APPROVED_JDS,
  DEMO_PROFILE_VERSIONS,
  TEMPLATE_BILINGUAL_ID,
  TEMPLATE_DEPRECATED_ID,
  TEMPLATE_RIREKISHO_JA_ID,
} from '../../src/utils/cvBuilder.js';

const HARNESS_URL = '/tests/e2e/fixtures/t010-contract-harness.html';

const CATALOG_RESPONSE_VI = {
  kind: 'CV_TEMPLATE',
  locale: 'vi',
  items: [
    {
      id: TEMPLATE_BILINGUAL_ID,
      code: 'it-standard-bilingual-v1',
      name: 'IT Chuẩn Song Ngữ v1',
      description: 'Hỗ trợ cả VI và JA',
      supportsVi: true,
      supportsJa: true,
      supportedLanguages: ['vi', 'ja'],
      status: 'PUBLISHED',
      version: 1,
      replacementTemplateId: null,
    },
    {
      id: TEMPLATE_RIREKISHO_JA_ID,
      code: 'rirekisho-jp-v1',
      name: 'Rirekisho (Nhật) v1',
      description: 'Chỉ hỗ trợ tiếng Nhật (JA)',
      supportsVi: false,
      supportsJa: true,
      supportedLanguages: ['ja'],
      status: 'PUBLISHED',
      version: 1,
      replacementTemplateId: null,
    },
  ],
};

function makeCreatedCvResponse({ cvId, versionId, name, templateId, templateCode, taskLang, jdVersionId = null, parentId = null, copiedFromCvId = null }) {
  return {
    cvId,
    versionId,
    rev: 1,
    name,
    templateId,
    templateCode,
    templateVersion: 1,
    taskLang,
    profileVersionId: DEMO_PROFILE_VERSIONS[0].id,
    profileRev: 2,
    jdVersionId,
    jdRev: jdVersionId ? 2 : null,
    parentId,
    copiedFromCvId,
    confirmedFactCount: 3,
    excludedUnconfirmedCount: 3,
    excludedPendingCertificationCount: 1,
    content: {
      schemaVersion: 1,
      taskLang,
      templateCode,
      profileVersionId: DEMO_PROFILE_VERSIONS[0].id,
      profileRev: 2,
      jdVersionId,
      jdRev: jdVersionId ? 2 : null,
      jdRequirementSummaries: [],
      projects: [],
      workExperiences: [],
      achievedCertifications: [],
      confirmedFacts: [],
    },
    createdAt: '2026-12-29T06:00:00Z',
  };
}

test.describe('T010 API Contract Mock Tests (API-019, AUX-009, AUX-026)', () => {
  test('strict POST /api/v1/cvs payload (no ownerId), TC-037 copy parentId, and network retry with same Idempotency-Key', async ({
    page,
  }) => {
    const postRequests = [];
    let failOnce = true;

    await page.route('**/api/v1/catalog**', async (route) => {
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify(CATALOG_RESPONSE_VI),
      });
    });

    await page.route('**/api/v1/cvs**', async (route) => {
      const req = route.request();
      if (req.method() === 'GET') {
        await route.fulfill({
          status: 200,
          contentType: 'application/json',
          body: JSON.stringify({ items: [], nextCursor: null }),
        });
        return;
      }

      const headers = req.headers();
      const body = JSON.parse(req.postData() || '{}');
      postRequests.push({
        idempotencyKey: headers['idempotency-key'],
        body,
      });

      if (failOnce) {
        failOnce = false;
        await route.abort('failed');
        return;
      }

      if (body.parentId) {
        await route.fulfill({
          status: 201,
          contentType: 'application/json',
          body: JSON.stringify(
            makeCreatedCvResponse({
              cvId: 'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa2',
              versionId: 'bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbb2',
              name: body.name,
              templateId: body.templateId,
              templateCode: 'it-standard-bilingual-v1',
              taskLang: body.taskLang,
              jdVersionId: body.jdVersionId || null,
              parentId: body.parentId,
              copiedFromCvId: 'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa1',
            })
          ),
        });
        return;
      }

      await route.fulfill({
        status: 201,
        contentType: 'application/json',
        body: JSON.stringify(
          makeCreatedCvResponse({
            cvId: 'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa1',
            versionId: 'bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbb1',
            name: body.name,
            templateId: body.templateId,
            templateCode: 'it-standard-bilingual-v1',
            taskLang: body.taskLang,
            jdVersionId: body.jdVersionId || null,
          })
        ),
      });
    });

    await page.goto(HARNESS_URL, { waitUntil: 'networkidle' });

    await page.getByTestId('cv-name-input').fill('CV Contract Primary');
    await page.getByTestId('cv-jd-select').selectOption(DEMO_APPROVED_JDS[0].id);
    await page.getByTestId('submit-create-cv-btn').click();

    // Lần 1 mất mạng -> giữ bản nháp & hiển thị nút Thử gửi lại
    await expect(page.getByTestId('cv-error-banner')).toHaveAttribute(
      'data-error-code',
      'NETWORK_ERROR'
    );
    await expect(page.getByTestId('cv-name-input')).toHaveValue('CV Contract Primary');

    // Bấm Thử gửi lại -> dùng ĐÚNG CÙNG Idempotency-Key
    await page.getByTestId('retry-create-cv-btn').click();
    await expect(page.getByTestId('cv-success-banner')).toBeVisible();

    expect(postRequests).toHaveLength(2);
    expect(postRequests[0].idempotencyKey).toBe(postRequests[1].idempotencyKey);
    expect(postRequests[0].idempotencyKey.length).toBeGreaterThanOrEqual(16);
    expect(postRequests[0].idempotencyKey.length).toBeLessThanOrEqual(128);
    expect(Object.keys(postRequests[0].body).sort()).toEqual([
      'jdVersionId',
      'name',
      'profileVersionId',
      'taskLang',
      'templateId',
    ]);
    expect(postRequests[0].body.ownerId).toBeUndefined();

    // Sao chép CV 1 -> gửi kèm parentId = versionId gốc và tạo cvId mới độc lập
    await page.getByTestId('copy-cv-btn-aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa1').click();
    await page.getByTestId('cv-name-input').fill('CV Contract Copy Role B');
    await page.getByTestId('submit-create-cv-btn').click();

    expect(postRequests).toHaveLength(3);
    expect(postRequests[2].body.parentId).toBe('bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbb1');
    expect(postRequests[2].idempotencyKey).not.toBe(postRequests[1].idempotencyKey);
    await expect(page.locator('[data-testid^="cv-item-"]')).toHaveCount(2);
  });

  test('handles 422 TEMPLATE_LANGUAGE_UNSUPPORTED (TC-038), 409 TEMPLATE_DEPRECATED (no auto-swap), and 409 IDEMPOTENCY_CONFLICT', async ({
    page,
  }) => {
    await page.route('**/api/v1/catalog**', async (route) => {
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify(CATALOG_RESPONSE_VI),
      });
    });

    await page.route('**/api/v1/cvs**', async (route) => {
      const req = route.request();
      if (req.method() === 'GET') {
        await route.fulfill({
          status: 200,
          contentType: 'application/json',
          body: JSON.stringify({ items: [], nextCursor: null }),
        });
        return;
      }

      const body = JSON.parse(req.postData() || '{}');
      if (body.templateId === TEMPLATE_RIREKISHO_JA_ID && body.taskLang === 'vi') {
        await route.fulfill({
          status: 422,
          contentType: 'application/problem+json',
          body: JSON.stringify({
            code: 'TEMPLATE_LANGUAGE_UNSUPPORTED',
            messageKey: 'cv.template.language.unsupported',
            traceId: 'tr-test-422',
            fields: ['templateId', 'taskLang'],
            retryable: false,
          }),
        });
        return;
      }

      if (body.templateId === TEMPLATE_DEPRECATED_ID) {
        await route.fulfill({
          status: 409,
          contentType: 'application/problem+json',
          body: JSON.stringify({
            code: 'TEMPLATE_DEPRECATED',
            messageKey: 'cv.template.deprecated',
            traceId: 'tr-test-409-tpl',
            fields: [
              'templateId',
              `replacementTemplateId:${TEMPLATE_BILINGUAL_ID}`,
              'replacementTemplateCode:it-standard-bilingual-v1',
            ],
            retryable: false,
          }),
        });
        return;
      }

      await route.fulfill({
        status: 409,
        contentType: 'application/problem+json',
        body: JSON.stringify({
          code: 'IDEMPOTENCY_CONFLICT',
          messageKey: 'idempotency.key.conflict',
          traceId: 'tr-test-409-idem',
          fields: ['Idempotency-Key'],
          retryable: false,
        }),
      });
    });

    await page.goto(HARNESS_URL, { waitUntil: 'networkidle' });

    // 1. TC-038: 422
    await page.getByTestId('cv-name-input').fill('CV 422 Test');
    await page.getByTestId('template-card-rirekisho-jp-v1').click();
    await page.getByTestId('task-lang-vi').click();
    await page.getByTestId('submit-create-cv-btn').click();
    await expect(page.getByTestId('cv-error-banner')).toHaveAttribute(
      'data-error-code',
      'TEMPLATE_LANGUAGE_UNSUPPORTED'
    );
    await expect(page.getByTestId('cv-list-empty')).toBeVisible();

    // 2. 409 TEMPLATE_DEPRECATED: không tự đổi mẫu cho đến khi user bấm nút
    await page.getByTestId('toggle-legacy-template').check();
    await page.getByTestId('template-card-it-legacy-v0').click();
    await page.getByTestId('submit-create-cv-btn').click();
    await expect(page.getByTestId('cv-error-banner')).toHaveAttribute(
      'data-error-code',
      'TEMPLATE_DEPRECATED'
    );
    await expect(
      page.getByTestId('template-card-it-legacy-v0').locator('input[type="radio"]')
    ).toBeChecked();
    await page.getByTestId('apply-replacement-template-btn').click();
    await expect(
      page.getByTestId('template-card-it-standard-bilingual-v1').locator('input[type="radio"]')
    ).toBeChecked();

    // 3. 409 IDEMPOTENCY_CONFLICT
    await page.getByTestId('submit-create-cv-btn').click();
    await expect(page.getByTestId('cv-error-banner')).toHaveAttribute(
      'data-error-code',
      'IDEMPOTENCY_CONFLICT'
    );
  });

  test('double-submit lock prevents duplicate POST /api/v1/cvs while request is in flight', async ({
    page,
  }) => {
    let postCount = 0;

    await page.route('**/api/v1/catalog**', async (route) => {
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify(CATALOG_RESPONSE_VI),
      });
    });

    await page.route('**/api/v1/cvs**', async (route) => {
      const req = route.request();
      if (req.method() === 'GET') {
        await route.fulfill({
          status: 200,
          contentType: 'application/json',
          body: JSON.stringify({ items: [], nextCursor: null }),
        });
        return;
      }

      postCount += 1;
      await new Promise((r) => setTimeout(r, 250));
      const body = JSON.parse(req.postData() || '{}');
      await route.fulfill({
        status: 201,
        contentType: 'application/json',
        body: JSON.stringify(
          makeCreatedCvResponse({
            cvId: 'cccccccc-cccc-4ccc-8ccc-ccccccccccc1',
            versionId: 'dddddddd-dddd-4ddd-8ddd-ddddddddddd1',
            name: body.name,
            templateId: body.templateId,
            templateCode: 'it-standard-bilingual-v1',
            taskLang: body.taskLang,
          })
        ),
      });
    });

    await page.goto(HARNESS_URL, { waitUntil: 'networkidle' });
    await page.getByTestId('cv-name-input').fill('CV Double Click Lock');

    const submitBtn = page.getByTestId('submit-create-cv-btn');
    await Promise.all([submitBtn.click(), submitBtn.click({ force: true })]);
    await expect(page.getByTestId('cv-success-banner')).toBeVisible();
    expect(postCount).toBe(1);
  });
});
