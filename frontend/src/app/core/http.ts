import { HttpContextToken, HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject, Injector } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, from, switchMap, throwError } from 'rxjs';
import { Auth } from './auth';
import { Notifier } from './notifier';
import { Problem } from './models';

/** Set when the caller deals with the failure and no message should appear. */
export const SILENT = new HttpContextToken(() => false);

/** Identifies the request across the BFF and the backend and proves it came from this page. */
export const requestHeaders: HttpInterceptorFn = (req, next) => {
  if (!/^\/(api|auth)\//.test(req.url)) return next(req);
  const csrf = req.method === 'GET' ? undefined : inject(Auth).user()?.csrfToken;
  return next(req.clone({ setHeaders: { 'X-Correlation-ID': crypto.randomUUID?.() ?? fallbackId(), ...(csrf ? { 'X-CSRF-Token': csrf } : {}) } }));
};

/** randomUUID only exists in secure contexts; http on another host is not one. */
const fallbackId = () => Array.from(crypto.getRandomValues(new Uint8Array(16)), (b) => b.toString(16).padStart(2, '0')).join('');

export const reportErrors: HttpInterceptorFn = (req, next) => {
  const injector = inject(Injector);
  return next(req).pipe(catchError((error: HttpErrorResponse) => from(problemOf(error)).pipe(switchMap((problem) => {
    if (!req.context.get(SILENT)) {
      if (problem.status === 401) {
        injector.get(Auth).user.set(null);
        void injector.get(Router).navigate(['/welcome'], { queryParams: { error: 'session_expired' } });
      } else {
        injector.get(Notifier).problem(problem);
      }
    }
    return throwError(() => problem);
  }))));
};

async function problemOf(error: HttpErrorResponse): Promise<Problem> {
  let body: unknown = error.error;
  if (body instanceof Blob) body = await body.text(); // downloads ask for a Blob, and get one for errors too
  if (typeof body === 'string') {
    try { body = JSON.parse(body); } catch { body = undefined; }
  }
  const problem = (body ?? {}) as Partial<Problem>;
  return { status: error.status, code: problem.code ?? (error.status === 0 ? 'OFFLINE' : 'UNKNOWN'), detail: problem.detail ?? '', correlationId: problem.correlationId, errors: problem.errors };
}
