package br.com.desafio.multitenant.auth.application;

public record AuthenticationResult(
        String accessToken,
        String tokenType,
        long expiresIn,
        AuthenticatedUser user) {

    public static final String BEARER_TOKEN_TYPE = "Bearer";

    @Override
    public String toString() {
        return "AuthenticationResult[accessToken=[REDACTED], tokenType=" + tokenType
                + ", expiresIn=" + expiresIn + ", user=" + user + "]";
    }
}
