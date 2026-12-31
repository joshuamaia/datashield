import { Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { setUp } from '../../testing/app';
import { I18n } from '../core/i18n';
import { Assessment } from '../core/models';
import { EnumSelect } from './enum-select';
import { FileDrop } from './file-input';
import { RiskPanel } from './results';

@Component({ imports: [EnumSelect, ReactiveFormsModule], template: `<app-enum kind="Level" [values]="['PUBLIC', 'RESTRICTED']" label="Nível" [formControl]="control" />` })
class Form { readonly control = new FormControl<string | null>('PUBLIC'); }

@Component({ imports: [FileDrop], template: `<app-drop [multiple]="multiple()" (chosen)="files = $event" />` })
class Drop { readonly multiple = signal(false); files: File[] = []; }

describe('EnumSelect', () => {
  let fixture: ComponentFixture<Form>;
  beforeEach(async () => { await setUp(); fixture = TestBed.createComponent(Form); await fixture.whenStable(); });
  const box = () => fixture.nativeElement.querySelector('[role=combobox]') as HTMLElement;

  it('has the label as its accessible name and shows the translated value', async () => {
    expect(document.getElementById(box().getAttribute('aria-labelledby')!)!.textContent).toBe('Nível');
    expect(box().textContent).toContain('Público');
    await TestBed.inject(I18n).use('en');
    await fixture.whenStable();
    expect(box().textContent).toContain('Public');
  });

  it('gives the chosen value to the form and follows it', async () => {
    box().click();
    await fixture.whenStable();
    [...document.querySelectorAll<HTMLElement>('[role=option]')].find((o) => o.textContent!.includes('Restrito'))!.click();
    await fixture.whenStable();
    expect(fixture.componentInstance.control.value).toBe('RESTRICTED');
    fixture.componentInstance.control.setValue('PUBLIC');
    await fixture.whenStable();
    expect(box().textContent).toContain('Público');
    fixture.componentInstance.control.disable();
    await fixture.whenStable();
    expect(box().getAttribute('aria-disabled')).toBe('true');
  });
});

describe('FileDrop', () => {
  it('delivers one file, or all of them when several are allowed', async () => {
    await setUp();
    const fixture = TestBed.createComponent(Drop);
    await fixture.whenStable();
    const files = [new File(['a'], 'a.txt'), new File(['b'], 'b.txt')];
    const drop = () => {
      const event = new Event('drop', { cancelable: true });
      Object.assign(event, { dataTransfer: { files } });
      fixture.nativeElement.querySelector('app-drop').dispatchEvent(event);
      return event;
    };
    expect(drop().defaultPrevented).toBe(true); // otherwise the browser would open the file
    expect(fixture.componentInstance.files).toEqual([files[0]]);
    fixture.componentInstance.multiple.set(true);
    await fixture.whenStable();
    drop();
    expect(fixture.componentInstance.files).toEqual(files);
  });
});

describe('RiskPanel', () => {
  it('explains the score with its factors and the limits of the model', async () => {
    await setUp();
    const fixture = TestBed.createComponent(RiskPanel);
    const risk = { initialScore: 80, residualScore: 20, factors: [{ factor: 'CATEGORY', weight: 0.25, initialPoints: 25, residualPoints: 5 }], recommendations: [{ data: { type: 'CPF', level: 'CONFIDENTIAL' }, technique: 'TOKENIZE' }] };
    fixture.componentRef.setInput('risk', risk as unknown as Assessment);
    await fixture.whenStable();
    const root = fixture.nativeElement as HTMLElement;
    expect(root.textContent).toContain('25 → 5');
    expect(root.textContent).toContain('não uma certificação');
    expect(root.querySelector<HTMLElement>('.before')!.style.width).toBe('100%');
    expect(root.querySelector<HTMLElement>('.after')!.style.width).toBe('20%');
    expect(root.textContent).toContain('CPF');
  });
});
