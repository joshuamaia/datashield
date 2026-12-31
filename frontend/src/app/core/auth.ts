import { HttpClient, HttpContext } from '@angular/common/http';
import { computed, inject, Injectable, signal } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { I18n } from './i18n';
import { SILENT } from './http';
import { Me, Role } from './models';

/** Who is signed in. The tokens stay in the BFF: the browser only holds an HttpOnly cookie. */
@Injectable({ providedIn: 'root' })
export class Auth {
  private readonly http = inject(HttpClient);
  private readonly i18n = inject(I18n);
  readonly user = signal<Me | null>(null);
  readonly roles = computed(() => this.user()?.roles ?? []);
  readonly analyst = computed(() => this.hasAny('ADMIN', 'SECURITY_ANALYST'));

  /** Only decides what is shown. The BFF and the backend repeat every check. */
  hasAny(...roles: Role[]): boolean { return roles.length === 0 || roles.some((role) => this.roles().includes(role)); }

  async load(): Promise<boolean> {
    if (this.user()) return true;
    try {
      this.user.set(await firstValueFrom(this.http.get<Me>('/auth/me', { context: new HttpContext().set(SILENT, true) })));
      return true;
    } catch {
      return false;
    }
  }

  loginUrl(returnTo = '/'): string { return `/auth/login?${new URLSearchParams({ returnTo: returnTo.split('?')[0], lang: this.i18n.lang() })}`; }

  async logout(): Promise<void> {
    await firstValueFrom(this.http.post('/auth/logout', null));
    this.user.set(null);
  }
}

export const signedIn: CanActivateFn = async (_, state) => {
  const router = inject(Router);
  return (await inject(Auth).load()) || router.createUrlTree(['/welcome'], { queryParams: state.url === '/' ? {} : { returnTo: state.url.split('?')[0] } });
};

export const withRole = (...roles: Role[]): CanActivateFn => () => {
  const router = inject(Router);
  return inject(Auth).hasAny(...roles) || router.createUrlTree(['/forbidden']);
};
