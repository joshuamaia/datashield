import { Throttle } from '@nestjs/throttler';

/** Stricter rate for operations that cost CPU in the backend. Read on each request, after the configuration is loaded. */
export const Heavy = () => Throttle({ default: { limit: () => Number(process.env.RATE_LIMIT_HEAVY_PER_MINUTE || 60), ttl: 60_000 } });
