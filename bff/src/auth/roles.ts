import { SetMetadata } from '@nestjs/common';

export const ROLES = ['ADMIN', 'SECURITY_ANALYST', 'AUDITOR', 'VIEWER'] as const;
export type Role = (typeof ROLES)[number];

export const PUBLIC_KEY = 'public';
export const ROLES_KEY = 'roles';

/** Route that does not need a session. */
export const Public = () => SetMetadata(PUBLIC_KEY, true);
/** Profiles accepted by a route. Without it any known profile is accepted. The backend repeats the check. */
export const Roles = (...roles: Role[]) => SetMetadata(ROLES_KEY, roles);

export const ANALYSTS: Role[] = ['ADMIN', 'SECURITY_ANALYST'];

export const knownRoles = (value: unknown): Role[] => (Array.isArray(value) ? ROLES.filter((role) => value.includes(role)) : []);
