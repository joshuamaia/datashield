import { Body, Controller, Get, HttpCode, Param, ParseEnumPipe, ParseUUIDPipe, Post, Put, Query, Req, Res } from '@nestjs/common';
import { ApiOperation, ApiProduces, ApiTags } from '@nestjs/swagger';
import type { Request, Response } from 'express';
import { ANALYSTS, Roles } from '../auth/roles.js';
import { BackendClient } from '../backend/backend.client.js';
import { SlugPipe } from '../common/slug.pipe.js';
import { DATA_TYPES } from './contracts.js';
import * as dto from './requests.dto.js';

const DataTypePipe = new ParseEnumPipe(Object.fromEntries(DATA_TYPES.map((type) => [type, type])));

@ApiTags('Classification') @Controller('api/v1/classifications')
export class ClassificationController {
  constructor(private readonly api: BackendClient) {}

  @Post() @HttpCode(200) classify(@Req() req: Request, @Body() body: dto.ClassifyRequest) { return this.api.forward(req, { body }); }
  @Get('matrix') matrix(@Req() req: Request) { return this.api.forward(req); }
  @Roles(...ANALYSTS) @Put('matrix/:type') update(@Req() req: Request, @Param('type', DataTypePipe) _type: string, @Body() body: dto.MatrixRuleRequest) { return this.api.forward(req, { body }); }
}

@ApiTags('Policies') @Controller('api/v1/policies')
export class PolicyController {
  constructor(private readonly api: BackendClient) {}

  @Get() list(@Req() req: Request, @Query() query: dto.PolicyQuery) { return this.api.forward(req, { query }); }
  @Get('conflicts') conflicts(@Req() req: Request) { return this.api.forward(req); }
  @Get('export') export(@Req() req: Request) { return this.api.forward(req); }
  @Roles(...ANALYSTS) @Post('import') import(@Req() req: Request, @Body() body: dto.PolicyImportRequest) { return this.api.forward(req, { body }); }
  @Roles(...ANALYSTS) @Post() create(@Req() req: Request, @Body() body: dto.PolicyRequest) { return this.api.forward(req, { body }); }
  @Get(':id') get(@Req() req: Request, @Param('id', ParseUUIDPipe) _id: string) { return this.api.forward(req); }
  @Roles(...ANALYSTS) @Put(':id') update(@Req() req: Request, @Param('id', ParseUUIDPipe) _id: string, @Body() body: dto.PolicyRequest) { return this.api.forward(req, { body }); }
  @Get(':id/versions') versions(@Req() req: Request, @Param('id', ParseUUIDPipe) _id: string) { return this.api.forward(req); }
  @Roles(...ANALYSTS) @Post(':id/activate') @HttpCode(200) activate(@Req() req: Request, @Param('id', ParseUUIDPipe) _id: string) { return this.api.forward(req); }
  @Roles(...ANALYSTS) @Post(':id/deactivate') @HttpCode(200) deactivate(@Req() req: Request, @Param('id', ParseUUIDPipe) _id: string) { return this.api.forward(req); }
  @Roles(...ANALYSTS) @Post(':id/duplicate') duplicate(@Req() req: Request, @Param('id', ParseUUIDPipe) _id: string) { return this.api.forward(req); }
  @Roles(...ANALYSTS) @Post(':id/simulate') @HttpCode(200)
  simulate(@Req() req: Request, @Param('id', ParseUUIDPipe) _id: string, @Body() body: dto.SimulationRequest) { return this.api.forward(req, { body }); }
}

@ApiTags('Risk') @Controller('api/v1/risks')
export class RiskController {
  constructor(private readonly api: BackendClient) {}

  @Get() history(@Req() req: Request, @Query() query: dto.PageQuery) { return this.api.forward(req, { query }); }
  @Get('model') model(@Req() req: Request) { return this.api.forward(req); }
  @Roles(...ANALYSTS) @Post('assess') assess(@Req() req: Request, @Body() body: dto.RiskRequest) { return this.api.forward(req, { body }); }
}

@ApiTags('Compliance') @Controller('api/v1/compliance')
export class ComplianceController {
  constructor(private readonly api: BackendClient) {}

  @Get('controls') controls(@Req() req: Request) { return this.api.forward(req); }
  @Roles(...ANALYSTS) @Put('controls/:code') update(@Req() req: Request, @Param('code', SlugPipe) _code: string, @Body() body: dto.ControlRequest) { return this.api.forward(req, { body }); }
  @Get('assessments') history(@Req() req: Request, @Query() query: dto.PageQuery) { return this.api.forward(req, { query }); }
  @Roles(...ANALYSTS) @Post('assessments') assess(@Req() req: Request) { return this.api.forward(req); }
  @Get('assessments/:id') get(@Req() req: Request, @Param('id', ParseUUIDPipe) _id: string) { return this.api.forward(req); }
}

@ApiTags('Audit') @Roles('ADMIN', 'AUDITOR') @Controller('api/v1/audit')
export class AuditController {
  constructor(private readonly api: BackendClient) {}

  @Get() search(@Req() req: Request, @Query() query: dto.AuditQuery) { return this.api.forward(req, { query }); }
  @ApiOperation({ summary: 'Recalculates the hash chain of the audit trail' })
  @Get('verification') verify(@Req() req: Request) { return this.api.forward(req); }
  @ApiProduces('application/octet-stream')
  @Get('export') export(@Req() req: Request, @Res() res: Response, @Query() query: dto.AuditExportQuery) { return this.api.stream(req, res, { query }); }
}

@ApiTags('Reports') @Roles('ADMIN', 'AUDITOR', 'SECURITY_ANALYST') @Controller('api/v1/reports')
export class ReportController {
  constructor(private readonly api: BackendClient) {}

  @Get() list(@Req() req: Request, @Query() query: dto.PageQuery) { return this.api.forward(req, { query }); }
  @Post() create(@Req() req: Request, @Body() body: dto.ReportRequest) { return this.api.forward(req, { body }); }
  @ApiProduces('application/octet-stream')
  @Get(':id/download') download(@Req() req: Request, @Res() res: Response, @Param('id', ParseUUIDPipe) _id: string) { return this.api.stream(req, res); }
}

@ApiTags('Dashboard, playground and preferences') @Controller('api/v1')
export class WorkspaceController {
  constructor(private readonly api: BackendClient) {}

  @Get('dashboard') dashboard(@Req() req: Request, @Query() query: dto.DashboardQuery) { return this.api.forward(req, { query }); }
  @Get('scenarios') scenarios(@Req() req: Request) { return this.api.forward(req); }
  @Get('scenarios/:id') scenario(@Req() req: Request, @Param('id', SlugPipe) _id: string) { return this.api.forward(req); }
  @Post('scenarios/:id/evaluate') @HttpCode(200) evaluate(@Req() req: Request, @Param('id', SlugPipe) _id: string, @Body() body: dto.EvaluateRequest) { return this.api.forward(req, { body }); }
  @Get('samples') samples(@Req() req: Request) { return this.api.forward(req); }
  @ApiProduces('application/octet-stream')
  @Get('samples/:name') sample(@Req() req: Request, @Res() res: Response, @Param('name', SlugPipe) _name: string) { return this.api.stream(req, res); }
  @Get('preferences') preferences(@Req() req: Request) { return this.api.forward(req); }
  @Put('preferences') save(@Req() req: Request, @Body() body: dto.PreferencesRequest) { return this.api.forward(req, { body }); }
}
