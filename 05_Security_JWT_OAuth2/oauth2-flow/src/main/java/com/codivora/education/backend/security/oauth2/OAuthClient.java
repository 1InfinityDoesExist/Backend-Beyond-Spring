package com.codivora.education.backend.security.oauth2;

import java.security.SecureRandom;

final class OAuthClient {
  private final AuthorizationServer authServer;
  private final String clientId;
  private final String redirectUri;

  OAuthClient(AuthorizationServer authServer, String clientId, String redirectUri) {
    this.authServer = authServer;
    this.clientId = clientId;
    this.redirectUri = redirectUri;
  }

  TokenResponse login(String user, String scope) {
    String verifier = Pkce.newVerifier();
    String challenge = Pkce.challenge(verifier);
    String state = "state-" + Integer.toHexString(new SecureRandom().nextInt() & 0xffff);
    System.out.println(
        "  [front channel] -> /authorize with client_id, redirect_uri, scope, state, code_challenge");
    Redirect redirect = authServer.authorize(clientId, redirectUri, scope, state, challenge, user);
    if (!redirect.state().equals(state)) {
      throw new OAuthException("state mismatch (login CSRF) - aborting");
    }
    System.out.println(
        "  [front channel] <- redirect carries only a one-time code + state (state verified)");
    System.out.println(
        "  [back channel]  -> POST /token with code + code_verifier over HTTPS (real tokens never touch the browser)");
    return authServer.token(clientId, redirect.code(), verifier, redirectUri);
  }
}
