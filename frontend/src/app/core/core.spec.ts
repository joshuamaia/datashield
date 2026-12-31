import { HttpClient } from '@angular/common/http';
import { HttpTestingController } from '@angular/common/http/testing';
import { Component, inject } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { MessageService } from 'primeng/api';
import { firstValueFrom, NEVER, of, Subject, throwError } from 'rxjs';
import { setUp, signInAs } from '../../testing/app';
import { Auth } from './auth';
import { parseCsv } from './csv';
import { I18n } from './i18n';
import { JobStream } from './job-stream';
import { Job, Problem } from './models';
import { PreferenceStore } from './preferences';
import { Task, task } from './task';

const FAILURE = { status: 422, statusText: 'Unprocessable' };

describe('requests', () => {
  let http: HttpTestingController;
  let messages: { summary?: string; detail?: string }[];
  beforeEach(async () => {
    http = await setUp(provideRouter([]));
    messages = [];
    TestBed.inject(MessageService).messageObserver.subscribe((m) => messages.push(...[m].flat()));
  });
  const client = () => TestBed.inject(HttpClient);
  const failed = (promise: Promise<unknown>) => promise.then(() => { throw new Error('should fail'); }, (p: Problem) => p);

  it('carry a correlation id, and the CSRF token only when they change something', () => {
    signInAs('VIEWER');
    client().get('/api/v1/a').subscribe();
    client().post('/api/v1/b', {}).subscribe();
    client().get('/i18n/en.json').subscribe();
    const read = http.expectOne('/api/v1/a').request.headers;
    const write = http.expectOne('/api/v1/b').request.headers;
    expect(read.get('X-Correlation-ID')).toMatch(/^[\w-]{32,36}$/);
    expect(read.has('X-CSRF-Token')).toBe(false);
    expect(write.get('X-CSRF-Token')).toBe('csrf-1');
    expect(http.expectOne('/i18n/en.json').request.headers.has('X-Correlation-ID')).toBe(false);
  });

  it('explain a problem in the current language with the reference for support', async () => {
    const result = failed(firstValueFrom(client().post('/api/v1/b', {})));
    http.expectOne('/api/v1/b').flush({ code: 'VALIDATION_FAILED', correlationId: 'c-9', errors: [{ field: 'name', code: 'NotBlank' }] }, FAILURE);
    expect(await result).toMatchObject({ status: 422, code: 'VALIDATION_FAILED' });
    expect(messages).toHaveLength(1);
    expect(messages[0].detail).toContain('name');
    expect(messages[0].detail).toContain('c-9');
  });

  it('read the problem inside a failed download', async () => {
    const result = failed(firstValueFrom(client().get('/api/v1/d', { responseType: 'blob' })));
    http.expectOne('/api/v1/d').flush(new Blob([JSON.stringify({ code: 'NOT_FOUND' })]), { status: 404, statusText: 'x' });
    expect((await result).code).toBe('NOT_FOUND');
  });

  it('never show the body of an unexpected answer', async () => {
    const result = failed(firstValueFrom(client().get('/api/v1/x')));
    http.expectOne('/api/v1/x').flush('<html>stack trace</html>', { status: 502, statusText: 'x' });
    expect((await result).code).toBe('UNKNOWN');
    expect(JSON.stringify(messages)).not.toContain('stack');
  });

  it('go back to the entrance when the session ended', async () => {
    signInAs('ADMIN');
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    const result = failed(firstValueFrom(client().get('/api/v1/x')));
    http.expectOne('/api/v1/x').flush({}, { status: 401, statusText: 'x' });
    await result;
    expect(TestBed.inject(Auth).user()).toBeNull();
    expect(navigate).toHaveBeenCalledWith(['/welcome'], { queryParams: { error: 'session_expired' } });
    expect(messages).toEqual([]);
  });
});

describe('Auth', () => {
  let http: HttpTestingController;
  beforeEach(async () => { http = await setUp(provideRouter([])); });

  it('reads who is signed in once', async () => {
    const auth = TestBed.inject(Auth);
    const first = auth.load();
    http.expectOne('/auth/me').flush({ name: 'A', roles: ['AUDITOR'], csrfToken: 'x' });
    expect(await first).toBe(true);
    expect(await auth.load()).toBe(true);
    http.expectNone('/auth/me');
    expect(auth.hasAny('ADMIN', 'AUDITOR')).toBe(true);
    expect(auth.hasAny('ADMIN')).toBe(false);
    expect(auth.hasAny()).toBe(true);
    expect(auth.analyst()).toBe(false);
  });

  it('stays signed out without a message when there is no session', async () => {
    const add = vi.spyOn(TestBed.inject(MessageService), 'add');
    const loaded = TestBed.inject(Auth).load();
    http.expectOne('/auth/me').flush({}, { status: 401, statusText: 'x' });
    expect(await loaded).toBe(false);
    expect(add).not.toHaveBeenCalled();
  });

  it('keeps the page to return to, without its query', () => {
    expect(TestBed.inject(Auth).loginUrl('/policies?x=1')).toBe('/auth/login?returnTo=%2Fpolicies&lang=pt-BR');
  });

  it('only forgets the user after the server ended the session', async () => {
    signInAs('ADMIN');
    const auth = TestBed.inject(Auth);
    const left = auth.logout();
    expect(auth.user()).not.toBeNull();
    http.expectOne('/auth/logout').flush(null);
    await left;
    expect(auth.user()).toBeNull();
  });
});

describe('PreferenceStore', () => {
  it('applies a choice at once and saves it in the account only when signed in', async () => {
    const http = await setUp();
    const store = TestBed.inject(PreferenceStore);
    store.change({ theme: 'DARK' }, false);
    http.expectNone('/api/v1/preferences');
    expect(document.documentElement.classList).toContain('dark');
    store.change({ theme: 'LIGHT', language: 'EN_US' }, true);
    expect(http.expectOne('/api/v1/preferences').request.body).toEqual({ theme: 'LIGHT', language: 'EN_US' });
    await vi.waitFor(() => expect(document.documentElement.lang).toBe('en'));
    expect(document.documentElement.classList).not.toContain('dark');
    expect(JSON.parse(localStorage.getItem('datashield.preferences')!)).toEqual({ theme: 'LIGHT', language: 'EN_US' });
  });

  it('follows the account, unless it has nothing saved', async () => {
    const http = await setUp();
    const store = TestBed.inject(PreferenceStore);
    store.change({ theme: 'DARK' }, false);
    store.sync();
    http.expectOne('/api/v1/preferences').flush(null, { status: 204, statusText: 'No Content' });
    expect(store.current().theme).toBe('DARK');
    store.sync();
    http.expectOne('/api/v1/preferences').flush({ theme: 'LIGHT', language: 'PT_BR' });
    expect(store.current().theme).toBe('LIGHT');
  });

  it('survives a damaged local copy', async () => {
    await setUp();
    localStorage.setItem('datashield.preferences', '{oops');
    expect(TestBed.inject(PreferenceStore).current()).toEqual({ theme: 'SYSTEM', language: 'PT_BR' });
  });
});

describe('I18n', () => {
  it('formats for the language', async () => {
    await setUp();
    const i18n = TestBed.inject(I18n);
    expect(i18n.number(1234.5, 1)).toBe('1.234,5');
    expect(i18n.number(null)).toBe('–');
    expect(i18n.bytes(1536)).toBe('1,5 KB');
    expect(i18n.nanos(2_500_000)).toBe('2,5 ms');
    expect(i18n.day('2026-03-01')).toBe('01/03');
    expect(i18n.text({ pt: 'a', en: 'b' })).toBe('a');
    await i18n.use('en');
    expect(i18n.number(1234.5, 1)).toBe('1,234.5');
    expect(i18n.text({ pt: 'a', en: 'b' })).toBe('b');
    expect(i18n.has('nothing.here')).toBe(false);
  });
});

describe('Task', () => {
  @Component({ template: '' }) class Host { readonly work: Task<string> = task<string>(); readonly auth = inject(Auth); }
  const problem: Problem = { status: 409, code: 'CONFLICT', detail: '' };

  it('drops the answer of a run that was replaced', async () => {
    await setUp();
    const { work } = TestBed.createComponent(Host).componentInstance;
    const slow = new Subject<string>();
    work.run(slow);
    expect(work.loading()).toBe(true);
    work.run(of('new'));
    slow.next('old');
    expect(work.value()).toBe('new');
    expect(work.loading()).toBe(false);
  });

  it('keeps the last result when a new run fails, and stops with the component', async () => {
    await setUp();
    const fixture = TestBed.createComponent(Host);
    const { work } = fixture.componentInstance;
    work.run(of('kept'));
    work.run(throwError(() => problem));
    expect([work.value(), work.error(), work.loading()]).toEqual(['kept', problem, false]);
    const open = new Subject<string>();
    work.run(open);
    fixture.destroy();
    expect(open.observed).toBe(false);
    work.run(NEVER);
    work.clear();
    expect([work.value(), work.error(), work.loading()]).toEqual([undefined, undefined, false]);
  });
});

describe('JobStream', () => {
  class FakeSource {
    static last: FakeSource;
    closed = false;
    onerror?: () => void;
    private listener?: (event: { data: string }) => void;
    constructor(readonly url: string) { FakeSource.last = this; }
    addEventListener(_: string, listener: (event: { data: string }) => void) { this.listener = listener; }
    send(job: Partial<Job>) { this.listener!({ data: JSON.stringify(job) }); }
    close() { this.closed = true; }
  }
  let http: HttpTestingController;
  beforeEach(async () => { vi.stubGlobal('EventSource', FakeSource); http = await setUp(); });
  afterEach(() => { vi.unstubAllGlobals(); vi.useRealTimers(); });

  const follow = () => {
    const seen: string[] = [];
    const subscription = TestBed.inject(JobStream).follow('j1').subscribe({ next: (job) => seen.push(job.status), complete: () => seen.push('end') });
    return { seen, subscription };
  };

  it('ends and closes the connection with the job', () => {
    const { seen } = follow();
    expect(FakeSource.last.url).toBe('/api/v1/jobs/j1/events');
    FakeSource.last.send({ status: 'SCANNING' });
    expect(FakeSource.last.closed).toBe(false);
    FakeSource.last.send({ status: 'COMPLETED' });
    expect(seen).toEqual(['SCANNING', 'COMPLETED', 'end']);
    expect(FakeSource.last.closed).toBe(true);
  });

  it('asks periodically when the stream breaks', () => {
    vi.useFakeTimers();
    const { seen } = follow();
    FakeSource.last.onerror!();
    expect(FakeSource.last.closed).toBe(true);
    http.expectOne('/api/v1/jobs/j1').flush({ status: 'SCANNING' });
    http.expectNone('/api/v1/jobs/j1');
    vi.advanceTimersByTime(1_500);
    http.expectOne('/api/v1/jobs/j1').flush({ status: 'FAILED' });
    vi.advanceTimersByTime(5_000);
    http.expectNone('/api/v1/jobs/j1');
    expect(seen).toEqual(['SCANNING', 'FAILED', 'end']);
  });

  it('closes the connection when the screen is left', () => {
    follow().subscription.unsubscribe();
    expect(FakeSource.last.closed).toBe(true);
  });
});

describe('parseCsv', () => {
  it('understands quotes, line breaks inside fields and missing cells', () => {
    expect(parseCsv('a,b\r\n"x, ""y""\nz",1\r\n2\r\n')).toEqual([{ a: 'x, "y"\nz', b: '1' }, { a: '2', b: '' }]);
    expect(parseCsv('')).toEqual([]);
  });
});
