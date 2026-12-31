import { EnvironmentProviders, Provider, provideZonelessChangeDetection } from '@angular/core';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideTransloco } from '@jsverse/transloco';
import { ConfirmationService, MessageService } from 'primeng/api';
import { Observable, of } from 'rxjs';
import en from '../../public/i18n/en.json';
import pt from '../../public/i18n/pt-BR.json';
import { Auth } from '../app/core/auth';
import { reportErrors, requestHeaders } from '../app/core/http';
import { I18n } from '../app/core/i18n';
import { Role } from '../app/core/models';

class Files { getTranslation = (lang: string): Observable<Record<string, unknown>> => of(lang === 'en' ? en : pt); }

/** The application as it runs, with the real translations and only the network replaced. */
export async function setUp(...providers: (Provider | EnvironmentProviders)[]): Promise<HttpTestingController> {
  localStorage.clear();
  // jsdom has no layout, so it has no media queries either.
  window.matchMedia ??= ((query: string) => Object.assign(new EventTarget(), { matches: false, media: query })) as unknown as typeof window.matchMedia;
  TestBed.configureTestingModule({
    providers: [
      provideZonelessChangeDetection(), provideHttpClient(withInterceptors([requestHeaders, reportErrors])), provideHttpClientTesting(),
      provideTransloco({ config: { availableLangs: ['pt-BR', 'en'], defaultLang: 'pt-BR', prodMode: true }, loader: Files }),
      MessageService, ConfirmationService, ...providers,
    ],
  });
  await TestBed.inject(I18n).use('pt-BR');
  return TestBed.inject(HttpTestingController);
}

export const signInAs = (...roles: Role[]) => TestBed.inject(Auth).user.set({ id: 'u1', name: 'Pessoa Teste', username: 'teste.dev', roles, csrfToken: 'csrf-1' } as never);

export function type(element: Element | null, value: string): void {
  (element as HTMLInputElement).value = value;
  element!.dispatchEvent(new Event('input', { bubbles: true }));
}

export const button = (root: Element, text: string) => [...root.querySelectorAll('button')].find((b) => b.textContent!.trim() === text)!;
