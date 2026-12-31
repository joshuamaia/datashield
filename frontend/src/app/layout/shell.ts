import { Component, computed, inject, signal } from '@angular/core';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ButtonDirective } from 'primeng/button';
import { filter, skip } from 'rxjs';
import { Auth } from '../core/auth';
import { I18n } from '../core/i18n';
import { PreferenceStore } from '../core/preferences';
import { DisplaySettings } from './display-settings';
import { NAVIGATION } from './navigation';

@Component({
  selector: 'app-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, ButtonDirective, DisplaySettings],
  templateUrl: './shell.html',
  styleUrl: './shell.scss',
  host: { '[class.collapsed]': 'collapsed()', '[class.open]': 'open()', '(keydown.escape)': 'open.set(false)' },
})
export class Shell {
  protected readonly t = inject(I18n).t;
  protected readonly auth = inject(Auth);
  private readonly router = inject(Router);
  protected readonly collapsed = signal(false);
  /** The menu over the page, on small screens. */
  protected readonly open = signal(false);
  protected readonly navigation = computed(() => NAVIGATION.map((group) => ({ ...group, items: group.items.filter((item) => this.auth.hasAny(...(item.roles ?? []))) })).filter((group) => group.items.length));

  constructor() {
    inject(PreferenceStore).sync();
    // The first navigation only opens the application: focus stays at the top, where the skip link is.
    this.router.events.pipe(filter((event) => event instanceof NavigationEnd), skip(1), takeUntilDestroyed()).subscribe(() => {
      this.open.set(false);
      document.getElementById('content')?.focus({ preventScroll: true }); // screen readers start at the new page
    });
  }

  protected skip(event: Event): void {
    event.preventDefault();
    document.getElementById('content')?.focus();
  }

  protected async logout(): Promise<void> {
    await this.auth.logout();
    await this.router.navigateByUrl('/welcome');
  }
}
