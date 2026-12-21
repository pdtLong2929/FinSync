import { expect, test } from '@playwright/test';
import { randomUUID } from 'node:crypto';

test('PA5-Demo-4 admin rehearsal', async ({ page, request }) => {
  const adminEmail = process.env.FINSYNC_QA_ADMIN_EMAIL;
  const adminPassword = process.env.FINSYNC_QA_ADMIN_PASSWORD;
  test.skip(process.env.FINSYNC_RUN_DEMO4 !== 'true' || !adminEmail || !adminPassword, 'Enable only against an isolated PA5 QA backend.');
  const id = randomUUID();
  const email = `demo4-${id.slice(0, 8)}@example.test`;
  const password = `Qa!${id}`;
  expect((await request.post('/api/v1/auth/register', {
    data: { email, password, displayName: 'Demo 4 · Rehearsal lock target' },
  })).status()).toBe(201);
  const start = Date.now();
  await page.goto('/');
  await page.getByLabel('Email').fill(adminEmail!);
  await page.getByLabel('Password').fill(adminPassword!);
  await page.getByRole('button', { name: 'Sign in', exact: true }).click();
  await page.getByRole('button', { name: 'Users', exact: true }).click();
  await page.getByRole('searchbox', { name: 'Search users' }).fill(email);
  await page.getByRole('button', { name: 'Search', exact: true }).click();
  const user = page.getByRole('row').filter({ hasText: email });
  const dialog = page.getByRole('dialog');
  await user.getByRole('button', { name: 'Lock', exact: true }).click();
  await dialog.getByLabel('Reason for locking').fill('PA5 demo');
  await dialog.getByRole('button', { name: 'Confirm lock' }).click();
  await expect(user.getByText('Locked', { exact: true })).toBeVisible();
  const blocked = await request.post('/api/v1/auth/login', { data: { email, password, clientType: 'MOBILE' } });
  expect(blocked.ok()).toBeFalsy();
  await page.screenshot({ path: test.info().outputPath('locked.png') });
  await user.getByRole('button', { name: 'Unlock' }).click();
  await dialog.getByRole('button', { name: 'Confirm unlock' }).click();
  await expect(user.getByText('Active', { exact: true })).toBeVisible();
  const restored = await request.post('/api/v1/auth/login', { data: { email, password, clientType: 'MOBILE' } });
  expect(restored.ok()).toBeTruthy();
  await request.post('/api/v1/auth/logout', { headers: { Authorization: `Bearer ${(await restored.json()).accessToken}` } });
  await page.getByRole('button', { name: 'Exchange rates' }).click();
  const current = page.getByRole('table', { name: 'Current exchange rates' });
  const pair = current.getByRole('row').filter({ hasText: 'USD → VND' });
  await pair.getByRole('button', { name: 'Edit rate' }).click();
  const rate = dialog.getByLabel('Rate', { exact: true });
  const source = dialog.getByLabel('Source');
  const previousRate = await rate.inputValue();
  const previousSource = await source.inputValue();
  const previousNote = await dialog.getByLabel('Note').inputValue();
  const rehearsalSource = `PA5 live demo rehearsal ${id.slice(0, 8)}`;
  await rate.fill('24700');
  await source.fill(rehearsalSource);
  await dialog.getByRole('button', { name: 'Save exchange rate' }).click();
  await expect(dialog).toBeHidden();
  try {
    await expect(pair.getByText(rehearsalSource, { exact: true })).toBeVisible();
    await expect(pair.getByText(/^24700(?:\.0+)?$/)).toBeVisible();
    await expect(page.getByRole('table', { name: 'Exchange rate history' }).getByText(rehearsalSource, { exact: true })).toBeVisible();
    console.log(`PA5Demo4 Admin actions ms=${Date.now() - start}; lock=ok; unlock=ok; USD/VND=24700`);
    await page.screenshot({ path: test.info().outputPath('rates.png') });
  } finally {
    // Restore the baseline value as an additional history entry.
    await pair.getByRole('button', { name: 'Edit rate' }).click();
    await rate.fill(previousRate);
    await source.fill(previousSource);
    await dialog.getByLabel('Note').fill(previousNote);
    await dialog.getByRole('button', { name: 'Save exchange rate' }).click();
    await expect(dialog).toBeHidden();
    await expect(pair.getByText(previousRate, { exact: true })).toBeVisible();
  }
  await page.getByRole('button', { name: 'Sign out' }).click();
  await expect(page.getByRole('heading', { name: 'Administrator sign in' })).toBeVisible();
});
