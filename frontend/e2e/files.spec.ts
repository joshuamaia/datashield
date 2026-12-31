import { expect, test } from '@playwright/test';
import { readFileSync } from 'node:fs';
import { choose, session } from './users';

test.use({ storageState: session('analyst') });

for (const sample of ['customers.csv', 'financial-data.json', 'healthcare.xml', 'employees.xlsx', 'application-config.txt']) {
  test(`protects ${sample} and downloads the result`, async ({ page }, info) => {
    await page.goto('/files');
    await choose(page, 'Finalidade', 'Análise de dados');
    await page.locator('input[type=file]').setInputFiles({ name: sample.replace('.', `-${Date.now()}.`), mimeType: 'application/octet-stream', buffer: readFileSync(`../samples/${sample}`) });
    const result = page.getByRole('region', { name: 'Valores alterados' });
    await expect(result).toBeVisible({ timeout: 20_000 });
    const job = page.getByRole('article').filter({ hasText: 'Concluído' }).first();
    const [download] = await Promise.all([page.waitForEvent('download'), job.getByRole('button', { name: 'Baixar' }).click()]);
    expect(download.suggestedFilename()).toMatch(new RegExp(`^protected-.*\\.${sample.split('.')[1]}$`));
    const saved = info.outputPath(download.suggestedFilename());
    await download.saveAs(saved);
    expect(readFileSync(saved).length).toBeGreaterThan(50);
  });
}

test('explains why a disguised file was refused', async ({ page }) => {
  await page.goto('/files');
  await page.locator('input[type=file]').setInputFiles({ name: 'programa.csv', mimeType: 'text/csv', buffer: Buffer.concat([Buffer.from('MZ'), Buffer.alloc(200)]) });
  await expect(page.getByText('Arquivos executáveis não são aceitos').first()).toBeVisible();
  await page.locator('input[type=file]').setInputFiles({ name: 'foto.png', mimeType: 'image/png', buffer: Buffer.from('x') });
  await expect(page.getByText('“foto.png” não é um tipo aceito')).toBeVisible();
});
