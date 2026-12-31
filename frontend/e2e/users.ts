import { expect, type Page } from '@playwright/test';

/** Accounts of infrastructure/keycloak/datashield-realm.json. They only exist in the development environment. */
export const USERS = {
  admin: { username: 'admin.dev', password: 'dev-only-admin' },
  analyst: { username: 'analyst.dev', password: 'dev-only-analyst' },
  auditor: { username: 'auditor.dev', password: 'dev-only-auditor' },
  viewer: { username: 'viewer.dev', password: 'dev-only-viewer' },
};
export type User = keyof typeof USERS;
export const session = (user: User) => `test-results/.sessions/${user}.json`;

export async function signIn(page: Page, user: User): Promise<void> {
  await page.goto('/');
  await page.getByRole('link', { name: 'Entrar' }).click();
  await page.locator('#username').fill(USERS[user].username);
  await page.locator('#password').fill(USERS[user].password);
  await page.locator('#kc-login').click();
  await expect(page.getByRole('heading', { level: 1, name: /Painel de segurança|Security dashboard/ })).toBeVisible();
}

/** Picks an option of a PrimeNG drop-down by its label. */
export async function choose(page: Page, label: string | RegExp, option: string): Promise<void> {
  await page.getByRole('combobox', { name: label }).first().click();
  await page.getByRole('option', { name: option, exact: true }).click();
}
