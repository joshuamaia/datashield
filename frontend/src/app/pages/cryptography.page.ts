import { Component, computed, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { toSignal } from '@angular/core/rxjs-interop';
import { ButtonDirective } from 'primeng/button';
import { Textarea } from 'primeng/textarea';
import { Api } from '../core/api';
import { I18n } from '../core/i18n';
import { Cipher, CipherResult, CIPHERS, KeyInfo, LocalizedText } from '../core/models';
import { Notifier } from '../core/notifier';
import { task } from '../core/task';
import { EnumSelect } from '../shared/enum-select';
import { Copy, Empty, Note, Page } from '../shared/ui';

@Component({
  selector: 'app-cryptography',
  imports: [Page, ReactiveFormsModule, EnumSelect, ButtonDirective, Textarea, Note, Empty, Copy],
  template: `
    <app-page [heading]="t('crypto.title')" [subtitle]="t('crypto.subtitle')">
      <div class="grid-2" [formGroup]="form">
        <section class="card stack">
          <app-enum kind="Cipher" [values]="ciphers" [label]="t('crypto.algorithm')" formControlName="algorithm" />
          @let algorithm = form.controls.algorithm.value;
          <p>{{ t('CipherText.' + algorithm + '.how') }}</p>
          <dl class="stack-sm small"><div><dt><strong>{{ t('crypto.useCases') }}</strong></dt><dd class="muted">{{ t('CipherText.' + algorithm + '.use') }}</dd></div><div><dt><strong>{{ t('crypto.limits') }}</strong></dt><dd class="muted">{{ t('CipherText.' + algorithm + '.limit') }}</dd></div></dl>
        </section>
        <section class="card stack-sm">
          <div class="row between"><h2>{{ t('crypto.keys') }}</h2><button pButton type="button" size="small" [loading]="generating.loading()" (click)="generate()"><i class="pi pi-key" aria-hidden="true"></i>{{ t('crypto.generate') }}</button></div>
          <p class="small muted">{{ t('crypto.keysText') }}</p>
          @for (key of usable(); track key.id) {
            <div class="key" [class.selected]="key.id === selected()">
              <label class="check"><input type="radio" name="key" [value]="key.id" [checked]="key.id === selected()" (change)="selected.set(key.id)"><span><strong>{{ t('crypto.bits', { bits: key.keyBits }) }}</strong> <code>{{ key.id.slice(0, 8) }}</code><br><span class="small muted">{{ t('crypto.expires', { date: i18n.date(key.expiresAt) }) }}</span></span></label>
              <button pButton type="button" size="small" [text]="true" severity="danger" (click)="discard(key)">{{ t('crypto.discard') }}</button>
              @if (key.publicKeyPem) { <details><summary class="small">{{ t('crypto.publicKey') }}</summary><pre class="output">{{ key.publicKeyPem }}</pre></details> }
            </div>
          } @empty { <app-empty icon="pi-key" [text]="t('crypto.noKeys')" /> }
        </section>
      </div>

      <section class="card stack" [formGroup]="form">
        <div class="grid-2">
          <div class="field"><label for="plain">{{ t('crypto.plain') }}</label><textarea pTextarea id="plain" class="editor" rows="7" formControlName="plain" maxlength="50000" spellcheck="false"></textarea>
            <div class="row"><button pButton type="button" [disabled]="generating.loading() || keys.loading() || !selected() || !form.controls.plain.value" [loading]="encryption.loading()" (click)="encrypt()"><i class="pi pi-lock" aria-hidden="true"></i>{{ t('crypto.encrypt') }}</button></div></div>
          <div class="field"><label for="cipher">{{ t('crypto.cipher') }}</label><textarea pTextarea id="cipher" class="editor" rows="7" formControlName="cipher" maxlength="200000" spellcheck="false"></textarea>
            <div class="row"><button pButton type="button" [outlined]="true" [disabled]="generating.loading() || keys.loading() || !selected() || !form.controls.cipher.value" [loading]="decryption.loading()" (click)="decrypt()"><i class="pi pi-lock-open" aria-hidden="true"></i>{{ t('crypto.decrypt') }}</button>@if (form.controls.cipher.value) { <app-copy [value]="form.controls.cipher.value" /> }</div></div>
        </div>
        @if (last(); as r) {
          <div aria-live="polite" class="stack-sm">
            <h2>{{ t(r.operation === 'encrypt' ? 'crypto.encrypted' : 'crypto.decrypted') }}</h2>
            @if (r.operation === 'decrypt') { <pre class="output">{{ r.result.output }}</pre> }
            <dl class="facts">
              <div><dt>{{ t('crypto.algorithm') }}</dt><dd>{{ t('Cipher.' + r.result.algorithm) }}</dd></div><div><dt>{{ t('crypto.keySize') }}</dt><dd>{{ t('crypto.bits', { bits: r.result.keyBits }) }}</dd></div>
              <div><dt>{{ t('crypto.time') }}</dt><dd>{{ i18n.nanos(r.result.elapsedNanos) }}</dd></div><div><dt>{{ t('crypto.input') }}</dt><dd>{{ i18n.bytes(r.result.inputBytes) }}</dd></div><div><dt>{{ t('crypto.output') }}</dt><dd>{{ i18n.bytes(r.result.outputBytes) }}</dd></div><div><dt>{{ t('crypto.representation') }}</dt><dd>{{ t(r.operation === 'encrypt' ? 'crypto.asBase64' : 'crypto.asText') }}</dd></div>
            </dl>
          </div>
        }
        <app-note>{{ t('crypto.nonce') }}</app-note>
      </section>

      <form class="card stack" [formGroup]="encoding" (ngSubmit)="encode(false)">
        <h2>{{ t('crypto.base64') }}</h2><p class="muted">{{ t('crypto.base64Text') }}</p>
        <div class="field"><label for="plain-content">{{ t('crypto.content') }}</label><textarea pTextarea id="plain-content" class="editor" rows="3" formControlName="content" maxlength="50000" spellcheck="false"></textarea></div>
        <div class="row"><button pButton type="submit" [outlined]="true">{{ t('crypto.encode') }}</button><button pButton type="button" [outlined]="true" (click)="encode(true)">{{ t('crypto.decode') }}</button></div>
        @if (encoded.value(); as e) { <pre class="output" aria-live="polite">{{ e.result }}</pre><app-note warn>{{ i18n.text(e.notice) }}</app-note> }
      </form>
    </app-page>`,
  styles: `.key { display: flex; flex-wrap: wrap; justify-content: space-between; gap: 0.5rem; padding: 0.6rem 0.75rem; border: 1px solid var(--ds-border); border-radius: 8px; } .key.selected { border-color: var(--ds-accent); background: var(--ds-accent-soft); } details { width: 100%; }`,
})
export class CryptographyPage {
  protected readonly i18n = inject(I18n);
  protected readonly t = this.i18n.t;
  private readonly api = inject(Api);
  private readonly notifier = inject(Notifier);
  private readonly fb = inject(NonNullableFormBuilder);
  protected readonly ciphers = CIPHERS;
  protected readonly form = this.fb.group({ algorithm: this.fb.control<Cipher>('AES_256_GCM'), plain: ['', Validators.maxLength(50_000)], cipher: '' });
  private readonly algorithm = toSignal(this.form.controls.algorithm.valueChanges, { initialValue: 'AES_256_GCM' as Cipher });
  protected readonly keys = task<KeyInfo[]>();
  protected readonly usable = computed(() => (this.keys.value() ?? []).filter((key) => key.algorithm === this.algorithm()));
  private readonly picked = signal<string | undefined>(undefined);
  protected readonly selected = Object.assign(computed(() => (this.usable().find((key) => key.id === this.picked()) ?? this.usable()[0])?.id), { set: (id: string) => this.picked.set(id) });
  protected readonly generating = task<KeyInfo>();
  protected readonly encryption = task<CipherResult>();
  protected readonly decryption = task<CipherResult>();
  protected readonly last = signal<{ operation: 'encrypt' | 'decrypt'; result: CipherResult } | undefined>(undefined);
  protected readonly encoding = this.fb.group({ content: '' });
  protected readonly encoded = task<{ result: string; notice: LocalizedText }>();

  constructor() { this.keys.run(this.api.keys()); }

  protected generate(): void {
    this.generating.run(this.api.generateKey(this.algorithm()), (key) => {
      this.keys.value.update((all) => [key, ...(all ?? [])]);
      this.picked.set(key.id);
      this.notifier.success('crypto.generated');
    });
  }

  protected discard(key: KeyInfo): void {
    this.api.discardKey(key.id).subscribe(() => { this.keys.value.update((all) => all?.filter((k) => k.id !== key.id)); this.notifier.success('crypto.discarded'); });
  }

  protected encrypt(): void {
    this.encryption.run(this.api.cipher('encrypt', { algorithm: this.algorithm(), keyId: this.selected()!, content: this.form.controls.plain.value }), (result) => {
      this.form.controls.cipher.setValue(result.output);
      this.last.set({ operation: 'encrypt', result });
    });
  }

  protected decrypt(): void {
    this.decryption.run(this.api.cipher('decrypt', { algorithm: this.algorithm(), keyId: this.selected()!, content: this.form.controls.cipher.value.trim() }), (result) => this.last.set({ operation: 'decrypt', result }));
  }

  protected encode(decode: boolean): void { this.encoded.run(this.api.base64(this.encoding.controls.content.value, decode)); }
}
