package com.codivora.education.backend.security.jwt;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

public final class JwtDemo {
  private static final String SECRET = "a-very-long-random-hmac-secret-key-32-bytes-min";
  private static final String ISSUER = "auth.codivora";
  private static final String AUDIENCE = "orders-api";
  private static final long NOW = 1_000_000L;

  private JwtDemo() {}

  public static void main(String[] args) {
    String token = signAndVerify();
    payloadIsReadable(token);
    tamperDetection(token);
    expiry();
    algorithmPinning();
    wrongKeyAndAudience(token);
  }

  private static String signAndVerify() {
    System.out.println("=== A. Sign (HS256) and verify: header.payload.signature ===");
    String token = Jwt.sign(claims("alice", "admin", NOW + 900), SECRET);
    String[] parts = token.split("\\.");
    System.out.println("  header    = " + parts[0]);
    System.out.println("  payload   = " + parts[1]);
    System.out.println("  signature = " + parts[2]);
    VerificationResult result = Jwt.verify(token, SECRET, ISSUER, AUDIENCE, NOW);
    System.out.println(
        "  verify -> "
            + (result.valid()
                ? "VALID, claims=" + result.claims()
                : "INVALID: " + result.reason()));
    return token;
  }

  private static void payloadIsReadable(String token) {
    System.out.println(
        "\n=== B. Base64url is ENCODING, not encryption (anyone can read the claims) ===");
    String payload = token.split("\\.")[1];
    String decoded = new String(Base64.getUrlDecoder().decode(payload), StandardCharsets.UTF_8);
    System.out.println("  base64url-decoded payload (no key needed) -> " + decoded);
    System.out.println(
        "  never put secrets/PII in a JWT payload; the signature only proves integrity");
  }

  private static void tamperDetection(String token) {
    System.out.println(
        "\n=== C. Tamper detection: change one claim -> signature no longer matches ===");
    String[] parts = token.split("\\.");
    Map<String, Object> claims = Json.decode(Jwt.readPayload(token));
    claims.put("role", "superadmin");
    String forgedPayload =
        Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(Json.encode(claims).getBytes(StandardCharsets.UTF_8));
    String forged = parts[0] + "." + forgedPayload + "." + parts[2];
    VerificationResult result = Jwt.verify(forged, SECRET, ISSUER, AUDIENCE, NOW);
    System.out.println(
        "  attacker sets role=superadmin, reuses old signature -> " + result.reason());
  }

  private static void expiry() {
    System.out.println("\n=== D. Expiry: exp in the past is rejected ===");
    String token = Jwt.sign(claims("alice", "admin", NOW - 10), SECRET);
    VerificationResult result = Jwt.verify(token, SECRET, ISSUER, AUDIENCE, NOW);
    System.out.println(
        "  token with exp=" + (NOW - 10) + " verified at now=" + NOW + " -> " + result.reason());
  }

  private static void algorithmPinning() {
    System.out.println(
        "\n=== E. alg:none attack: verifier pins HS256, never trusts the header ===");
    Map<String, Object> forgedHeader = new LinkedHashMap<>();
    forgedHeader.put("alg", "none");
    forgedHeader.put("typ", "JWT");
    String header =
        Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(Json.encode(forgedHeader).getBytes(StandardCharsets.UTF_8));
    String payload =
        Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(
                Json.encode(claims("attacker", "admin", NOW + 900))
                    .getBytes(StandardCharsets.UTF_8));
    String forged = header + "." + payload + ".";
    VerificationResult result = Jwt.verify(forged, SECRET, ISSUER, AUDIENCE, NOW);
    System.out.println("  {alg:none} signatureless token -> " + result.reason());
  }

  private static void wrongKeyAndAudience(String token) {
    System.out.println("\n=== F. Wrong key and wrong audience are rejected ===");
    System.out.println(
        "  verify with wrong secret -> "
            + Jwt.verify(token, "attacker-secret", ISSUER, AUDIENCE, NOW).reason());
    System.out.println(
        "  verify expecting aud=payments-api -> "
            + Jwt.verify(token, SECRET, ISSUER, "payments-api", NOW).reason());
  }

  private static Map<String, Object> claims(String subject, String role, long expiry) {
    Map<String, Object> claims = new LinkedHashMap<>();
    claims.put("sub", subject);
    claims.put("role", role);
    claims.put("iss", ISSUER);
    claims.put("aud", AUDIENCE);
    claims.put("iat", NOW);
    claims.put("exp", expiry);
    return claims;
  }
}
