import { expect, test } from '@playwright/test';

test.describe('T009 Production Build Preview (dist/)', () => {
  test('/job-descriptions?demo=1 on dist/ disables DEV demo matching completely & never sends unauthenticated POST matches', async ({
    page,
  }) => {
    const matchCalls = [];
    page.on('request', (req) => {
      if (req.method() === 'POST' && req.url().includes('/matches')) {
        matchCalls.push(req.url());
      }
    });

    await page.goto('/job-descriptions?demo=1', { waitUntil: 'networkidle' });

    // Trên production build dist/, chế độ xem thử DEV phải TẮT hoàn toàn
    await expect(page.getByTestId('jd-demo-banner')).toHaveCount(0);
    await expect(page.getByTestId('jd-match-demo-controls')).toHaveCount(0);
    await expect(page.getByTestId('jd-match-panel')).toHaveCount(0);
    expect(matchCalls).toEqual([]);
  });
});
