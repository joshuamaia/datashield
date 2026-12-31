import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { ConfirmDialog } from 'primeng/confirmdialog';
import { Toast } from 'primeng/toast';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, Toast, ConfirmDialog],
  template: `<router-outlet /><p-toast position="bottom-right" [breakpoints]="{ '640px': { width: 'calc(100vw - 2rem)', right: '1rem' } }" /><p-confirmdialog [style]="{ width: '28rem' }" />`,
})
export class App {}
