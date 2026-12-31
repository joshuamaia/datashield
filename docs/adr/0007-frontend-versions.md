# 7. Angular 21 and PrimeNG 21

**Status:** accepted

**Context.** The project cannot depend on paid components. PrimeNG 22 requires a commercial licence; the community
releases of version 21 are MIT.

**Decision.** Use Angular 21 with PrimeNG 21, both from the same generation. Only versions without the `-lts` suffix are allowed.
Charts use Chart.js, translations use Transloco so that the language changes without a new build. NestJS stays on version 11.

**Consequences.** Moving to Angular 22 needs another component library or a fork. Components are wrapped in `shared/` where
the application needs more than the library offers, for example the accessible name of drop-downs. The CSP has to allow
inline styles.
