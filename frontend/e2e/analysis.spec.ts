import { expect, test } from '@playwright/test';
import { choose, session } from './users';

test.use({ storageState: session('analyst') });
const TEXT = 'Cliente: Ana Sintética\nCPF: 529.982.247-25\nE-mail: ana.sintetica@example.com';

test('scans a text, reclassifies an occurrence and protects it', async ({ page }) => {
  await page.goto('/scanner');
  await page.getByRole('button', { name: 'Analisar' }).click();
  await expect(page.getByText('Informe um texto para analisar')).toBeVisible();
  await page.getByLabel('Identificação da análise').fill(`e2e ${Date.now()}`);
  await page.locator('#text').fill(TEXT);
  await page.getByRole('button', { name: 'Analisar' }).click();
  const cpf = page.getByRole('row').filter({ hasText: 'Linha 2, coluna 6' });
  await expect(cpf).toContainText('Confirmado por validação');
  await expect(cpf).not.toContainText('529.982.247-25');
  await expect(page.getByText('não prova que o dado pertence a uma pessoa real')).toBeVisible();

  await cpf.getByRole('button', { name: 'Reclassificar' }).click();
  const dialog = page.getByRole('dialog');
  await dialog.getByRole('button', { name: 'Salvar' }).click();
  await expect(dialog.getByText('Escreva pelo menos 5 caracteres')).toBeVisible();
  await dialog.getByLabel('Motivo').fill('Documento fictício de teste');
  await dialog.getByRole('button', { name: 'Salvar' }).click();
  await expect(cpf).toContainText('Ajuste manual: Documento fictício de teste');

  await page.getByRole('button', { name: 'Aplicar políticas' }).click();
  const output = page.locator('pre.output').first();
  await expect(output).toContainText('CPF:');
  await expect(output).not.toContainText('529.982.247-25');
});

test('loads a sample and filters the occurrences', async ({ page }) => {
  await page.goto('/scanner');
  await choose(page, 'Carregar um exemplo', 'customers.csv');
  await expect(page.locator('#text')).toHaveValue(/@example\.com/);
  await page.getByRole('button', { name: 'Analisar' }).click();
  await expect(page.getByRole('heading', { name: 'Resultado' })).toBeVisible();
  await choose(page, 'Tipo de dado', 'E-mail');
  const cells = page.locator('p-table tbody tr td:first-child strong');
  await expect(cells.first()).toHaveText('E-mail');
  expect(new Set(await cells.allTextContents())).toEqual(new Set(['E-mail']));
});

test('creates, tries and deletes a custom rule', async ({ page }) => {
  const name = `Matrícula ${Date.now()}`;
  await page.goto('/detection-rules');
  await page.getByLabel('Nome', { exact: true }).fill(name);
  await page.getByLabel('Expressão regular').fill('MAT-\\d{6}');
  await page.getByLabel('Texto de teste').fill('Aluno MAT-123456 e MAT-654321');
  await page.getByRole('button', { name: 'Testar' }).click();
  await expect(page.getByText('Trechos encontrados: 2')).toBeVisible();
  await expect(page.locator('mark')).toHaveText(['MAT-123456', 'MAT-654321']);
  await page.getByRole('button', { name: 'Salvar' }).click();
  const row = page.getByRole('row').filter({ hasText: name });
  await expect(row).toBeVisible();
  await row.getByRole('button', { name: 'Excluir' }).click();
  await page.getByRole('alertdialog').getByRole('button', { name: 'Excluir' }).click();
  await expect(row).toHaveCount(0);
});

test('refuses an expression that is not linear', async ({ page }) => {
  await page.goto('/detection-rules');
  await page.getByLabel('Nome', { exact: true }).fill('x');
  await page.getByLabel('Expressão regular').fill('(a)\\1');
  await page.getByRole('button', { name: 'Testar' }).click();
  await expect(page.getByText('A expressão regular não é válida em RE2')).toBeVisible();
});

test('the editor behaves like a native one', async ({ page }) => {
  await page.goto('/scanner');
  const editor = page.locator('#text');
  await editor.click();
  await page.keyboard.type('primeiro segundo');
  for (let i = 0; i < 8; i++) await page.keyboard.press('ArrowLeft');
  await page.keyboard.type(' novo');
  await expect(editor).toHaveValue('primeiro novo segundo');
  expect(await editor.evaluate((e: HTMLTextAreaElement) => e.selectionStart)).toBe('primeiro novo'.length);
  await page.keyboard.press('Control+z');
  await expect(editor).not.toHaveValue('primeiro novo segundo');
  await page.keyboard.press('Control+y');
  await expect(editor).toHaveValue('primeiro novo segundo');
  await page.keyboard.press('Control+a');
  await page.keyboard.press('Control+x');
  await expect(editor).toHaveValue('');
  await page.keyboard.press('Control+v');
  await expect(editor).toHaveValue('primeiro novo segundo');
});
