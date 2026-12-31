import { test } from '@playwright/test';
import { session, signIn, type User, USERS } from './users';

for (const user of Object.keys(USERS) as User[]) {
  test(`sign in as ${user}`, async ({ page }) => {
    await signIn(page, user);
    await page.context().storageState({ path: session(user) });
  });
}
