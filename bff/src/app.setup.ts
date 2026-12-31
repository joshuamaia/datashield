import { BadRequestException, ValidationError, ValidationPipe } from '@nestjs/common';
import type { NestExpressApplication } from '@nestjs/platform-express';
import { DocumentBuilder, SwaggerModule } from '@nestjs/swagger';
import helmet from 'helmet';
import { sessionMiddleware } from './auth/session.js';
import { CSRF_HEADER } from './auth/guards.js';
import { correlation } from './common/correlation.js';
import type { AppConfig } from './config.js';

/** Everything around the routes, shared by the server and the tests. */
export function configure(app: NestExpressApplication, config: AppConfig): NestExpressApplication {
  app.set('trust proxy', 1); // the web server in front of the BFF
  app.disable('x-powered-by');
  app.use(correlation);
  app.use(helmet({
    contentSecurityPolicy: config.swagger ? { directives: { styleSrc: ["'self'", "'unsafe-inline'"], upgradeInsecureRequests: null } } : { directives: { defaultSrc: ["'none'"] } },
    strictTransportSecurity: config.publicUrl.startsWith('https:'),
  }));
  app.use(sessionMiddleware(config));
  app.useBodyParser('json', { limit: '2mb' });
  // No CORS headers: the application is served from the same origin.
  app.useGlobalPipes(new ValidationPipe({
    whitelist: true, forbidNonWhitelisted: true, transform: true, forbidUnknownValues: true,
    exceptionFactory: (errors) => new BadRequestException({ fields: flatten(errors) }),
  }));
  app.enableShutdownHooks();
  if (config.swagger) {
    const document = new DocumentBuilder().setTitle('DataShield BFF').setVersion('1.0.0')
      .setDescription(`Contract used by the web application. Sign in at /auth/login and send the CSRF token of /auth/me in ${CSRF_HEADER} on every change.`)
      .addCookieAuth('datashield.sid').build();
    SwaggerModule.setup('docs', app, () => SwaggerModule.createDocument(app, document));
  }
  return app;
}

/** Field and rule only. The rejected value never goes back or to a log. */
function flatten(errors: ValidationError[], parent = ''): { field: string; message: string }[] {
  return errors.flatMap((error) => {
    const field = parent + error.property;
    return [...Object.values(error.constraints ?? {}).map((message) => ({ field, message })), ...flatten(error.children ?? [], `${field}.`)];
  });
}
