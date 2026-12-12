package com.codivora.education.backend.security.oauth2;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

final class AuthorizationServer {
  private record Pending(
      String clientId,
      String redirectUri,
      String scope,
      String user,
      String codeChallenge,
      boolean used) {}

  private final String secret;
  private final Map<String, String> clients = new HashMap<>();
  private final Map<String, Pending> codes = new HashMap<>();
  private int counter;

  AuthorizationServer(String secret) {
    this.secret = secret;
  }

  void registerClient(String clientId, String redirectUri) {
    clients.put(clientId, redirectUri);
  }

  Redirect authorize(
      String clientId,
      String redirectUri,
      String scope,
      String state,
      String codeChallenge,
      String user) {
    if (!Objects.equals(clients.get(clientId), redirectUri)) {
      throw new OAuthException("unknown client_id or redirect_uri mismatch");
    }
    String code = "code-" + (++counter);
    codes.put(code, new Pending(clientId, redirectUri, scope, user, codeChallenge, false));
    return new Redirect(code, state);
  }

  TokenResponse token(String clientId, String code, String codeVerifier, String redirectUri) {
    Pending pending = codes.get(code);
    if (pending == null || pending.used()) {
      throw new OAuthException("invalid or already-redeemed code (codes are one-time)");
    }
    if (!pending.clientId().equals(clientId) || !pending.redirectUri().equals(redirectUri)) {
      throw new OAuthException("client_id or redirect_uri mismatch");
    }
    if (!Pkce.challenge(codeVerifier).equals(pending.codeChallenge())) {
      throw new OAuthException("PKCE verifier does not match the stored code_challenge");
    }
    codes.put(
        code,
        new Pending(
            pending.clientId(),
            pending.redirectUri(),
            pending.scope(),
            pending.user(),
            pending.codeChallenge(),
            true));
    return new TokenResponse(
        issueAccessToken(pending.user(), pending.scope()), "refresh-" + counter);
  }

  private String issueAccessToken(String user, String scope) {
    String payload = "sub=" + user + ";scope=" + scope + ";exp=900";
    String encoded =
        Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(payload.getBytes(StandardCharsets.UTF_8));
    return encoded + "." + Hmac.sign(secret, encoded);
  }
}
