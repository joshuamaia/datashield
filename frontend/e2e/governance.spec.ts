import { expect, test } from '@playwright/test';
import { choose, session } from './users';

test.use({ storageState: session('admin') });

test('creates, simulates, activates and versions a policy', async ({ page }) => {
  const name = `Política e2e ${Date.now()}`;
  await page.goto('/policies');
  await page.getByRole('button', { name: 'Nova política' }).click();
  const editor = page.getByRole('dialog', { name: 'Nova política' });
  await editor.getByLabel('Nome', { exact: true }).fill(name);
  await editor.getByLabel('Prioridade').fill('997');
  await editor.getByRole('combobox', { name: 'Comparação' }).click();
  await page.getByRole('option', { name: 'não é' }).click();
  await editor.getByRole('button', { name: 'Adicionar condição' }).click();
  await editor.getByRole('combobox', { name: 'Atributo' }).nth(1).click();
  await page.getByRole('option', { name: 'Nome do campo' }).click();
  await editor.locator('#value-1').fill(`campo_${Date.now()}`);
  await editor.getByRole('button', { name: 'Salvar' }).click();
  const row = page.getByRole('row').filter({ hasText: name });
  await expect(row).toContainText('Rascunho');
  await expect(row).toContainText('Tipo de dado não é CPF e Nome do campo é campo_');

  await row.getByRole('button', { name: 'Simular' }).click();
  const simulation = page.getByRole('dialog', { name: `Simular ${name}` });
  await simulation.getByRole('button', { name: 'Simular' }).click();
  await expect(simulation.getByText('A política não se aplica')).toBeVisible();
  await page.keyboard.press('Escape');

  await row.getByRole('button', { name: 'Ativar' }).click();
  await expect(row.getByRole('button', { name: 'Desativar' })).toBeVisible();
  await row.getByRole('button', { name: 'Editar' }).click();
  await page.getByRole('dialog', { name: 'Editar política' }).getByLabel('Descrição').fill('Segunda versão');
  await page.getByRole('dialog', { name: 'Editar política' }).getByRole('button', { name: 'Salvar' }).click();
  await expect(row).toContainText('Segunda versão');
  await row.getByRole('button', { name: 'Histórico' }).click();
  await expect(page.getByRole('dialog').getByRole('listitem')).toHaveCount(2);
  await page.keyboard.press('Escape');
  await row.getByRole('button', { name: 'Desativar' }).click();
  await expect(row).toContainText('Inativa');
});

test('exports policies', async ({ page }) => {
  await page.goto('/policies');
  const [download] = await Promise.all([page.waitForEvent('download'), page.getByRole('button', { name: 'Exportar' }).click()]);
  expect(download.suggestedFilename()).toBe('datashield-policies.json');
});

test('calculates and explains a risk', async ({ page }) => {
  await page.goto('/risk');
  await page.getByRole('button', { name: 'Calcular risco' }).click();
  await expect(page.getByRole('heading', { name: 'Risco residual por técnica' })).toBeVisible();
  await expect(page.getByText('não uma certificação de segurança').first()).toBeVisible();
  await page.getByRole('button', { name: 'Ver tabela' }).click();
  await expect(page.getByRole('region', { name: 'Risco residual por técnica' })).toContainText('Supressão');
});

test('declares a control, assesses and downloads the gap report', async ({ page }) => {
  await page.goto('/compliance');
  await expect(page.getByText('não certifica a organização')).toBeVisible();
  await page.getByRole('button', { name: 'Editar PUR-01' }).click();
  await page.getByRole('dialog').getByLabel('Evidência').fill('Registro fictício de finalidade');
  await page.getByRole('dialog').getByRole('combobox', { name: 'Situação' }).click();
  await page.getByRole('option', { name: 'Atendido', exact: true }).click();
  await page.getByRole('dialog').getByRole('button', { name: 'Salvar' }).click();
  await expect(page.getByRole('article').filter({ hasText: 'PUR-01' })).toContainText('Registro fictício de finalidade');
  await page.getByRole('button', { name: 'Avaliar agora' }).click();
  await expect(page.getByRole('heading', { name: /Avaliação: \d+% dos controles/ })).toBeVisible();
  const [download] = await Promise.all([page.waitForEvent('download'), page.getByRole('button', { name: 'Relatório de lacunas' }).first().click()]);
  expect(download.suggestedFilename()).toMatch(/\.pdf$/);
});

test('verifies, filters and exports the audit trail', async ({ page }) => {
  await page.goto('/audit');
  await page.getByRole('button', { name: 'Verificar cadeia' }).click();
  await expect(page.getByText(/Cadeia íntegra: [\d.]+ eventos conferidos/)).toBeVisible();
  await choose(page, 'Operação', 'Entrada no sistema');
  await page.getByRole('button', { name: 'Buscar' }).click();
  const operations = page.locator('table tbody tr td:nth-child(4)');
  await expect.poll(async () => new Set(await operations.allTextContents())).toEqual(new Set(['Entrada no sistema']));
  const [download] = await Promise.all([page.waitForEvent('download'), page.getByRole('button', { name: 'CSV' }).click()]);
  expect(download.suggestedFilename()).toMatch(/\.csv$/);
});

test('generates a consolidated report', async ({ page }) => {
  await page.goto('/reports');
  const [download] = await Promise.all([page.waitForEvent('download'), page.getByRole('button', { name: 'Gerar relatório' }).click()]);
  expect(download.suggestedFilename()).toMatch(/\.pdf$/);
  await expect(page.getByRole('row').filter({ hasText: 'Consolidado' }).first()).toBeVisible();
});
