package com.codivora.education.backend.security.jwt;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

final class Jwt {
  private static final String ALG = "HS256";
  private static final Base64.Encoder URL = Base64.getUrlEncoder().withoutPadding();
  private static final Base64.Decoder URL_DECODER = Base64.getUrlDecoder();

  private Jwt() {}

  static String sign(Map<String, Object> claims, String secret) {
    String header = base64(Json.encode(headerFields()));
    String payload = base64(Json.encode(claims));
    String signingInput = header + "." + payload;
    return signingInput + "." + base64(hmac(signingInput, secret));
  }

  static VerificationResult verify(
      String token, String secret, String expectedIssuer, String expectedAudience, long now) {
    String[] parts = token.split("\\.", -1);
    if (parts.length != 3) {
      return VerificationResult.invalid("malformed token (expected 3 parts)");
    }
    Map<String, Object> header = Json.decode(decode(parts[0]));
    if (!ALG.equals(header.get("alg"))) {
      return VerificationResult.invalid(
          "alg not pinned to HS256 (header said " + header.get("alg") + ")");
    }
    String expectedSignature = base64(hmac(parts[0] + "." + parts[1], secret));
    if (!constantTimeEquals(expectedSignature, parts[2])) {
      return VerificationResult.invalid("signature mismatch (payload tampered or wrong key)");
    }
    Map<String, Object> claims = Json.decode(decode(parts[1]));
    long expiry = ((Number) claims.get("exp")).longValue();
    if (now >= expiry) {
      return VerificationResult.invalid("expired (exp=" + expiry + ", now=" + now + ")");
    }
    if (!expectedIssuer.equals(claims.get("iss"))) {
      return VerificationResult.invalid("issuer mismatch (iss=" + claims.get("iss") + ")");
    }
    if (!expectedAudience.equals(claims.get("aud"))) {
      return VerificationResult.invalid("audience mismatch (aud=" + claims.get("aud") + ")");
    }
    return VerificationResult.valid(claims);
  }

  static String readPayload(String token) {
    return decode(token.split("\\.", -1)[1]);
  }

  private static Map<String, Object> headerFields() {
    Map<String, Object> header = new LinkedHashMap<>();
    header.put("alg", ALG);
    header.put("typ", "JWT");
    return header;
  }

  private static byte[] hmac(String data, String secret) {
    try {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
      return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
    } catch (java.security.GeneralSecurityException failure) {
      throw new IllegalStateException(failure);
    }
  }

  private static String base64(String value) {
    return URL.encodeToString(value.getBytes(StandardCharsets.UTF_8));
  }

  private static String base64(byte[] value) {
    return URL.encodeToString(value);
  }

  private static String decode(String value) {
    return new String(URL_DECODER.decode(value), StandardCharsets.UTF_8);
  }

  private static boolean constantTimeEquals(String left, String right) {
    return MessageDigest.isEqual(
        left.getBytes(StandardCharsets.UTF_8), right.getBytes(StandardCharsets.UTF_8));
  }
}
