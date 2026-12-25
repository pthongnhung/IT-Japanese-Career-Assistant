import { expect, test } from '@playwright/test';

test.describe('T006 API-012 & AUX-006 Contract Integration (HTTP Mock)', () => {
  test('GET empty -> PUT create (If-None-Match: *) -> network retry same Idempotency-Key -> 412 conflict compare & resolve', async ({
    page,
  }) => {
    const requests = [];
    let putCallCount = 0;

    await page.route('**/api/v1/me/profile', async (route) => {
      const req = route.request();
      const method = req.method();
      const headers = req.headers();
      const bodyText = req.postData();
      requests.push({ method, headers, body: bodyText ? JSON.parse(bodyText) : null });

      if (method === 'GET') {
        if (putCallCount < 2) {
          await route.fulfill({
            status: 200,
            contentType: 'application/json',
            body: JSON.stringify({
              profileVersionId: null,
              revision: 0,
              parentId: null,
              updatedAt: null,
              target: null,
              projects: [],
              workExperiences: [],
              certifications: [],
              achievedCertifications: [],
              achievedFacts: [],
              sections: [],
              itemsNeedingConfirmation: [],
              contradictions: [],
              versions: [],
            }),
          });
          return;
        }
        // Lần GET sau lỗi 412 trả bản mới nhất trên máy chủ (v2) để so sánh
        await route.fulfill({
          status: 200,
          contentType: 'application/json',
          headers: { ETag: '"v2"' },
          body: JSON.stringify({
            profileVersionId: '99999999-0000-4000-8000-000000000002',
            revision: 2,
            parentId: '99999999-0000-4000-8000-000000000001',
            updatedAt: '2026-12-25T08:00:00Z',
            target: null,
            projects: [
              {
                id: '88888888-0000-4000-8000-000000000002',
                projectKey: 'server-project',
                name: 'Dự án mới từ tab khác',
                projectCategory: 'PERSONAL',
                teamSize: 1,
                roleName: 'Backend',
                contribution: 'Cập nhật ở tab khác',
                result: null,
                evidenceUrl: 'https://github.com/example/other-tab',
                startDate: null,
                endDate: null,
                technologies: [],
                confirmed: true,
                locator: 'manual',
              },
            ],
            workExperiences: [],
            certifications: [],
            achievedCertifications: [],
            achievedFacts: [],
            sections: [],
            itemsNeedingConfirmation: [],
            contradictions: [],
            versions: [],
          }),
        });
        return;
      }

      if (method === 'PUT') {
        putCallCount++;
        // Lượt 1: giả lập mất mạng -> kiểm tra giữ bản nháp & thử lại cùng Idempotency-Key
        if (putCallCount === 1) {
          await route.abort('failed');
          return;
        }
        // Lượt 2: tạo thành công v1
        if (putCallCount === 2) {
          await route.fulfill({
            status: 200,
            contentType: 'application/json',
            headers: { ETag: '"v1"' },
            body: JSON.stringify({
              profileVersionId: '99999999-0000-4000-8000-000000000001',
              revision: 1,
              parentId: null,
              targetId: null,
              itemsNeedingConfirmation: [],
              contradictions: [],
              projectCount: 1,
              workExperienceCount: 0,
              achievedCertificationCount: 0,
            }),
          });
          return;
        }
        // Lượt 3: xung đột 412 khi gửi If-Match: "v1"
        if (putCallCount === 3) {
          await route.fulfill({
            status: 412,
            contentType: 'application/problem+json',
            body: JSON.stringify({
              code: 'VERSION_CONFLICT',
              messageKey: 'profile.version.mismatch',
              traceId: 'tr-test-412',
              fields: ['If-Match'],
              retryable: false,
            }),
          });
          return;
        }
        // Lượt 4: gửi lại với If-Match: "v2" -> thành công v3
        await route.fulfill({
          status: 200,
          contentType: 'application/json',
          headers: { ETag: '"v3"' },
          body: JSON.stringify({
            profileVersionId: '99999999-0000-4000-8000-000000000003',
            revision: 3,
            parentId: '99999999-0000-4000-8000-000000000002',
            targetId: null,
            itemsNeedingConfirmation: [],
            contradictions: [],
            projectCount: 1,
            workExperienceCount: 0,
            achievedCertificationCount: 0,
          }),
        });
      }
    });

    await page.goto('/tests/e2e/fixtures/t006-contract-harness.html?mode=auth', {
      waitUntil: 'networkidle',
    });

    // Nhập dự án nhóm Backend
    await page.getByTestId('project-name-input').fill('Hệ thống CV Song ngữ');
    await page.getByTestId('project-category-TEAM').click();
    await page.getByTestId('project-team-size-input').fill('4');
    await page.getByTestId('project-role-input').fill('Backend Developer');
    await page.getByTestId('project-contribution-input').fill('Xây dựng API hồ sơ bất biến.');
    await page.getByTestId('project-evidence-input').fill('https://github.com/example/ijca');
    await page.getByTestId('project-confirm-checkbox').check();
    await page.getByTestId('project-submit-btn').click();

    // Lượt 1: mất mạng -> hiện lỗi NETWORK & nút Thử lại, bản nháp giữ nguyên
    await page.getByTestId('profile-save-version-btn').click();
    await expect(page.getByTestId('profile-save-feedback')).toHaveAttribute(
      'data-feedback-type',
      'NETWORK'
    );

    // Lượt 2: bấm Thử lại -> dùng CÙNG Idempotency-Key & If-None-Match: * -> thành công v1
    await page.getByTestId('profile-retry-save-btn').click();
    await expect(page.getByTestId('profile-save-feedback')).toHaveAttribute(
      'data-feedback-type',
      'SAVED_REAL'
    );
    await expect(page.getByTestId('profile-version-badge')).toContainText('v1');

    // Lượt 3: bấm Lưu lần nữa -> gửi If-Match: "v1" -> 412 -> hiển thị so sánh 2 phiên bản
    await page.getByTestId('profile-save-version-btn').click();
    await expect(page.getByTestId('profile-save-feedback')).toHaveAttribute(
      'data-feedback-type',
      'CONFLICT_412'
    );
    await expect(page.getByTestId('profile-conflict-compare')).toBeVisible();

    // Lượt 4: bấm "Lưu lại bản nháp với phiên bản mới nhất" -> gửi If-Match: "v2" -> thành công v3
    await page.getByTestId('profile-conflict-retry-latest-btn').click();
    await expect(page.getByTestId('profile-version-badge')).toContainText('v3');

    const putReqs = requests.filter((r) => r.method === 'PUT');
    expect(putReqs).toHaveLength(4);
    expect(putReqs[0].headers['if-none-match']).toBe('*');
    expect(putReqs[0].headers['if-match']).toBeUndefined();
    expect(putReqs[0].headers['idempotency-key']).toBe(putReqs[1].headers['idempotency-key']);
    expect(putReqs[0].body.ownerId).toBeUndefined();
    expect(putReqs[0].body.sections).toHaveLength(1);
    expect(putReqs[0].body.confirmedIds).toHaveLength(1);
    expect(putReqs[2].headers['if-match']).toBe('"v1"');
    expect(putReqs[2].headers['if-none-match']).toBeUndefined();
    expect(putReqs[3].headers['if-match']).toBe('"v2"');
    expect(putReqs[3].headers['idempotency-key']).not.toBe(putReqs[2].headers['idempotency-key']);
  });

  test('Handles HTTP 404 (BR-004 cross-owner/missing ID) and HTTP 403 (unverified/forbidden) distinctly while preserving draft', async ({
    page,
  }) => {
    let putCount = 0;

    await page.route('**/api/v1/me/profile', async (route) => {
      const method = route.request().method();
      if (method === 'GET') {
        await route.fulfill({
          status: 200,
          contentType: 'application/json',
          body: JSON.stringify({
            profileVersionId: null,
            revision: 0,
            parentId: null,
            updatedAt: null,
            target: null,
            projects: [],
            workExperiences: [],
            certifications: [],
            achievedCertifications: [],
            achievedFacts: [],
            sections: [],
            itemsNeedingConfirmation: [],
            contradictions: [],
            versions: [],
          }),
        });
        return;
      }
      putCount++;
      if (putCount === 1) {
        await route.fulfill({
          status: 404,
          contentType: 'application/problem+json',
          body: JSON.stringify({
            code: 'RESOURCE_NOT_FOUND',
            messageKey: 'profile.resource.not_found',
            traceId: 'tr-test-404',
            fields: ['id'],
            retryable: false,
          }),
        });
        return;
      }
      await route.fulfill({
        status: 403,
        contentType: 'application/problem+json',
        body: JSON.stringify({
          code: 'ACCOUNT_FORBIDDEN',
          messageKey: 'account.not_verified_or_inactive',
          traceId: 'tr-test-403',
          fields: null,
          retryable: false,
        }),
      });
    });

    await page.goto('/tests/e2e/fixtures/t006-contract-harness.html?mode=auth', {
      waitUntil: 'networkidle',
    });

    await page.getByTestId('project-name-input').fill('Dự án kiểm tra lỗi 404/403');
    await page.getByTestId('project-category-PERSONAL').click();
    await page.getByTestId('project-contribution-input').fill('Kiểm tra phân biệt 404 và 403.');
    await page.getByTestId('project-submit-btn').click();

    // Lượt 1 -> 404 NOT_FOUND, giữ nguyên dự án trong bản nháp
    await page.getByTestId('profile-save-version-btn').click();
    await expect(page.getByTestId('profile-save-feedback')).toHaveAttribute(
      'data-feedback-type',
      'NOT_FOUND'
    );
    await expect(page.getByTestId('projects-list')).toContainText('Dự án kiểm tra lỗi 404/403');

    // Lượt 2 -> 403 FORBIDDEN, giữ nguyên dự án trong bản nháp
    await page.getByTestId('profile-save-version-btn').click();
    await expect(page.getByTestId('profile-save-feedback')).toHaveAttribute(
      'data-feedback-type',
      'FORBIDDEN'
    );
    await expect(page.getByTestId('projects-list')).toContainText('Dự án kiểm tra lỗi 404/403');
  });
});
