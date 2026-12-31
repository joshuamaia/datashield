import { type Page, test } from '@playwright/test';
import { readFileSync } from 'node:fs';
import { choose, session } from './users';

// npx playwright test --project=screenshots   refreshes the pictures of the README from the running application.
const OUT = process.env['SCREENSHOTS'] ?? '../docs/images';

async function shoot(page: Page, name: string, fullPage = false): Promise<void> {
  await page.waitForLoadState('networkidle');
  await page.evaluate(() => document.querySelectorAll('.p-toast-message').forEach((toast) => toast.remove()));
  if (fullPage) await page.evaluate(() => window.scrollTo(0, 0));
  await page.waitForTimeout(500);
  await page.screenshot({ path: `${OUT}/${name}.png`, fullPage });
}

test.describe('pictures', () => {
  test.use({ storageState: session('admin'), colorScheme: 'light' });

  /** The dashboard only shows real analyses, so there have to be some. */
  async function analyse(page: Page): Promise<void> {
    const { csrfToken } = await (await page.request.get('/auth/me')).json();
    for (const [name, exposure] of [['customers.csv', 'PARTNER'], ['healthcare.xml', 'INTERNAL'], ['application-config.txt', 'PUBLIC'], ['financial-data.json', 'RESTRICTED_ACCESS']]) {
      const data = { label: name, text: readFileSync(`../samples/${name}`, 'utf8'), format: name.split('.')[1].toUpperCase(), exposure };
      const answer = await page.request.post('/api/v1/scans', { data, headers: { 'X-CSRF-Token': csrfToken, Origin: new URL(page.url()).origin } });
      if (!answer.ok()) throw new Error(`${name}: ${answer.status()} ${await answer.text()}`);
    }
    await page.reload();
    await page.locator('canvas').first().waitFor();
  }

  for (const path of ['classification', 'policies', 'masking', 'anonymization', 'compliance', 'audit', 'reports', 'playground', 'detection-rules']) {
    test(path, async ({ page }) => {
      await page.goto(`/${path}`);
      await shoot(page, path);
    });
  }

  test('dashboard', async ({ page }) => {
    await page.goto('/dashboard');
    await analyse(page);
    await shoot(page, 'dashboard', true);
    // The real button, so that the charts are drawn again with the colours of the theme.
    await page.getByRole('button', { name: 'Usar tema escuro' }).click();
    await shoot(page, 'dashboard-dark');
    await page.getByRole('button', { name: 'Usar tema claro' }).click();
    await page.waitForLoadState('networkidle');
  });

  test('scanner', async ({ page }) => {
    await page.goto('/scanner');
    await choose(page, 'Carregar um exemplo', 'customers.csv');
    await page.getByRole('button', { name: 'Analisar' }).click();
    await page.getByRole('heading', { name: 'Resultado' }).scrollIntoViewIfNeeded();
    await shoot(page, 'scanner');
  });

  test('files', async ({ page }) => {
    await page.goto('/files');
    await page.locator('input[type=file]').setInputFiles({ name: 'customers.csv', mimeType: 'text/csv', buffer: readFileSync('../samples/customers.csv') });
    await page.getByRole('region', { name: 'Valores alterados' }).waitFor();
    await shoot(page, 'files');
  });

  test('risk', async ({ page }) => {
    await page.goto('/risk');
    await page.getByRole('button', { name: 'Calcular risco' }).click();
    await page.getByRole('heading', { name: 'Risco residual por técnica' }).waitFor();
    await shoot(page, 'risk', true);
  });

  test('cryptography', async ({ page }) => {
    await page.goto('/cryptography');
    await page.getByRole('button', { name: 'Gerar chave' }).click();
    await page.getByLabel('Texto original').fill('mensagem sintética');
    await page.getByRole('button', { name: 'Criptografar', exact: true }).click();
    await shoot(page, 'cryptography');
  });

  test('hashing', async ({ page }) => {
    await page.goto('/hashing');
    await page.getByRole('button', { name: 'Tentar reverter' }).click();
    await page.getByText(/Número recuperado em/).waitFor();
    await shoot(page, 'hashing', true);
  });

  test('scenario', async ({ page }) => {
    await page.goto('/playground/customer-exposure');
    await page.getByRole('button', { name: 'Avaliar' }).click();
    await page.getByRole('heading', { name: '3. Resultado' }).waitFor();
    await shoot(page, 'scenario', true);
  });

  test('phone', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 });
    await page.goto('/dashboard');
    await shoot(page, 'phone');
  });
});

test('welcome', async ({ page }) => {
  await page.goto('/welcome');
  await shoot(page, 'welcome');
});
