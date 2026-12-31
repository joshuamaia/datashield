import { Controller, DynamicModule, Get, Module } from '@nestjs/common';
import { APP_FILTER, APP_GUARD } from '@nestjs/core';
import { ApiTags } from '@nestjs/swagger';
import { SkipThrottle, ThrottlerModule } from '@nestjs/throttler';
import { AuthController } from './auth/auth.controller.js';
import { RateLimitGuard, SessionGuard } from './auth/guards.js';
import { OidcPort } from './auth/oidc.port.js';
import { Public } from './auth/roles.js';
import { TokenService } from './auth/token.service.js';
import { BackendClient } from './backend/backend.client.js';
import { ProblemFilter } from './common/problem.js';
import { CONFIG, type AppConfig } from './config.js';
import { DetectionRuleController, FileController, ScanController } from './features/analysis.controllers.js';
import { AuditController, ClassificationController, ComplianceController, PolicyController, ReportController, RiskController, WorkspaceController } from './features/governance.controllers.js';
import { CryptoController, ProtectionController } from './features/laboratory.controllers.js';

@ApiTags('Health') @Controller('health')
class HealthController {
  @Public() @SkipThrottle() @Get() health() { return { status: 'UP' }; }
}

@Module({})
export class AppModule {
  /** The identity provider is a parameter so tests can replace it. */
  static register(config: AppConfig, oidc: new (config: AppConfig) => OidcPort): DynamicModule {
    return {
      module: AppModule,
      imports: [ThrottlerModule.forRoot([{ limit: config.requestsPerMinute, ttl: 60_000 }])],
      controllers: [HealthController, AuthController, ScanController, DetectionRuleController, FileController, ProtectionController, CryptoController, ClassificationController,
        PolicyController, RiskController, ComplianceController, AuditController, ReportController, WorkspaceController],
      providers: [
        { provide: CONFIG, useValue: config },
        { provide: OidcPort, useClass: oidc },
        TokenService, BackendClient,
        { provide: APP_GUARD, useClass: RateLimitGuard },
        { provide: APP_GUARD, useClass: SessionGuard },
        { provide: APP_FILTER, useClass: ProblemFilter },
      ],
    };
  }
}
