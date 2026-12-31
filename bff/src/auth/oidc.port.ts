export interface LoginAttempt { state: string; nonce: string; codeVerifier: string }
export interface TokenSet { accessToken: string; refreshToken?: string; expiresAt: number }
export interface Identity { id: string; username: string; name: string; roles: string[] }

/** What the BFF needs from the identity provider. */
export abstract class OidcPort {
  abstract begin(redirectUri: string, language?: string): Promise<{ url: string; attempt: LoginAttempt }>;
  abstract complete(callback: URL, attempt: LoginAttempt): Promise<{ tokens: TokenSet; identity: Identity }>;
  /** `identity` is absent when the provider does not send a new ID token. */
  abstract refresh(refreshToken: string): Promise<{ tokens: TokenSet; identity?: Identity }>;
  abstract endSession(refreshToken: string): Promise<void>;
}
