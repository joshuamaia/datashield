import { Role } from '../core/models';

export interface NavItem { path: string; icon: string; key: string; roles?: Role[] }
export interface NavGroup { key: string; items: NavItem[] }

const ANALYSTS: Role[] = ['ADMIN', 'SECURITY_ANALYST'];

/** The same list feeds the menu and the route guards. */
export const NAVIGATION: NavGroup[] = [
  { key: 'nav.overview', items: [{ path: 'dashboard', icon: 'pi-chart-bar', key: 'dashboard.title' }] },
  { key: 'nav.discover', items: [
    { path: 'scanner', icon: 'pi-search', key: 'scanner.title', roles: ANALYSTS },
    { path: 'detection-rules', icon: 'pi-filter', key: 'rules.title', roles: ANALYSTS },
    { path: 'classification', icon: 'pi-tags', key: 'classification.title' },
  ] },
  { key: 'nav.protect', items: [
    { path: 'files', icon: 'pi-file-arrow-up', key: 'files.title', roles: ANALYSTS },
    { path: 'policies', icon: 'pi-sliders-h', key: 'policies.title' },
    { path: 'masking', icon: 'pi-eye-slash', key: 'masking.title' },
    { path: 'anonymization', icon: 'pi-users', key: 'anonymization.title' },
    { path: 'cryptography', icon: 'pi-lock', key: 'crypto.title' },
    { path: 'hashing', icon: 'pi-hashtag', key: 'hashing.title' },
  ] },
  { key: 'nav.govern', items: [
    { path: 'risk', icon: 'pi-gauge', key: 'risk.title' },
    { path: 'compliance', icon: 'pi-check-square', key: 'compliance.title' },
    { path: 'audit', icon: 'pi-list-check', key: 'audit.title', roles: ['ADMIN', 'AUDITOR'] },
    { path: 'reports', icon: 'pi-file', key: 'reports.title', roles: ['ADMIN', 'SECURITY_ANALYST', 'AUDITOR'] },
  ] },
  { key: 'nav.learn', items: [{ path: 'playground', icon: 'pi-graduation-cap', key: 'playground.title' }] },
];
