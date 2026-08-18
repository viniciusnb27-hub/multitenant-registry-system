package br.com.desafio.multitenant.auth.infrastructure;

import java.util.Collection;
import java.util.Set;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;

final class RequiredJwtClaimsValidator implements OAuth2TokenValidator<Jwt> {

    private static final Set<String> SUPPORTED_ROLES =
            Set.of("GLOBAL_ADMIN", "TENANT_OPERATOR");
    private static final OAuth2Error INVALID_REQUIRED_CLAIMS = new OAuth2Error(
            "invalid_token",
            "O JWT não contém todas as claims obrigatórias nos tipos esperados.",
            null);

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        Object userId = jwt.getClaim("userId");
        Object username = jwt.getClaim("username");
        Object roles = jwt.getClaim("roles");
        Object tenantIds = jwt.getClaim("tenantIds");

        boolean valid = isNonBlank(jwt.getSubject())
                && userId instanceof Number number
                && number.longValue() > 0
                && username instanceof String usernameValue
                && isNonBlank(usernameValue)
                && jwt.getSubject().equals(usernameValue)
                && isStringCollection(roles, true, true)
                && isStringCollection(tenantIds, false, false)
                && jwt.getClaims().containsKey(JwtClaimNames.IAT)
                && jwt.getIssuedAt() != null
                && jwt.getClaims().containsKey(JwtClaimNames.EXP)
                && jwt.getExpiresAt() != null;

        return valid
                ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(INVALID_REQUIRED_CLAIMS);
    }

    private static boolean isStringCollection(
            Object claim,
            boolean requireAtLeastOneValue,
            boolean validateSupportedRoles) {
        if (!(claim instanceof Collection<?> values)
                || requireAtLeastOneValue && values.isEmpty()) {
            return false;
        }

        return values.stream().allMatch(value -> value instanceof String text
                && isNonBlank(text)
                && (!validateSupportedRoles || SUPPORTED_ROLES.contains(text)));
    }

    private static boolean isNonBlank(String value) {
        return value != null && !value.isBlank();
    }
}
