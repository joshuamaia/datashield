import { Body, Controller, Delete, Get, HttpCode, Param, ParseUUIDPipe, Post, Query, Req } from '@nestjs/common';
import { ApiBody, ApiConsumes, ApiOperation, ApiTags } from '@nestjs/swagger';
import type { Request } from 'express';
import { BackendClient } from '../backend/backend.client.js';
import { Heavy } from '../common/heavy.js';
import * as dto from './requests.dto.js';

@ApiTags('Protection laboratories') @Controller('api/v1/protection')
export class ProtectionController {
  constructor(private readonly api: BackendClient) {}

  @Post('masking') @HttpCode(200) mask(@Req() req: Request, @Body() body: dto.MaskingRequest) { return this.api.forward(req, { body }); }
  @Post('anonymization') @HttpCode(200) anonymize(@Req() req: Request, @Body() body: dto.TransformRequest) { return this.api.forward(req, { body }); }
  @Post('pseudonymization') @HttpCode(200) pseudonymize(@Req() req: Request, @Body() body: dto.TransformRequest) { return this.api.forward(req, { body }); }
  @ApiOperation({ summary: 'Transforms the columns of a data set and measures k-anonymity before and after' })
  @Post('dataset') @HttpCode(200) dataset(@Req() req: Request, @Body() body: dto.DatasetRequest) { return this.api.forward(req, { body }); }
}

@ApiTags('Cryptography and hashing laboratories') @Controller('api/v1/crypto')
export class CryptoController {
  constructor(private readonly api: BackendClient) {}

  @Get('keys') keys(@Req() req: Request) { return this.api.forward(req); }
  @Heavy() @Post('keys') generate(@Req() req: Request, @Body() body: dto.KeyRequest) { return this.api.forward(req, { body }); }
  @Delete('keys/:id') @HttpCode(204) discard(@Req() req: Request, @Param('id', ParseUUIDPipe) _id: string) { return this.api.forward(req); }
  @Post('encrypt') @HttpCode(200) encrypt(@Req() req: Request, @Body() body: dto.CipherRequest) { return this.api.forward(req, { body }); }
  @Post('decrypt') @HttpCode(200) decrypt(@Req() req: Request, @Body() body: dto.CipherRequest) { return this.api.forward(req, { body }); }
  @Post('base64') @HttpCode(200) base64(@Req() req: Request, @Body() body: dto.EncodingRequest) { return this.api.forward(req, { body }); }
  @Post('hash') @HttpCode(200) hash(@Req() req: Request, @Body() body: dto.HashRequest) { return this.api.forward(req, { body }); }
  @Post('verify') @HttpCode(200) verify(@Req() req: Request, @Body() body: dto.VerifyHashRequest) { return this.api.forward(req, { body }); }
  @ApiConsumes('multipart/form-data') @ApiBody({ schema: { type: 'object', properties: { file: { type: 'string', format: 'binary' } } } })
  @Heavy() @Post('files/hash') @HttpCode(200) fileHash(@Req() req: Request, @Query() query: dto.FileHashQuery) { return this.api.upload(req, query); }
  @Post('avalanche') @HttpCode(200) avalanche(@Req() req: Request, @Body() body: dto.AvalancheRequest) { return this.api.forward(req, { body }); }
  @Heavy() @Post('passwords/hash') @HttpCode(200) hashPassword(@Req() req: Request, @Body() body: dto.PasswordRequest) { return this.api.forward(req, { body }); }
  @Heavy() @Post('passwords/verify') @HttpCode(200) verifyPassword(@Req() req: Request, @Body() body: dto.PasswordVerifyRequest) { return this.api.forward(req, { body }); }
  @Heavy() @Post('benchmark') @HttpCode(200) benchmark(@Req() req: Request, @Body() body: dto.TextRequest) { return this.api.forward(req, { body }); }
  @ApiOperation({ summary: 'MD5 and SHA-1, for demonstration only: both are obsolete', deprecated: true })
  @Post('legacy') @HttpCode(200) legacy(@Req() req: Request, @Body() body: dto.TextRequest) { return this.api.forward(req, { body }); }
  @ApiOperation({ summary: 'Shows that the hash of a CPF can be reversed by trying every number' })
  @Heavy() @Post('low-entropy') @HttpCode(200) lowEntropy(@Req() req: Request, @Body() body: dto.CpfRequest) { return this.api.forward(req, { body }); }
}
