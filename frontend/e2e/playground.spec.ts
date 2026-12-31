import { expect, test } from '@playwright/test';
import { session } from './users';

test.use({ storageState: session('viewer') });

const SOLUTIONS: Record<string, Record<string, string>> = {
  'customer-exposure': {}, 'financial-protection': {}, 'secrets-in-config': {}, 'healthcare-privacy': {}, 'breach-prevention': {},
  // Suppressing everything would destroy the attributes this analysis needs.
  'analytics-anonymization': { Idade: 'Generalização', CEP: 'Generalização', 'Atributo demográfico': 'Generalização' },
};

for (const [id, exceptions] of Object.entries(SOLUTIONS)) {
  test(`solves ${id} and starts again`, async ({ page }) => {
    await page.goto(`/playground/${id}`);
    await page.getByRole('button', { name: 'Avaliar' }).click();
    await expect(page.getByRole('status').filter({ hasText: 'Ainda não' })).toBeVisible();

    for (const missed of await page.locator('label').filter({ hasText: 'Faltou marcar' }).getByRole('checkbox').all()) await missed.check();
    const actions = page.getByRole('combobox', { name: /: Ação$/ });
    await expect(actions.first()).toBeVisible();
    for (const action of await actions.all()) {
      const name = (await action.evaluate((e) => document.getElementById(e.getAttribute('aria-labelledby')!)!.textContent!)).split(':')[0];
      await action.click();
      await page.getByRole('option', { name: exceptions[name] ?? 'Supressão', exact: true }).click();
    }
    await page.getByRole('button', { name: 'Avaliar' }).click();
    await expect(page.getByRole('status').filter({ hasText: 'Cenário resolvido' })).toBeVisible();
    await expect(page.getByText('Por que funciona:')).toBeVisible();

    await page.getByRole('button', { name: 'Reiniciar' }).click();
    await expect(page.getByRole('heading', { name: '3. Resultado' })).toHaveCount(0);
    await expect(page.getByRole('checkbox', { checked: true })).toHaveCount(0);
  });
}
