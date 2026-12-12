# Security: JWT & OAuth2 — Spring Boot examples

Runnable demos of the two core mechanisms behind "Security: JWT & OAuth2".

- **`jwt/`** — a plain-Java `main()` using real `javax.crypto` HMAC-SHA256 to sign and verify HS256
  JWTs (`header.payload.signature`): stateless verification, base64url-is-not-encryption, tamper
  detection, expiry rejection, `alg:none`/wrong-key/wrong-audience rejection.
- **`oauth2-flow/`** — a plain-Java `main()` modelling the OAuth2 authorization-code + PKCE flow across
  a client, authorization server, and resource server, with PKCE, `state`, and one-time-code
  protections, ending in an access token verified offline by the resource server.

## Build & run

```bash
mvn -q -o compile
java -cp jwt/target/classes \
  com.codivora.education.backend.security.jwt.JwtDemo
java -cp oauth2-flow/target/classes \
  com.codivora.education.backend.security.oauth2.OAuth2Demo
```

Aggregator POM: `packaging=pom`, parent `spring-boot-starter-parent:3.5.16`, Java 21, groupId
`com.codivora.education`.
