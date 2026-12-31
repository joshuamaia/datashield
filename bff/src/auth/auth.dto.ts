import { IsIn, IsOptional, Matches, MaxLength } from 'class-validator';

export class LoginQuery {
  /** Path inside the application; anything that could leave it is refused. */
  @IsOptional() @MaxLength(200) @Matches(/^\/(?![/\\])[A-Za-z0-9\-/]*$/)
  returnTo?: string;

  @IsOptional() @IsIn(['pt-BR', 'en'])
  lang?: string;
}

export class MeResponse {
  username: string;
  name: string;
  roles: string[];
  csrfToken: string;
}
