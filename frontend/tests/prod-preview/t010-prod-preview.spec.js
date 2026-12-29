import { expect, test } from '@playwright/test';

test.describe('T010 Production Build Preview (dist/)', () => {
  test('/cvs?demo=1 on dist/ disables DEV demo completely & never sends unauthenticated POST /api/v1/cvs', async ({
    page,
  }) => {
    const postCvCalls = [];
    page.on('request', (req) => {
      if (req.method() === 'POST' && req.url().includes('/api/v1/cvs')) {
        postCvCalls.push(req.url());
      }
    });

    await page.goto('/cvs?demo=1', { waitUntil: 'networkidle' });

    // Trên production build dist/, chế độ xem thử DEV phải TẮT hoàn toàn
    await expect(page.getByTestId('cv-demo-badge')).toHaveCount(0);
    expect(postCvCalls).toEqual([]);
  });
});
