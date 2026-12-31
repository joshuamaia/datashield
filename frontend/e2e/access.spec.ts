import { expect, test } from '@playwright/test';
import { session, signIn } from './users';

test.describe('without a session', () => {
  test('protected pages lead to the entrance and keep the destination', async ({ page }) => {
    await page.goto('/policies');
    await expect(page).toHaveURL(/\/welcome\?returnTo=%2Fpolicies/);
    await expect(page.getByRole('link', { name: 'Entrar' })).toHaveAttribute('href', /returnTo=%2Fpolicies/);
  });

  test('signs in, keeps no token in the browser and signs out', async ({ page, context }) => {
    await signIn(page, 'viewer');
    const stored = await page.evaluate(() => JSON.stringify({ ...localStorage, ...sessionStorage }));
    expect(stored).not.toMatch(/eyJ|token/i);
    const cookie = (await context.cookies()).find((c) => c.name === 'datashield.sid');
    expect(cookie).toMatchObject({ httpOnly: true, sameSite: 'Lax' });
    await page.getByRole('button', { name: 'Sair' }).click();
    await expect(page.getByRole('link', { name: 'Entrar' })).toBeVisible();
    await page.goto('/dashboard');
    await expect(page).toHaveURL(/\/welcome/);
  });
});

test.describe('viewer', () => {
  test.use({ storageState: session('viewer') });
  test('only sees what the profile allows', async ({ page }) => {
    await page.goto('/');
    const menu = page.getByRole('navigation', { name: 'Menu principal' });
    await expect(menu.getByRole('link', { name: 'Laboratório prático' })).toBeVisible();
    for (const name of ['Scanner de dados sensíveis', 'Auditoria', 'Relatórios', 'Proteção de arquivos']) await expect(menu.getByRole('link', { name })).toHaveCount(0);
    await page.goto('/audit');
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('Acesso não permitido');
    expect((await page.request.get('/api/v1/audit')).status()).toBe(403);
    await page.goto('/policies');
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('Políticas');
    await expect(page.getByRole('button', { name: 'Nova política' })).toHaveCount(0);
  });
});

test.describe('auditor', () => {
  test.use({ storageState: session('auditor') });
  test('language and theme follow the account', async ({ page, baseURL }) => {
    // An interrupted run may have left other choices in the account.
    const { csrfToken } = await (await page.request.get('/auth/me')).json();
    const reset = await page.request.put('/api/v1/preferences', { data: { language: 'PT_BR', theme: 'LIGHT' }, headers: { 'X-CSRF-Token': csrfToken, Origin: baseURL! } });
    expect(reset.ok()).toBe(true);
    await page.goto('/dashboard');
    await page.getByRole('button', { name: 'EN: switch to English' }).click();
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('Security dashboard');
    await expect(page).toHaveTitle('Security dashboard · DataShield');
    await expect(page.locator('html')).toHaveAttribute('lang', 'en');
    await page.getByRole('button', { name: 'Use dark theme' }).click();
    await expect(page.locator('html')).toHaveClass(/dark/);
    await page.evaluate(() => localStorage.clear());
    await page.reload();
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('Security dashboard');
    await expect(page.locator('html')).toHaveClass(/dark/);
    await page.getByRole('button', { name: 'Use light theme' }).click();
    await page.getByRole('button', { name: 'PT: mudar para português' }).click();
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('Painel de segurança');
  });
});
