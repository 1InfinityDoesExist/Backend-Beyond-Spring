# OAuth2 authorization-code + PKCE flow — core mechanism demo

A runnable `main()` that models the OAuth2 **authorization-code flow with PKCE** across three actors —
a public client, an authorization server, and a resource server — and shows the security gates:
PKCE, the `state` nonce, and one-time codes. It mirrors the PDF's step-by-step flow.

## What each class does

- **`Pkce`** — `newVerifier()` (a random secret) and `challenge(verifier)` = base64url(SHA-256(verifier)).
  The client keeps the verifier and sends only the challenge up front.
- **`AuthorizationServer`** — `registerClient`, then `authorize(...)` (validates the client/redirect,
  stores the `code_challenge`, and hands back a one-time `code` plus the echoed `state`) and
  `token(...)` (looks up the code, enforces it is unused, **re-hashes the verifier and compares it to
  the stored challenge**, then issues an HMAC-signed access token). Rejections throw `OAuthException`.
- **`OAuthClient`** — orchestrates the flow: generate verifier/challenge/state, call `/authorize`,
  verify the returned `state` (login-CSRF check), then exchange the code + verifier on the back channel.
- **`ResourceServer`** — verifies the access token's HMAC signature, checks `exp` and the `read:orders`
  scope, and returns the protected data (401/403 otherwise).
- **`OAuth2Demo`** — four scenarios.

## What the demo prints

1. **Happy path** — the two-channel flow: the browser (front channel) carries only the one-time code;
   the real token is minted on the back channel; the resource server then serves `/orders`.
2. **PKCE interception** — an attacker who steals the browser code but lacks the original verifier is
   rejected at `/token` (the verifier doesn't match the stored challenge).
3. **state CSRF** — a redirect whose `state` doesn't match the one the client generated is rejected.
4. **One-time code** — redeeming the same authorization code twice is rejected on the second attempt.

## Run it

```bash
mvn -q -o compile          # or: mvn -q compile   (first run, online)
java -cp oauth2-flow/target/classes \
  com.codivora.education.backend.security.oauth2.OAuth2Demo
```

## Trade-offs & edge cases (from the PDF)

- **Two channels** — the front channel (browser redirects) carries only the disposable code; real
  tokens travel on the back channel over HTTPS.
- **PKCE welds redemption to the flow-starter** — essential for public clients (SPA/mobile) that can't
  keep a client secret; OAuth 2.1 makes it mandatory for all clients and kills the implicit grant.
- **`state` binds request to response** (login CSRF); **codes are one-time** so an intercepted code
  can't be replayed.
- The access token here is HMAC-signed and verified offline by the resource server (stateless) — the
  same JWT verification the `jwt/` module demonstrates in full.
