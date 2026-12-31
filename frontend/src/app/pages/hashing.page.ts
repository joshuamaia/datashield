import { Component, computed, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ButtonDirective } from 'primeng/button';
import { InputText } from 'primeng/inputtext';
import { Textarea } from 'primeng/textarea';
import { Api } from '../core/api';
import { I18n } from '../core/i18n';
import { Avalanche, Benchmark, BruteForce, Hash, HASHES, HashResult, LocalizedText, PasswordResult } from '../core/models';
import { task } from '../core/task';
import { EnumSelect } from '../shared/enum-select';
import { FileDrop } from '../shared/file-input';
import { Copy, Note, Page } from '../shared/ui';

@Component({
  selector: 'app-hashing',
  imports: [Page, ReactiveFormsModule, EnumSelect, FileDrop, ButtonDirective, InputText, Textarea, Note, Copy],
  templateUrl: './hashing.page.html',
  styles: `.bits { display: grid; grid-template-columns: repeat(auto-fill, minmax(8px, 1fr)); gap: 2px; } .bits i { height: 8px; border-radius: 1px; background: var(--ds-grid); } .bits i.on { background: var(--ds-series-2); } .verdict { width: fit-content; }`,
})
export class HashingPage {
  protected readonly i18n = inject(I18n);
  protected readonly t = this.i18n.t;
  private readonly api = inject(Api);
  private readonly fb = inject(NonNullableFormBuilder);
  protected readonly hashes = HASHES;
  private readonly algorithm = () => this.fb.control<Hash>('SHA_256');

  protected readonly text = this.fb.group({ algorithm: this.algorithm(), content: 'DataShield', secret: ['', [Validators.minLength(8), Validators.maxLength(200)]], expected: '' });
  protected readonly hash = task<HashResult>();
  protected readonly comparison = task<{ matches: boolean; actual: string }>();

  protected readonly file = this.fb.group({ algorithm: this.algorithm(), expected: ['', Validators.pattern(/^\s*[0-9a-fA-F]*\s*$/)] });
  protected readonly fileName = signal('');
  protected readonly fileHash = task<{ hash: HashResult; matches: boolean | null }>();

  protected readonly pair = this.fb.group({ algorithm: this.algorithm(), first: 'DataShield', second: 'DataShielb' });
  protected readonly avalanche = task<Avalanche>();
  /** One square per bit of the two results, filled when it differs. */
  protected readonly bits = computed(() => {
    const a = this.avalanche.value();
    return a ? [...a.first].flatMap((c, i) => { const x = parseInt(c, 16) ^ parseInt(a.second[i], 16); return [8, 4, 2, 1].map((bit) => (x & bit) !== 0); }) : [];
  });

  protected readonly password = this.fb.group({ scheme: 'ARGON2ID', password: ['', [Validators.required, Validators.maxLength(72)]], hash: '' });
  protected readonly passwordHash = task<PasswordResult>();
  protected readonly passwordCheck = task<{ matches: boolean }>();

  protected readonly cpf = this.fb.group({ cpf: ['529.982.247-25', Validators.required] });
  protected readonly attack = task<BruteForce>();
  protected readonly benchmark = task<Benchmark[]>();
  protected readonly legacyText = this.fb.group({ content: 'DataShield' });
  protected readonly legacy = task<{ hashes: HashResult[]; warning: LocalizedText }>();

  private keyed() {
    const { algorithm, content, secret } = this.text.getRawValue();
    return { algorithm, content, ...(secret ? { secret } : {}) };
  }

  protected generate(): void { if (this.text.valid) this.hash.run(this.api.hash(this.keyed())); else this.text.markAllAsTouched(); }
  protected compare(): void { if (this.text.valid) this.comparison.run(this.api.verifyHash({ ...this.keyed(), expected: this.text.controls.expected.value.trim() })); }

  protected hashFile(file: File): void {
    if (this.file.invalid) { this.file.markAllAsTouched(); return; }
    this.fileName.set(file.name);
    this.fileHash.run(this.api.hashFile(file, this.file.controls.algorithm.value, this.file.controls.expected.value.trim()));
  }

  protected compareInputs(): void { const { algorithm, first, second } = this.pair.getRawValue(); this.avalanche.run(this.api.avalanche(algorithm, first, second)); }

  protected hashPassword(): void {
    if (this.password.controls.password.invalid) { this.password.markAllAsTouched(); return; }
    const { scheme, password } = this.password.getRawValue();
    this.passwordHash.run(this.api.hashPassword(scheme, password), (result) => this.password.controls.hash.setValue(result.first));
  }

  protected checkPassword(): void { const { password, hash } = this.password.getRawValue(); this.passwordCheck.run(this.api.verifyPassword(password, hash.trim())); }
  protected runAttack(): void { this.attack.run(this.api.lowEntropy(this.cpf.controls.cpf.value.trim())); }
  protected runBenchmark(): void { this.benchmark.run(this.api.benchmark(this.text.controls.content.value.slice(0, 10_000))); }
  protected runLegacy(): void { this.legacy.run(this.api.legacyHash(this.legacyText.controls.content.value)); }
}
