import fs from 'node:fs';
import path from 'node:path';
import { expect, test } from '@playwright/test';

const METRICS_FILE = path.resolve(process.cwd(), '../docs/ijca/testing/T005C/metrics.json');

const VI_SAMPLE_GOAL = 'Chuẩn bị phỏng vấn Backend Intern bằng tiếng Nhật.';

function persistContractMetric(entry) {
  fs.mkdirSync(path.dirname(METRICS_FILE), { recursive: true });
  let current = { generatedAt: new Date().toISOString(), viewports: [], uiScenarios: [], contractScenarios: [] };
  if (fs.existsSync(METRICS_FILE)) {
    try {
      const parsed = JSON.parse(fs.readFileSync(METRICS_FILE, 'utf8'));
      current = {
        ...current,
        ...parsed,
        contractScenarios: Array.isArray(parsed.contractScenarios) ? parsed.contractScenarios : [],
      };
    } catch {
      // reset if invalid
    }
  }
  current.generatedAt = new Date().toISOString();
  current.contractScenarios = current.contractScenarios.filter((item) => item.id !== entry.id);
  current.contractScenarios.push(entry);
  fs.writeFileSync(METRICS_FILE, JSON.stringify(current, null, 2), 'utf8');
}

async function fillStandardTargetStep1(page, goalText = VI_SAMPLE_GOAL) {
  await page.getByTestId('role-combobox-trigger').click();
  await page.getByTestId('role-search-input').fill('Backend');
  await page.getByRole('option', { name: 'Backend Developer' }).click();
  await page.getByTestId('level-option-INTERN').click();
  await page.getByTestId('jp-option-N4').click();
  await page.getByTestId('goal-textarea').fill(goalText);
}

test.describe('T005C API-011 Contract & Error Handling (Mocked HTTP — Separated from UI)', () => {
  test('Create flow (If-None-Match: *), exact 4-field payload, no ownerId, no PUT at Step 1, no GET /me/target, no AI call & double-submit lock', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1366, height: 650 });

    const putRequests = [];
    const forbiddenRequests = [];
    let releaseFirstPut;
    const firstPutArrived = new Promise((resolve) => {
      page.route('**/api/v1/me/target', async (route) => {
        const req = route.request();
        if (req.method() !== 'PUT') {
          forbiddenRequests.push(`${req.method()} ${req.url()}`);
          await route.abort('failed');
          return;
        }
        putRequests.push({
          method: req.method(),
          headers: req.headers(),
          body: JSON.parse(req.postData() || '{}'),
        });
        if (putRequests.length === 1) {
          resolve();
          await new Promise((r) => {
            releaseFirstPut = r;
          });
        }
        await route.fulfill({
          status: 200,
          contentType: 'application/json',
          headers: {
            ETag: '"v1"',
            'Access-Control-Expose-Headers': 'ETag',
          },
          body: JSON.stringify({
            targetId: '20000000-0000-4000-8000-000000000011',
            revision: 1,
          }),
        });
      });
    });

    page.on('request', (req) => {
      if (req.url().includes('/ai/') || req.url().includes('/assistant') || req.url().includes('/grants')) {
        forbiddenRequests.push(`${req.method()} ${req.url()}`);
      }
    });

    await page.goto('/tests/e2e/fixtures/t005c-contract-harness.html?mode=create&aiReady=1', {
      waitUntil: 'networkidle',
    });

    await fillStandardTargetStep1(page, `  ${VI_SAMPLE_GOAL}  `);
    await page.getByTestId('step1-review-btn').click();
    await expect(page.getByTestId('career-target-step2-review')).toBeVisible();

    // Bước 1 tuyệt đối KHÔNG gửi PUT
    expect(putRequests).toHaveLength(0);

    // Nhấn Xác nhận và lưu hai lần liên tiếp khi yêu cầu đầu đang xử lý -> khóa chống gửi trùng
    const saveBtn = page.getByTestId('step2-save-btn');
    await saveBtn.click();
    await firstPutArrived;
    await expect(saveBtn).toBeDisabled();
    await saveBtn.click({ force: true });

    expect(putRequests).toHaveLength(1);
    releaseFirstPut();

    await expect(page.getByTestId('save-success-alert')).toBeVisible();
    await expect(page.getByTestId('save-success-alert')).toContainText('v1');

    // Xác minh chính xác hợp đồng T005A: chỉ 4 trường, không ownerId, If-None-Match: *, không If-Match, Idempotency-Key 16..128
    const req = putRequests[0];
    expect(Object.keys(req.body).sort()).toEqual(['goal', 'japaneseLevel', 'level', 'roleCode']);
    expect(req.body).toEqual({
      roleCode: 'BACKEND',
      level: 'INTERN',
      japaneseLevel: 'N4',
      goal: VI_SAMPLE_GOAL,
    });
    expect(req.body.ownerId).toBeUndefined();
    expect(req.headers['if-none-match']).toBe('*');
    expect(req.headers['if-match']).toBeUndefined();
    expect(req.headers['idempotency-key'].length).toBeGreaterThanOrEqual(16);
    expect(req.headers['idempotency-key'].length).toBeLessThanOrEqual(128);
    expect(forbiddenRequests).toEqual([]);

    // Khi aiReady=1, điểm bàn giao AI nhận đúng receipt sau khi lưu 200 thành công
    const handoffText = await page.getByTestId('harness-ai-handoff').textContent();
    expect(JSON.parse(handoffText)).toMatchObject({
      targetId: '20000000-0000-4000-8000-000000000011',
      revision: 1,
    });

    persistContractMetric({
      id: 'create-contract-and-double-submit-lock',
      status: 'PASS',
      idempotencyKeyLength: req.headers['idempotency-key'].length,
    });
  });

  test('Update flow (If-Match: "v1"), Network Retry keeps SAME Idempotency-Key, payload change generates NEW Idempotency-Key', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1366, height: 650 });

    const captured = [];
    let failFirstWithNetwork = true;

    await page.route('**/api/v1/me/target', async (route) => {
      const req = route.request();
      captured.push({
        headers: req.headers(),
        body: JSON.parse(req.postData() || '{}'),
      });

      if (failFirstWithNetwork) {
        failFirstWithNetwork = false;
        await route.abort('failed');
        return;
      }

      const nextRev = captured.length === 2 ? 2 : 3;
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        headers: {
          ETag: `"v${nextRev}"`,
          'Access-Control-Expose-Headers': 'ETag',
        },
        body: JSON.stringify({
          targetId: `20000000-0000-4000-8000-00000000000${nextRev}`,
          revision: nextRev,
        }),
      });
    });

    await page.goto('/tests/e2e/fixtures/t005c-contract-harness.html?mode=update&etag=%22v1%22', {
      waitUntil: 'networkidle',
    });

    await fillStandardTargetStep1(page);
    await page.getByTestId('step1-review-btn').click();
    await page.getByTestId('step2-save-btn').click();

    // Lần 1 mất mạng -> hiển thị lỗi mạng VI thân thiện + giữ bản nháp + cho Thử lại
    await expect(page.getByTestId('save-error-network')).toBeVisible();
    await expect(page.getByTestId('review-goal-value')).toHaveText(VI_SAMPLE_GOAL);

    // Bấm Thử lại cùng nội dung & cùng ETag -> GIỮ NGUYÊN Idempotency-Key
    await page.getByTestId('step2-retry-btn').click();
    await expect(page.getByTestId('save-success-alert')).toBeVisible();

    expect(captured).toHaveLength(2);
    expect(captured[0].headers['if-match']).toBe('"v1"');
    expect(captured[0].headers['if-none-match']).toBeUndefined();
    expect(captured[1].headers['idempotency-key']).toBe(captured[0].headers['idempotency-key']);

    // Quay lại chỉnh sửa đổi nội dung mục tiêu -> gửi với ETag mới "v2" và Idempotency-Key MỚI
    await page.getByTestId('step2-edit-btn').click();
    await page.getByTestId('goal-textarea').fill('Cập nhật mục tiêu mới cho vòng phỏng vấn tiếp theo.');
    await page.getByTestId('step1-review-btn').click();
    await page.getByTestId('step2-save-btn').click();
    await expect(page.getByTestId('save-success-alert')).toContainText('v3');

    expect(captured).toHaveLength(3);
    expect(captured[2].headers['if-match']).toBe('"v2"');
    expect(captured[2].headers['idempotency-key']).not.toBe(captured[1].headers['idempotency-key']);

    persistContractMetric({
      id: 'update-retry-same-key-and-edit-new-key',
      status: 'PASS',
    });
  });

  test('Handles HTTP 422, 412 (with & without comparison), 409, 401, 403, 404, 500 & invalid 200 payload cleanly in VI/JA without raw codes', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1366, height: 650 });

    let nextMockResponse = {
      status: 422,
      body: {
        code: 'VALIDATION_FAILED',
        messageKey: 'career.target.validation.failed',
        fields: ['roleCode'],
        traceId: 'tr-test-422',
        retryable: false,
      },
    };

    await page.route('**/api/v1/me/target', async (route) => {
      await route.fulfill({
        status: nextMockResponse.status,
        contentType: nextMockResponse.status === 200 ? 'application/json' : 'application/problem+json',
        body: JSON.stringify(nextMockResponse.body),
      });
    });

    await page.goto(
      '/tests/e2e/fixtures/t005c-contract-harness.html?mode=update&etag=%22v1%22&compare=1',
      { waitUntil: 'networkidle' }
    );

    await fillStandardTargetStep1(page);
    await page.getByTestId('step1-review-btn').click();

    // 1. 422 -> báo lỗi thân thiện, KHÔNG lộ VALIDATION_FAILED, giữ bản nháp & map đúng lỗi trường khi quay lại
    await page.getByTestId('step2-save-btn').click();
    const err422 = page.getByTestId('save-error-validation');
    await expect(err422).toBeVisible();
    await expect(err422).not.toContainText('VALIDATION_FAILED');
    await page.getByTestId('step2-back-to-fix-btn').click();
    await expect(page.getByTestId('error-roleCode')).toHaveText('Hãy chọn vị trí ứng tuyển.');
    await expect(page.getByTestId('goal-textarea')).toHaveValue(VI_SAMPLE_GOAL);

    // Quay lại bước 2
    await page.getByTestId('role-combobox-trigger').click();
    await page.getByRole('option', { name: 'Backend Developer' }).click();
    await page.getByTestId('step1-review-btn').click();

    // 2. 412 -> giữ bản nháp, không tự ghi đè, hiện bảng đối chiếu bản hiện hành
    nextMockResponse = {
      status: 412,
      body: { code: 'VERSION_CONFLICT', messageKey: 'career.target.version.mismatch', fields: ['If-Match'] },
    };
    await page.getByTestId('step2-save-btn').click();
    const err412 = page.getByTestId('save-error-conflict_412');
    await expect(err412).toBeVisible();
    await expect(err412).not.toContainText('VERSION_CONFLICT');
    await expect(page.getByTestId('conflict-412-comparison')).toBeVisible();
    await expect(page.getByTestId('review-goal-value')).toHaveText(VI_SAMPLE_GOAL);

    // 3. 409, 401, 403, 404, 500 và 200 thiếu targetId/revision
    const cases = [
      { status: 409, code: 'IDEMPOTENCY_CONFLICT', testId: 'save-error-conflict_409' },
      { status: 401, code: 'UNAUTHORIZED', testId: 'save-error-unauthorized' },
      { status: 403, code: 'ACCOUNT_FORBIDDEN', testId: 'save-error-forbidden' },
      { status: 404, code: 'NOT_FOUND', testId: 'save-error-not_found' },
      { status: 500, code: 'INTERNAL_ERROR', testId: 'save-error-server' },
    ];

    for (const item of cases) {
      nextMockResponse = { status: item.status, body: { code: item.code } };
      await page.getByTestId('step2-save-btn').click();
      const box = page.getByTestId(item.testId);
      await expect(box).toBeVisible();
      await expect(box).not.toContainText(item.code);
    }

    // Đổi sang JA ngay khi đang có lỗi -> thông báo lỗi chuyển sang tiếng Nhật cleanly
    await page.getByRole('button', { name: '日本語' }).click();
    await expect(page.getByTestId('save-error-server')).toContainText('サーバーで一時的なエラー');

    // 200 nhưng thiếu targetId/revision -> KHÔNG xác nhận lưu thành công
    nextMockResponse = { status: 200, body: { ok: true } };
    await page.getByTestId('step2-save-btn').click();
    await expect(page.getByTestId('save-success-alert')).toHaveCount(0);
    await expect(page.getByTestId('save-error-server')).toBeVisible();

    persistContractMetric({
      id: 'error-matrix-422-412-409-401-403-404-500-invalid200',
      status: 'PASS',
    });
  });

  test('DEV Demo preview (/onboarding/target?demo=1) shows banner, never sends PUT, never writes target to localStorage/URL/log', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 1366, height: 650 });
    await page.addInitScript(() => window.localStorage.clear());

    const networkPuts = [];
    const consoleLogs = [];
    page.on('request', (req) => {
      if (req.url().includes('/api/v1/me/target')) {
        networkPuts.push(`${req.method()} ${req.url()}`);
      }
    });
    page.on('console', (msg) => consoleLogs.push(msg.text()));

    await page.goto('/onboarding/target?demo=1', { waitUntil: 'networkidle' });
    await expect(page.getByTestId('demo-preview-banner')).toContainText(
      'Bản xem thử • Dữ liệu chưa được lưu'
    );

    await fillStandardTargetStep1(page);
    await page.getByTestId('step1-review-btn').click();
    await page.getByTestId('step2-save-btn').click();

    await expect(page.getByTestId('demo-save-notice')).toBeVisible();
    await expect(page.getByTestId('save-success-alert')).toHaveCount(0);
    expect(networkPuts).toEqual([]);

    // Không ghi mục tiêu vào localStorage, URL hay console log
    const storageDump = await page.evaluate(() => JSON.stringify(window.localStorage));
    expect(storageDump).not.toContain(VI_SAMPLE_GOAL);
    expect(storageDump).not.toContain('BACKEND');
    expect(page.url()).not.toContain('BACKEND');
    expect(consoleLogs.join('\n')).not.toContain(VI_SAMPLE_GOAL);

    persistContractMetric({
      id: 'dev-demo-mode-isolation',
      status: 'PASS',
    });
  });
});
