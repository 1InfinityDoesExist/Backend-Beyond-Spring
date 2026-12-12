# HMAC-signed JWT (HS256) — sign / verify / tamper / expiry demo

A runnable `main()` that builds and checks real `HS256` JWTs with `javax.crypto` (HMAC-SHA256) — the
`header.payload.signature` structure, stateless verification, and the attacks the PDF calls out:
tampering, expiry, `alg:none`, wrong key, wrong audience.

## What each class does

- **`Json`** — a tiny dependency-free encoder/decoder for the flat claim objects (so the module needs
  no JSON library).
- **`Jwt`** — the core:
  - `sign(claims, secret)` — base64url-encodes `{"alg":"HS256","typ":"JWT"}` and the claims, then
    appends `base64url(HMAC-SHA256(header + "." + payload, secret))`.
  - `verify(token, secret, issuer, audience, now)` — runs the full checklist: split into 3 parts,
    **pin the algorithm to HS256 from config (never the header)**, recompute the signature and compare
    it in **constant time** (`MessageDigest.isEqual`), then check `exp`, `iss`, and `aud`. Returns a
    `VerificationResult`.
- **`VerificationResult`** — `valid` flag, a human `reason`, and the decoded claims.
- **`JwtDemo`** — six sections.

## What the demo prints

1. **Sign & verify** — the three base64url parts and a successful verification with decoded claims.
2. **Readable, not secret** — base64url-decoding the payload **without any key** shows the claims in
   the clear (encoding, not encryption — never put secrets/PII inside).
3. **Tamper detection** — flipping `role` to `superadmin` while reusing the old signature fails the
   signature check.
4. **Expiry** — a token whose `exp` is in the past is rejected.
5. **alg:none** — a signatureless `{"alg":"none"}` token is rejected because the verifier pins HS256
   and never trusts the header (the classic library-CVE class).
6. **Wrong key / wrong audience** — verifying with the wrong secret or expecting a different `aud` is
   rejected.

## Run it

```bash
mvn -q -o compile          # or: mvn -q compile   (first run, online)
java -cp jwt/target/classes \
  com.codivora.education.backend.security.jwt.JwtDemo
```

## Trade-offs & edge cases (from the PDF)

- **Signed, not encrypted** — the signature proves integrity + issuer; anyone can read the payload.
- **The verifier decides the algorithm, never the token** — allowlist exactly one alg; reject
  `alg=none` and RS256→HS256 confusion (the header is attacker input).
- **Stateless verification is pure computation** — signature + claim math against a key, no per-request
  DB lookup; the trade is that a signed token is valid until `exp` (no instant revocation).
- **HS256 is symmetric** — every verifier can also forge; microservices move to RS256 (private signs,
  public verifies via JWKS) once a second service verifies tokens.
