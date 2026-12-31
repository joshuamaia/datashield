import { inject, Injectable } from '@angular/core';
import { EMPTY, expand, Observable, switchMap, takeWhile, timer } from 'rxjs';
import { Api } from './api';
import { Job, terminal } from './models';

const POLL_MS = 1_500;

/** Follows a job until it ends: server-sent events, or polling when the stream breaks for good. */
@Injectable({ providedIn: 'root' })
export class JobStream {
  private readonly api = inject(Api);

  follow(id: string): Observable<Job> {
    return new Observable<Job>((subscriber) => {
      const source = new EventSource(`/api/v1/jobs/${id}/events`);
      source.addEventListener('progress', (event) => {
        const job = JSON.parse((event as MessageEvent<string>).data) as Job;
        subscriber.next(job);
        if (terminal(job.status)) {
          source.close(); // otherwise the browser would reconnect after the server ends the stream
          subscriber.complete();
        }
      });
      source.onerror = () => {
        source.close();
        subscriber.add(this.poll(id).subscribe(subscriber));
      };
      return () => source.close();
    });
  }

  private poll(id: string): Observable<Job> {
    return this.api.job(id).pipe(
      expand((job) => (terminal(job.status) ? EMPTY : timer(POLL_MS).pipe(switchMap(() => this.api.job(id))))),
      takeWhile((job) => !terminal(job.status), true),
    );
  }
}
