import { NestFactory } from '@nestjs/core';
import type { NestExpressApplication } from '@nestjs/platform-express';
import { AppModule } from './app.module.js';
import { configure } from './app.setup.js';
import { OpenidClientAdapter } from './auth/openid-client.adapter.js';
import { JsonLogger } from './common/json-logger.js';
import { loadConfig } from './config.js';

async function main(): Promise<void> {
  const config = loadConfig();
  const app = await NestFactory.create<NestExpressApplication>(AppModule.register(config, OpenidClientAdapter), { logger: new JsonLogger(), bodyParser: false });
  configure(app, config);
  await app.listen(config.port);
}

void main();
