// One Chromium shared by every worker, each test still in its own context:  node e2e/shared-browser.mjs [playwright arguments]
// For machines where several Chromium processes block each other (seen with an antivirus that inspects web traffic).
import { spawn } from 'node:child_process';
import { chromium } from '@playwright/test';

const server = await chromium.launchServer();
const args = ['node_modules/@playwright/test/cli.js', 'test', ...process.argv.slice(2)];
const run = spawn(process.execPath, args, { stdio: 'inherit', env: { ...process.env, BROWSER_ENDPOINT: server.wsEndpoint() } });
run.on('exit', async (code) => {
  await server.close();
  process.exit(code ?? 1);
});
