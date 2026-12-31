import { Inject, Injectable } from '@nestjs/common';
import * as oidc from 'openid-client';
import { CONFIG, type AppConfig } from '../config.js';
import { Identity, LoginAttempt, OidcPort, TokenSet } from './oidc.port.js';
import { knownRoles } from './roles.js';

const TIMEOUT_SECONDS = 10;

@Injectable()
export class OpenidClientAdapter extends OidcPort {
  private configuration?: Promise<oidc.Configuration>;

  constructor(@Inject(CONFIG) private readonly config: AppConfig) { super(); }

  async begin(redirectUri: string, language?: string) {
    const attempt: LoginAttempt = { state: oidc.randomState(), nonce: oidc.randomNonce(), codeVerifier: oidc.randomPKCECodeVerifier() };
    const url = oidc.buildAuthorizationUrl(await this.client(), {
      redirect_uri: redirectUri,
      scope: 'openid profile',
      state: attempt.state,
      nonce: attempt.nonce,
      code_challenge: await oidc.calculatePKCECodeChallenge(attempt.codeVerifier),
      code_challenge_method: 'S256',
      ...(language ? { ui_locales: language } : {}),
    });
    return { url: url.href, attempt };
  }

  async complete(callback: URL, attempt: LoginAttempt) {
    const response = await oidc.authorizationCodeGrant(await this.client(), callback, {
      expectedState: attempt.state, expectedNonce: attempt.nonce, pkceCodeVerifier: attempt.codeVerifier, idTokenExpected: true,
    });
    return { tokens: tokens(response), identity: identity(response.claims()!) };
  }

  async refresh(refreshToken: string) {
    const response = await oidc.refreshTokenGrant(await this.client(), refreshToken);
    const claims = response.claims();
    return { tokens: { refreshToken, ...tokens(response) }, identity: claims && identity(claims) };
  }

  /** Back-channel logout, so no token travels in an address of the browser. */
  async endSession(refreshToken: string): Promise<void> {
    const endpoint = (await this.client()).serverMetadata().end_session_endpoint;
    if (!endpoint) return;
    // The advertised address is the one of the browser; the server reaches the provider through the discovery host.
    const url = new URL(endpoint);
    const internal = new URL(this.config.oidc.discoveryUrl);
    url.protocol = internal.protocol;
    url.host = internal.host;
    await fetch(url, {
      method: 'POST',
      body: new URLSearchParams({ client_id: this.config.oidc.clientId, client_secret: this.config.oidc.clientSecret, refresh_token: refreshToken }),
      signal: AbortSignal.timeout(TIMEOUT_SECONDS * 1000),
    });
  }

  private client(): Promise<oidc.Configuration> {
    this.configuration ??= this.discover().catch((error: unknown) => {
      this.configuration = undefined; // the provider may still be starting
      throw error;
    });
    return this.configuration;
  }

  /** Inside Docker the provider is reached by an internal name while the issuer is the public one, so it is compared explicitly. */
  private async discover(): Promise<oidc.Configuration> {
    const { issuer, discoveryUrl, clientId, clientSecret } = this.config.oidc;
    const response = await fetch(discoveryUrl, { signal: AbortSignal.timeout(TIMEOUT_SECONDS * 1000) });
    if (!response.ok) throw new Error('Discovery failed');
    const metadata = (await response.json()) as oidc.ServerMetadata;
    if (metadata.issuer !== issuer) throw new Error('Unexpected issuer');
    const configuration = new oidc.Configuration(metadata, clientId, clientSecret);
    configuration.timeout = TIMEOUT_SECONDS;
    oidc.enableNonRepudiationChecks(configuration); // verifies the signature of the ID token
    if (discoveryUrl.startsWith('http:')) oidc.allowInsecureRequests(configuration);
    return configuration;
  }
}

function tokens(response: oidc.TokenEndpointResponse & oidc.TokenEndpointResponseHelpers): TokenSet {
  return {
    accessToken: response.access_token,
    ...(response.refresh_token ? { refreshToken: response.refresh_token } : {}),
    expiresAt: Date.now() + (response.expiresIn() ?? 60) * 1000,
  };
}

function identity(claims: oidc.IDToken): Identity {
  const username = typeof claims.preferred_username === 'string' ? claims.preferred_username : claims.sub;
  const access = claims.realm_access as { roles?: unknown } | undefined;
  return { id: claims.sub, username, name: typeof claims.name === 'string' ? claims.name : username, roles: knownRoles(access?.roles) };
}
