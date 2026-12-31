import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { ApplicationConfig, inject, provideAppInitializer, provideBrowserGlobalErrorListeners, provideZonelessChangeDetection } from '@angular/core';
import { provideRouter, TitleStrategy, withComponentInputBinding, withInMemoryScrolling } from '@angular/router';
import { provideTransloco } from '@jsverse/transloco';
import { definePreset } from '@primeuix/themes';
import Aura from '@primeuix/themes/aura';
import { ConfirmationService, MessageService } from 'primeng/api';
import { providePrimeNG } from 'primeng/config';
import { reportErrors, requestHeaders } from './core/http';
import { TranslationLoader } from './core/i18n';
import { PreferenceStore } from './core/preferences';
import { PageTitles } from './core/titles';
import { routes } from './app.routes';

/** Primary steps chosen to keep at least 4.5:1 between text and fill in both themes. */
const DataShield = definePreset(Aura, {
  components: {
    button: {
      colorScheme: {
        light: {
          root: { danger: { background: '{red.700}', hoverBackground: '{red.800}', activeBackground: '{red.900}', borderColor: '{red.700}', hoverBorderColor: '{red.800}', activeBorderColor: '{red.900}' } },
          text: { danger: { color: '{red.700}' } },
          outlined: { danger: { color: '{red.700}' } },
        },
      },
    },
  },
  semantic: {
    primary: Object.fromEntries([50, 100, 200, 300, 400, 500, 600, 700, 800, 900, 950].map((step) => [step, `{blue.${step}}`])),
    colorScheme: {
      light: { primary: { color: '{blue.700}', contrastColor: '#ffffff', hoverColor: '{blue.800}', activeColor: '{blue.900}' } },
      dark: { primary: { color: '{blue.400}', contrastColor: '{slate.950}', hoverColor: '{blue.300}', activeColor: '{blue.200}' }, surface: Object.fromEntries([0, 50, 100, 200, 300, 400, 500, 600, 700, 800, 900, 950].map((step) => [step, step ? `{slate.${step}}` : '#ffffff'])) },
    },
  },
});

export const appConfig: ApplicationConfig = {
  providers: [
    provideZonelessChangeDetection(),
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes, withComponentInputBinding(), withInMemoryScrolling({ scrollPositionRestoration: 'top' })),
    { provide: TitleStrategy, useClass: PageTitles },
    provideHttpClient(withInterceptors([requestHeaders, reportErrors])),
    provideTransloco({ config: { availableLangs: ['pt-BR', 'en'], defaultLang: 'pt-BR', prodMode: true, missingHandler: { logMissingKey: false } }, loader: TranslationLoader }),
    providePrimeNG({ theme: { preset: DataShield, options: { darkModeSelector: '.dark' } } }),
    MessageService, ConfirmationService,
    provideAppInitializer(() => inject(PreferenceStore).start()),
  ],
};
