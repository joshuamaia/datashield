import AxeBuilder from '@axe-core/playwright';
import { expect, test } from '@playwright/test';
import { session } from './users';

const PAGES = ['dashboard', 'scanner', 'detection-rules', 'classification', 'files', 'policies', 'masking', 'anonymization', 'cryptography', 'hashing', 'risk', 'compliance', 'audit', 'reports', 'playground', 'playground/customer-exposure'];

test.describe('signed in', () => {
  test.use({ storageState: session('admin') });

  for (const path of PAGES) {
    test(`${path} has no WCAG A/AA violations and fits a phone`, async ({ page }) => {
      await page.goto(`/${path}`);
      await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
      await page.waitForLoadState('networkidle');
      const ids = await page.locator('[id]').evaluateAll((all) => all.map((e) => e.id));
      expect(ids.filter((id, i) => ids.indexOf(id) !== i)).toEqual([]);
      for (const dark of [false, true]) {
        await page.evaluate((on) => document.documentElement.classList.toggle('dark', on), dark);
        await page.waitForTimeout(350); // colour transitions of the components
        const { violations } = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa']).analyze();
        expect(violations.map((v) => `${dark ? 'dark' : 'light'} ${v.id}: ${v.nodes.slice(0, 3).map((n) => `${n.target.join(' ')} [${n.any.map((c) => c.message).join('; ').slice(0, 160)}]`).join(' | ')}`)).toEqual([]);
      }
      await page.setViewportSize({ width: 360, height: 740 });
      expect(await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth)).toBeLessThanOrEqual(0);
    });
  }

  test('works from the keyboard', async ({ page }) => {
    await page.goto('/dashboard');
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
    await page.keyboard.press('Tab');
    await expect(page.getByRole('link', { name: 'Ir para o conteúdo' })).toBeFocused();
    await page.keyboard.press('Enter');
    await expect(page.locator('#content')).toBeFocused();
  });

  test('the menu opens over the page on a phone', async ({ page }) => {
    await page.setViewportSize({ width: 360, height: 740 });
    await page.goto('/dashboard');
    const link = page.getByRole('link', { name: 'Políticas' });
    await expect(link).toBeHidden();
    await page.getByRole('button', { name: 'Abrir o menu' }).click();
    await link.click();
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('Políticas');
    await expect(link).toBeHidden();
  });
});

test('the entrance has no WCAG A/AA violations', async ({ page }) => {
  await page.goto('/welcome');
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  expect((await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa', 'wcag22aa']).analyze()).violations).toEqual([]);
});
