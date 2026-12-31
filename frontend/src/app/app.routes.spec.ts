import { HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { setUp, signInAs } from '../testing/app';
import { routes } from './app.routes';
import { Role } from './core/models';

describe('navigation', () => {
  let http: HttpTestingController;
  beforeEach(async () => { http = await setUp(provideRouter(routes, withComponentInputBinding())); });
  const links = (root: Element) => [...root.querySelectorAll('nav a')].map((a) => a.getAttribute('href')!.slice(1));

  it('sends visitors to the entrance and keeps the destination', async () => {
    const harness = RouterTestingHarness.create('/risk?x=1');
    await vi.waitFor(() => http.expectOne('/auth/me').flush({}, { status: 401, statusText: 'x' }));
    await harness;
    expect(TestBed.inject(Router).url).toBe('/welcome?returnTo=%2Frisk');
  });

  it.each<[Role, string[], string[]]>([
    ['VIEWER', ['playground', 'masking', 'policies'], ['scanner', 'detection-rules', 'files', 'audit', 'reports']],
    ['AUDITOR', ['audit', 'reports'], ['scanner', 'detection-rules', 'files']],
    ['SECURITY_ANALYST', ['scanner', 'files', 'reports'], ['audit']],
    ['ADMIN', ['scanner', 'files', 'audit', 'reports'], []],
  ])('shows %s only its pages', async (role, shown, hidden) => {
    signInAs(role);
    const harness = await RouterTestingHarness.create('/forbidden');
    const menu = links(harness.routeNativeElement!.closest('body')!);
    expect(menu).toEqual(expect.arrayContaining(shown));
    for (const path of hidden) {
      expect(menu).not.toContain(path);
      await harness.navigateByUrl(`/${path}`);
      expect(TestBed.inject(Router).url).toBe('/forbidden');
    }
  });

  it('explains an address that does not exist', async () => {
    signInAs('VIEWER');
    const harness = await RouterTestingHarness.create('/nowhere');
    expect(harness.fixture.nativeElement.querySelector('h1').textContent).toContain('Página não encontrada');
  });
});
