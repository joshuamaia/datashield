import { Type } from '@angular/core';
import { Routes } from '@angular/router';
import { signedIn, withRole } from './core/auth';
import { NAVIGATION } from './layout/navigation';

const PAGES: Record<string, () => Promise<Type<unknown>>> = {
  dashboard: () => import('./pages/dashboard.page').then((m) => m.DashboardPage),
  scanner: () => import('./pages/scanner.page').then((m) => m.ScannerPage),
  'detection-rules': () => import('./pages/rules.page').then((m) => m.RulesPage),
  classification: () => import('./pages/classification.page').then((m) => m.ClassificationPage),
  files: () => import('./pages/files.page').then((m) => m.FilesPage),
  policies: () => import('./pages/policies.page').then((m) => m.PoliciesPage),
  masking: () => import('./pages/masking.page').then((m) => m.MaskingPage),
  anonymization: () => import('./pages/anonymization.page').then((m) => m.AnonymizationPage),
  cryptography: () => import('./pages/cryptography.page').then((m) => m.CryptographyPage),
  hashing: () => import('./pages/hashing.page').then((m) => m.HashingPage),
  risk: () => import('./pages/risk.page').then((m) => m.RiskPage),
  compliance: () => import('./pages/compliance.page').then((m) => m.CompliancePage),
  audit: () => import('./pages/audit.page').then((m) => m.AuditPage),
  reports: () => import('./pages/reports.page').then((m) => m.ReportsPage),
  playground: () => import('./pages/playground.page').then((m) => m.PlaygroundPage),
};

export const routes: Routes = [
  { path: 'welcome', title: 'welcome.title', loadComponent: () => import('./pages/welcome.page').then((m) => m.WelcomePage) },
  {
    path: '', canActivate: [signedIn], loadComponent: () => import('./layout/shell').then((m) => m.Shell),
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
      ...NAVIGATION.flatMap((group) => group.items).map((item) => ({ path: item.path, title: item.key, canActivate: [withRole(...(item.roles ?? []))], loadComponent: PAGES[item.path] })),
      { path: 'playground/:id', title: 'playground.title', loadComponent: () => import('./pages/scenario.page').then((m) => m.ScenarioPage) },
      { path: 'forbidden', title: 'forbidden.title', loadComponent: () => import('./pages/notice.page').then((m) => m.NoticePage), data: { key: 'forbidden' } },
      { path: '**', title: 'notFound.title', loadComponent: () => import('./pages/notice.page').then((m) => m.NoticePage), data: { key: 'notFound' } },
    ],
  },
];
