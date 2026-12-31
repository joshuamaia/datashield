import { HttpEventType } from '@angular/common/http';
import { Component, computed, DestroyRef, effect, inject, signal, untracked } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule } from '@angular/forms';
import { ConfirmationService } from 'primeng/api';
import { ButtonDirective } from 'primeng/button';
import { Paginator, PaginatorState } from 'primeng/paginator';
import { ProgressBar } from 'primeng/progressbar';
import { ToggleSwitch } from 'primeng/toggleswitch';
import { Api } from '../core/api';
import { I18n } from '../core/i18n';
import { JobStream } from '../core/job-stream';
import { Analysis, Exposure, EXPOSURES, Job, Page as PageOf, PreviewRow, Purpose, PURPOSES, terminal } from '../core/models';
import { Notifier } from '../core/notifier';
import { task } from '../core/task';
import { EnumSelect } from '../shared/enum-select';
import { FileDrop, SamplePicker } from '../shared/file-input';
import { Changes } from '../shared/results';
import { Empty, LevelTag, Loading, Note, Page, RiskScore, Tag } from '../shared/ui';

const EXTENSIONS = ['csv', 'json', 'xml', 'xlsx', 'txt'];
interface Upload { key: number; name: string; percent: number }

@Component({
  selector: 'app-files',
  imports: [Page, ReactiveFormsModule, EnumSelect, FileDrop, SamplePicker, ButtonDirective, ProgressBar, ToggleSwitch, Paginator, Note, Empty, Loading, Tag, LevelTag, RiskScore, Changes],
  templateUrl: './files.page.html',
  styles: `.job { display: flex; flex-direction: column; gap: 0.5rem; padding: 0.9rem 1rem; border: 1px solid var(--ds-border); border-radius: 8px; } .name { overflow-wrap: anywhere; }`,
})
export class FilesPage {
  protected readonly i18n = inject(I18n);
  protected readonly t = this.i18n.t;
  protected readonly notifier = inject(Notifier);
  private readonly api = inject(Api);
  private readonly stream = inject(JobStream);
  private readonly confirm = inject(ConfirmationService);
  private readonly destroy = inject(DestroyRef);
  private readonly fb = inject(NonNullableFormBuilder);
  protected readonly accept = EXTENSIONS.map((e) => `.${e}`).join();
  protected readonly purposes = PURPOSES;
  protected readonly exposures = EXPOSURES;
  protected readonly terminal = terminal;
  protected readonly form = this.fb.group({ purpose: this.fb.control<Purpose>('INTERNAL_OPERATION'), exposure: this.fb.control<Exposure>('INTERNAL'), protectUnmatched: true });

  protected readonly uploads = signal<Upload[]>([]);
  private sequence = 0;
  private readonly followed = new Set<string>();
  protected readonly page = signal({ page: 0, size: 10 });
  protected readonly list = task<PageOf<Job>>();
  protected readonly jobs = computed(() => this.list.value()?.items ?? []);
  protected readonly selected = signal<Job | undefined>(undefined);
  protected readonly preview = task<PreviewRow[]>();
  protected readonly analysis = task<Analysis>();

  constructor() { effect(() => { this.page(); untracked(() => this.load()); }); }

  private load(): void {
    this.list.run(this.api.jobs(this.page()), ({ items }) => items.filter((job) => !terminal(job.status)).forEach((job) => this.follow(job.id)));
  }

  protected send(files: File[]): void {
    for (const file of files) {
      if (!EXTENSIONS.includes(file.name.split('.').pop()?.toLowerCase() ?? '')) this.notifier.warn('files.unsupported', { name: file.name });
      else this.upload(file);
    }
  }

  private upload(file: File): void {
    const key = ++this.sequence;
    this.uploads.update((all) => [...all, { key, name: file.name, percent: 0 }]);
    const done = () => this.uploads.update((all) => all.filter((u) => u.key !== key));
    this.api.upload(file, this.form.getRawValue()).pipe(takeUntilDestroyed(this.destroy)).subscribe({
      next: (event) => {
        if (event.type === HttpEventType.UploadProgress && event.total) {
          const percent = Math.round((100 * event.loaded) / event.total);
          this.uploads.update((all) => all.map((u) => (u.key === key ? { ...u, percent } : u)));
        } else if (event.type === HttpEventType.Response && event.body) {
          const job = event.body;
          done();
          this.list.value.update((list) => list && { ...list, total: list.total + 1, items: [job, ...list.items].slice(0, list.size) });
          this.follow(job.id);
        }
      },
      error: done,
    });
  }

  private follow(id: string): void {
    if (this.followed.has(id)) return;
    this.followed.add(id);
    this.stream.follow(id).pipe(takeUntilDestroyed(this.destroy)).subscribe({
      next: (job) => {
        this.replace(job);
        if (job.status === 'COMPLETED') { this.notifier.success('files.completed', { name: job.fileLabel }); this.open(job); }
      },
      error: () => this.followed.delete(id),
      complete: () => this.followed.delete(id),
    });
  }

  private replace(job: Job): void {
    this.list.value.update((list) => list && { ...list, items: list.items.map((j) => (j.id === job.id ? job : j)) });
    if (this.selected()?.id === job.id) this.selected.set(job);
  }

  protected open(job: Job): void {
    this.selected.set(job);
    this.preview.clear();
    this.analysis.clear();
    if (job.downloadable) this.preview.run(this.api.preview(job.id));
    if (job.analysisId) this.analysis.run(this.api.analysis(job.analysisId));
  }

  protected cancel(job: Job): void { this.api.cancelJob(job.id).subscribe((updated) => this.replace(updated)); }
  protected download(job: Job): void { this.api.downloadJob(job.id).subscribe(); }

  protected remove(job: Job): void {
    this.confirm.confirm({
      header: this.t('files.deleteTitle'), message: this.t('files.deleteText'), acceptLabel: this.t('common.delete'), rejectLabel: this.t('common.cancel'), acceptButtonStyleClass: 'p-button-danger',
      accept: () => this.api.deleteJob(job.id).subscribe(() => {
        if (this.selected()?.id === job.id) this.selected.set(undefined);
        this.notifier.success('common.deleted');
        this.load();
      }),
    });
  }

  protected turn(event: PaginatorState): void { this.page.set({ page: event.page ?? 0, size: event.rows ?? 10 }); }
}
