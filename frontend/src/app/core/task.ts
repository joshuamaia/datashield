import { DestroyRef, inject, signal } from '@angular/core';
import { Observable, Subscription } from 'rxjs';
import { Problem } from './models';

/** One asynchronous operation of a screen: its result, whether it is running and how it failed. A new run replaces the previous one. */
export class Task<T> {
  readonly value = signal<T | undefined>(undefined);
  readonly loading = signal(false);
  readonly error = signal<Problem | undefined>(undefined);
  private subscription?: Subscription;

  constructor(destroy: DestroyRef) { destroy.onDestroy(() => this.subscription?.unsubscribe()); }

  run(source: Observable<T>, done?: (value: T) => void): void {
    this.subscription?.unsubscribe();
    this.loading.set(true);
    this.error.set(undefined);
    this.subscription = source.subscribe({
      next: (value) => { this.value.set(value); this.loading.set(false); done?.(value); },
      error: (problem: Problem) => { this.error.set(problem); this.loading.set(false); },
    });
  }

  clear(): void {
    this.subscription?.unsubscribe();
    this.loading.set(false);
    this.error.set(undefined);
    this.value.set(undefined);
  }
}

export const task = <T>() => new Task<T>(inject(DestroyRef));
