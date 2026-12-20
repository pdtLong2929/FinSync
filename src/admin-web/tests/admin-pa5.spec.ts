import { expect, test } from '@playwright/test';
import { randomUUID } from 'node:crypto';

test('admin portal manages PA5 records and rejects ordinary accounts', async ({ page, request }) => {
  const adminEmail = process.env.FINSYNC_QA_ADMIN_EMAIL;
  const adminPassword = process.env.FINSYNC_QA_ADMIN_PASSWORD;
  test.skip(!adminEmail || !adminPassword, 'Supply credentials for an isolated PA5 QA runtime.');
  const pageErrors: string[] = [];
  page.on('pageerror', error => pageErrors.push(error.message));
  const suffix = randomUUID().slice(0, 8);
  const email = `qa-${suffix}@example.test`;
  const password = `Finsync!qa-${randomUUID()}`;
  const displayName = `PA5 QA ${suffix}`;
  const categoryName = `PA5 category ${suffix}`;
  const changed = `Updated ${categoryName}`;
  const registration = await request.post('/api/v1/auth/register', { data: { displayName, email, password } });
  expect(registration.status()).toBe(201);

  async function loginAs(email: string, password: string) {
    await page.getByLabel('Email').fill(email);
    await page.getByLabel('Password').fill(password);
    await page.getByRole('button', { name: 'Sign in', exact: true }).click();
  }

  await page.goto('/');
  await loginAs(email, password);
  await expect(page.getByRole('alert')).toBeVisible();
  await expect(page.getByRole('heading', { name: 'Administrator sign in' })).toBeVisible();

  const regularSession = await request.post('/api/v1/auth/login', { data: { email, password, clientType: 'MOBILE' } });
  expect(regularSession.ok()).toBeTruthy();
  const authorization = { Authorization: `Bearer ${(await regularSession.json()).accessToken}` };
  expect((await request.get('/api/v1/admin/telemetry', { headers: authorization })).status()).toBe(403);
  await loginAs(adminEmail!, adminPassword!);
  await expect(page.getByRole('heading', { name: 'Overview' })).toBeVisible();
  await expect(page.getByText('Total users', { exact: true })).toBeVisible();
  await expect(page.getByText('Active sessions', { exact: true })).toBeVisible();
  await page.screenshot({ path: test.info().outputPath('overview.png') });

  await page.getByRole('button', { name: 'Users', exact: true }).click();
  await page.getByRole('searchbox', { name: 'Search users' }).fill(email);
  await page.getByRole('button', { name: 'Search', exact: true }).click();
  const user = page.getByRole('row').filter({ hasText: email });
  await expect(user.getByText('Active', { exact: true })).toBeVisible();
  await user.getByRole('button', { name: 'Lock', exact: true }).click();
  const dialog = page.getByRole('dialog');
  await dialog.getByLabel('Reason for locking').fill('PA5 isolated session-revocation check');
  await dialog.getByRole('button', { name: 'Confirm lock' }).click();
  await expect(user.getByText('Locked', { exact: true })).toBeVisible();
  expect((await request.get('/api/v1/users/me', { headers: authorization })).ok()).toBeFalsy();
  await user.getByRole('button', { name: 'Unlock' }).click();
  await dialog.getByRole('button', { name: 'Confirm unlock' }).click();
  await expect(user.getByText('Active', { exact: true })).toBeVisible();
  expect((await request.post('/api/v1/auth/login', { data: { email, password, clientType: 'MOBILE' } })).ok()).toBeTruthy();

  await page.getByRole('button', { name: 'Categories', exact: true }).click();
  await page.getByRole('button', { name: 'Create category' }).click();
  await dialog.getByLabel('Name', { exact: true }).fill(categoryName);
  await dialog.getByRole('button', { name: 'Save category' }).click();
  await page.getByRole('row').filter({ hasText: categoryName }).getByRole('button', { name: 'Edit' }).click();
  await dialog.getByLabel('Name', { exact: true }).fill(changed);
  await dialog.getByRole('button', { name: 'Save category' }).click();
  const category = page.getByRole('row').filter({ hasText: changed });
  await category.getByRole('button', { name: 'Archive' }).click();
  await dialog.getByRole('button', { name: 'Confirm archive' }).click();
  await expect(category.getByText('Archived', { exact: true })).toBeVisible();
  await category.getByRole('button', { name: 'Restore' }).click();
  await dialog.getByRole('button', { name: 'Confirm restore' }).click();
  await expect(category.getByText('Active', { exact: true })).toBeVisible();

  await page.getByRole('button', { name: 'Exchange rates', exact: true }).click();
  await page.getByRole('button', { name: 'Set exchange rate' }).click();
  const rateInput = dialog.getByLabel('Rate', { exact: true });
  for (const invalid of ['0', '0.0000001']) {
    await rateInput.fill(invalid);
    await dialog.getByRole('button', { name: 'Save exchange rate' }).click();
    expect(await rateInput.evaluate((input: HTMLInputElement) => input.validity.valid)).toBeFalsy();
    await expect(dialog).toBeVisible();
  }
  await dialog.getByLabel('Rate', { exact: true }).fill('24678.25');
  await dialog.getByLabel('Source').fill(`QA ${suffix}`);
  await dialog.getByRole('button', { name: 'Save exchange rate' }).click();
  await expect(page.getByRole('table', { name: 'Current exchange rates' }).getByText(`QA ${suffix}`)).toBeVisible();
  await expect(page.getByRole('table', { name: 'Exchange rate history' }).getByText(`QA ${suffix}`)).toBeVisible();
  await page.getByRole('table', { name: 'Current exchange rates' }).getByRole('row')
    .filter({ hasText: 'USD → VND' }).getByRole('button', { name: 'Edit rate' }).click();
  await dialog.getByLabel('Rate', { exact: true }).fill('24700');
  await dialog.getByLabel('Source').fill(`Revised QA ${suffix}`);
  await dialog.getByRole('button', { name: 'Save exchange rate' }).click();
  await expect(page.getByRole('table', { name: 'Current exchange rates' }).getByText(`Revised QA ${suffix}`, { exact: true })).toBeVisible();
  await expect(page.getByRole('table', { name: 'Exchange rate history' }).getByText(`QA ${suffix}`, { exact: true })).toBeVisible();
  await page.screenshot({ path: test.info().outputPath('exchange-rates.png') });
  await page.getByRole('button', { name: 'Sign out' }).click();
  await expect(page.getByRole('heading', { name: 'Administrator sign in' })).toBeVisible();
  expect(await page.evaluate(() => [localStorage.length, sessionStorage.length])).toEqual([0, 0]);
  expect(pageErrors).toEqual([]);
});
