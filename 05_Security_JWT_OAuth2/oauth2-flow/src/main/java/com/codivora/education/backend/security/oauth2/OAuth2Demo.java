package com.codivora.education.backend.security.oauth2;

public final class OAuth2Demo {
  private static final String SECRET = "auth-server-hmac-secret-for-access-tokens";
  private static final String CLIENT_ID = "codivora-spa";
  private static final String REDIRECT_URI = "https://app.codivora/callback";

  private OAuth2Demo() {}

  public static void main(String[] args) {
    happyPath();
    pkceInterception();
    stateCsrf();
    oneTimeCode();
  }

  private static void happyPath() {
    System.out.println(
        "=== A. Authorization-code + PKCE: front channel carries a code, back channel gets the token ===");
    AuthorizationServer authServer = new AuthorizationServer(SECRET);
    authServer.registerClient(CLIENT_ID, REDIRECT_URI);
    OAuthClient client = new OAuthClient(authServer, CLIENT_ID, REDIRECT_URI);
    TokenResponse tokens = client.login("alice", "read:orders");
    System.out.println("  issued access_token = " + tokens.accessToken());
    ResourceServer resourceServer = new ResourceServer(SECRET);
    Response response = resourceServer.getOrders(tokens.accessToken(), 0);
    System.out.println(
        "  resource server GET /orders -> " + response.status() + " " + response.body());
  }

  private static void pkceInterception() {
    System.out.println(
        "\n=== B. PKCE stops a stolen code: only the flow-starter's verifier redeems it ===");
    AuthorizationServer authServer = new AuthorizationServer(SECRET);
    authServer.registerClient(CLIENT_ID, REDIRECT_URI);
    String victimVerifier = Pkce.newVerifier();
    Redirect redirect =
        authServer.authorize(
            CLIENT_ID,
            REDIRECT_URI,
            "read:orders",
            "state-1",
            Pkce.challenge(victimVerifier),
            "alice");
    System.out.println(
        "  attacker intercepts the browser code "
            + redirect.code()
            + " but has a different verifier");
    try {
      authServer.token(CLIENT_ID, redirect.code(), Pkce.newVerifier(), REDIRECT_URI);
    } catch (OAuthException rejected) {
      System.out.println(
          "  POST /token with attacker verifier -> REJECTED: " + rejected.getMessage());
    }
  }

  private static void stateCsrf() {
    System.out.println(
        "\n=== C. state parameter blocks login CSRF (request<->response binding) ===");
    String expected = "state-legit";
    Redirect forged = new Redirect("code-x", "state-attacker");
    boolean matches = expected.equals(forged.state());
    System.out.println(
        "  client expected state="
            + expected
            + ", redirect carried state="
            + forged.state()
            + " -> "
            + (matches ? "accept" : "REJECT (forged/mismatched state, login CSRF blocked)"));
  }

  private static void oneTimeCode() {
    System.out.println("\n=== D. Authorization codes are one-time (replay is rejected) ===");
    AuthorizationServer authServer = new AuthorizationServer(SECRET);
    authServer.registerClient(CLIENT_ID, REDIRECT_URI);
    String verifier = Pkce.newVerifier();
    Redirect redirect =
        authServer.authorize(
            CLIENT_ID, REDIRECT_URI, "read:orders", "state-2", Pkce.challenge(verifier), "alice");
    authServer.token(CLIENT_ID, redirect.code(), verifier, REDIRECT_URI);
    System.out.println("  first redemption of " + redirect.code() + " -> OK");
    try {
      authServer.token(CLIENT_ID, redirect.code(), verifier, REDIRECT_URI);
    } catch (OAuthException rejected) {
      System.out.println(
          "  second redemption of " + redirect.code() + " -> REJECTED: " + rejected.getMessage());
    }
  }
}
