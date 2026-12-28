import { expect, test } from '@playwright/test';

test.describe('T008 Production Build Preview (dist/)', () => {
  test('/job-descriptions?demo=1 on dist/ disables DEV demo & never sends unauthenticated PUT requirements', async ({
    page,
  }) => {
    const putCalls = [];
    page.on('request', (req) => {
      if (req.url().includes('/requirements') && req.method() === 'PUT') {
        putCalls.push(req.url());
      }
    });

    await page.goto('/job-descriptions?demo=1', { waitUntil: 'networkidle' });

    await expect(page.getByTestId('jd-demo-banner')).toHaveCount(0);
    await expect(page.getByTestId('jd-approve-btn')).toHaveCount(0);
    await expect(page.getByTestId('jd-guest-notice')).toBeVisible();
    expect(putCalls).toEqual([]);
  });
});
