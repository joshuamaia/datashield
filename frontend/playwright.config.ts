import { defineConfig, devices } from '@playwright/test';

/** Runs against the complete stack: docker compose up --build -d --wait. */
export default defineConfig({
  testDir: './e2e',
  fullyParallel: true,
  workers: 6,
  retries: process.env['CI'] ? 1 : 0,
  timeout: 30_000,
  expect: { timeout: 10_000 },
  reporter: [['list'], ['html', { open: 'never' }]],
  use: { ...(process.env['BROWSER_ENDPOINT'] && { connectOptions: { wsEndpoint: process.env['BROWSER_ENDPOINT'] } }), baseURL: process.env['BASE_URL'] ?? 'http://localhost:4200', locale: 'pt-BR', trace: 'retain-on-failure', ...devices['Desktop Chrome'], viewport: { width: 1366, height: 860 } },
  projects: [
    { name: 'sessions', testMatch: 'sessions.setup.ts' },
    { name: 'e2e', testMatch: '*.spec.ts', dependencies: ['sessions'] },
    { name: 'screenshots', testMatch: 'screenshots.ts', dependencies: ['sessions'] },
  ],
});
