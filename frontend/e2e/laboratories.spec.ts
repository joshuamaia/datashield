import { expect, test } from '@playwright/test';
import { choose, session } from './users';

test.use({ storageState: session('viewer') });

test('masks values and explains the difference to anonymisation', async ({ page }) => {
  await page.goto('/masking');
  await expect(page.locator('td code').first()).toContainText('*');
  await choose(page, 'Modo', 'Mostrar o fim');
  await page.getByLabel('Visíveis no fim').fill('4');
  await page.getByRole('button', { name: 'Mascarar' }).click();
  await expect(page.locator('td code').nth(2)).toHaveText('**** **** **** 1111');
  await expect(page.getByText('Isso não é anonimizar')).toBeVisible();
});

test('reaches the k target with the suggested transformation', async ({ page }) => {
  await page.goto('/anonymization');
  await page.getByRole('button', { name: 'Transformar o conjunto' }).click();
  await expect(page.getByRole('status').filter({ hasText: 'Meta atingida' })).toBeVisible();
  await choose(page, 'idade: Técnica', 'Sem proteção');
  await page.getByRole('button', { name: 'Transformar o conjunto' }).click();
  await expect(page.getByRole('status').filter({ hasText: 'Meta não atingida' })).toBeVisible();
});

test('pseudonyms are consistent', async ({ page }) => {
  await page.goto('/anonymization');
  await page.getByRole('button', { name: 'Transformar', exact: true }).click();
  await expect(page.getByText('a transformação é consistente')).toBeVisible();
});

for (const algorithm of ['AES-256-GCM', 'RSA-OAEP com SHA-256', 'Híbrido RSA + AES']) {
  test(`encrypts and decrypts with ${algorithm}`, async ({ page }) => {
    await page.goto('/cryptography');
    await choose(page, 'Algoritmo', algorithm);
    await page.getByRole('button', { name: 'Gerar chave' }).click();
    await page.getByLabel('Texto original').fill('mensagem sintética');
    await page.getByRole('button', { name: 'Criptografar', exact: true }).click();
    await expect(page.getByLabel('Texto cifrado')).toHaveValue(/^[A-Za-z0-9+/=._-]{20,}$/);
    await page.getByRole('button', { name: 'Descriptografar' }).click();
    await expect(page.locator('pre.output').filter({ hasText: 'mensagem sintética' })).toBeVisible();
  });
}

test('a changed ciphertext is refused', async ({ page }) => {
  await page.goto('/cryptography');
  await page.getByRole('button', { name: 'Gerar chave' }).click();
  await page.getByLabel('Texto original').fill('abc');
  await page.getByRole('button', { name: 'Criptografar', exact: true }).click();
  const cipher = page.getByLabel('Texto cifrado');
  await expect(cipher).not.toHaveValue('');
  const value = await cipher.inputValue();
  await cipher.fill(value.slice(0, 20) + (value[20] === 'A' ? 'B' : 'A') + value.slice(21));
  await page.getByRole('button', { name: 'Descriptografar' }).click();
  await expect(page.getByText('Não foi possível decifrar')).toBeVisible();
});

test('hashes, compares files, passwords and reverses a CPF', async ({ page }) => {
  await page.goto('/hashing');
  await page.getByLabel('Conteúdo').first().fill('abc');
  await page.getByRole('button', { name: 'Gerar hash' }).first().click();
  const expected = 'ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad';
  await expect(page.locator('pre.output').first()).toHaveText(expected);
  await page.getByLabel('Hash esperado', { exact: true }).fill(expected);
  await page.getByRole('button', { name: 'Comparar' }).first().click();
  await expect(page.getByText('Os hashes são iguais')).toBeVisible();

  await page.getByLabel('Hash esperado (opcional)').fill(expected);
  await page.locator('input[type=file]').setInputFiles({ name: 'abc.txt', mimeType: 'text/plain', buffer: Buffer.from('abc') });
  await expect(page.getByText('Íntegro: o conteúdo corresponde ao hash')).toBeVisible();

  await page.getByLabel('Senha de teste').fill('senha-sintetica');
  await page.getByRole('button', { name: 'Gerar hash' }).nth(1).click();
  await expect(page.locator('#hash')).toHaveValue(/^\$argon2id\$/);
  await page.getByRole('button', { name: 'Verificar senha' }).click();
  await expect(page.getByText('A senha corresponde ao hash')).toBeVisible();

  await page.getByRole('button', { name: 'Tentar reverter' }).click();
  await expect(page.getByText(/Número recuperado em/)).toBeVisible();
});
