import { Body, Controller, Delete, Get, HttpCode, Param, ParseUUIDPipe, Patch, Post, Put, Query, Req, Res } from '@nestjs/common';
import { ApiBody, type ApiBodyOptions, ApiConsumes, ApiOperation, ApiProduces, ApiTags } from '@nestjs/swagger';
import type { Request, Response } from 'express';
import { ANALYSTS, Roles } from '../auth/roles.js';
import { BackendClient } from '../backend/backend.client.js';
import { Heavy } from '../common/heavy.js';
import * as dto from './requests.dto.js';

const FILE = { schema: { type: 'object', required: ['file'], properties: { file: { type: 'string', format: 'binary' } } } } satisfies ApiBodyOptions;

@ApiTags('Sensitive data scanner') @Roles(...ANALYSTS) @Controller('api/v1')
export class ScanController {
  constructor(private readonly api: BackendClient) {}

  @Get('scans') list(@Req() req: Request, @Query() query: dto.PageQuery) { return this.api.forward(req, { query }); }
  @Heavy() @Post('scans') scan(@Req() req: Request, @Body() body: dto.ScanRequest) { return this.api.forward(req, { body }); }
  @Get('scans/:id') get(@Req() req: Request, @Param('id', ParseUUIDPipe) _id: string) { return this.api.forward(req); }
  @Delete('scans/:id') @HttpCode(204) delete(@Req() req: Request, @Param('id', ParseUUIDPipe) _id: string) { return this.api.forward(req); }
  @Get('scans/:id/findings') findings(@Req() req: Request, @Param('id', ParseUUIDPipe) _id: string, @Query() query: dto.PageQuery) { return this.api.forward(req, { query }); }

  @ApiOperation({ summary: 'Overrides the classification of a finding, with a reason' })
  @Patch('scans/:id/findings/:findingId/classification')
  reclassify(@Req() req: Request, @Param('id', ParseUUIDPipe) _id: string, @Param('findingId', ParseUUIDPipe) _finding: string, @Body() body: dto.ReclassifyRequest) {
    return this.api.forward(req, { body });
  }

  @ApiOperation({ summary: 'Applies the active policies to a text' })
  @Heavy() @Post('protection/text') @HttpCode(200) protect(@Req() req: Request, @Body() body: dto.ProtectTextRequest) { return this.api.forward(req, { body }); }
}

@ApiTags('Custom detection rules') @Roles(...ANALYSTS) @Controller('api/v1/detection-rules')
export class DetectionRuleController {
  constructor(private readonly api: BackendClient) {}

  @Get() list(@Req() req: Request) { return this.api.forward(req); }
  @Post() create(@Req() req: Request, @Body() body: dto.DetectionRuleRequest) { return this.api.forward(req, { body }); }
  @Post('test') @HttpCode(200) test(@Req() req: Request, @Body() body: dto.TestRuleRequest) { return this.api.forward(req, { body }); }
  @Put(':id') update(@Req() req: Request, @Param('id', ParseUUIDPipe) _id: string, @Body() body: dto.DetectionRuleRequest) { return this.api.forward(req, { body }); }
  @Delete(':id') @HttpCode(204) delete(@Req() req: Request, @Param('id', ParseUUIDPipe) _id: string) { return this.api.forward(req); }
}

@ApiTags('File protection') @Roles(...ANALYSTS) @Controller('api/v1')
export class FileController {
  constructor(private readonly api: BackendClient) {}

  @ApiOperation({ summary: 'Sends a CSV, JSON, XML, XLSX or TXT file to be protected in the background' }) @ApiConsumes('multipart/form-data') @ApiBody(FILE)
  @Heavy() @Post('files') @HttpCode(202) upload(@Req() req: Request, @Query() query: dto.UploadQuery) { return this.api.upload(req, query); }

  @Get('jobs') list(@Req() req: Request, @Query() query: dto.PageQuery) { return this.api.forward(req, { query }); }
  @Get('jobs/:id') get(@Req() req: Request, @Param('id', ParseUUIDPipe) _id: string) { return this.api.forward(req); }

  @ApiOperation({ summary: 'Real progress as Server-Sent Events named "progress"' }) @ApiProduces('text/event-stream')
  @Get('jobs/:id/events') events(@Req() req: Request, @Res() res: Response, @Param('id', ParseUUIDPipe) _id: string) { return this.api.stream(req, res, { events: true }); }

  @Post('jobs/:id/cancel') @HttpCode(202) cancel(@Req() req: Request, @Param('id', ParseUUIDPipe) _id: string) { return this.api.forward(req); }
  @Get('jobs/:id/preview') preview(@Req() req: Request, @Param('id', ParseUUIDPipe) _id: string) { return this.api.forward(req); }
  @ApiProduces('application/octet-stream')
  @Get('jobs/:id/download') download(@Req() req: Request, @Res() res: Response, @Param('id', ParseUUIDPipe) _id: string) { return this.api.stream(req, res); }
  @Delete('jobs/:id') @HttpCode(204) delete(@Req() req: Request, @Param('id', ParseUUIDPipe) _id: string) { return this.api.forward(req); }
}
