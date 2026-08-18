package br.com.desafio.multitenant.auth.application;

import br.com.desafio.multitenant.auth.domain.AppUser;
import br.com.desafio.multitenant.auth.domain.UserRole;
import br.com.desafio.multitenant.auth.infrastructure.AppUserRepository;
import br.com.desafio.multitenant.auth.infrastructure.JwtTokenService;
import br.com.desafio.multitenant.tenant.application.TenantQueryService;
import br.com.desafio.multitenant.tenant.application.TenantSummary;
import br.com.desafio.multitenant.tenant.domain.Tenant;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

@Service
public class AuthenticationService {

    private static final String DUMMY_PASSWORD_HASH =
            "$2y$12$evWZgVQLsWYhRlc3zY2M7.j6hpjfHI4jAo42mbLW8T0narBdJD0Ym";
    private static final Comparator<Tenant> TENANT_ORDER = Comparator
            .comparing(Tenant::getNome, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(Tenant::getId);

    private final AppUserRepository appUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;
    private final TenantQueryService tenantQueryService;

    public AuthenticationService(
            AppUserRepository appUserRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenService jwtTokenService,
            TenantQueryService tenantQueryService) {
        this.appUserRepository = appUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
        this.tenantQueryService = tenantQueryService;
    }

    @Transactional(readOnly = true)
    public AuthenticationResult authenticate(String username, String password) {
        String normalizedUsername = normalizeUsername(username);
        Optional<AppUser> candidate = appUserRepository
                .findByUsernameIgnoreCaseAndAtivoTrue(normalizedUsername);
        AppUser user = candidate.orElse(null);

        String passwordHash = user == null ? null : user.getPasswordHash();
        boolean usableHash = passwordHash != null && !passwordHash.isBlank();
        boolean passwordMatches = matchesSafely(
                password, usableHash ? passwordHash : DUMMY_PASSWORD_HASH);

        if (user == null || !usableHash || !passwordMatches) {
            throw new InvalidCredentialsException();
        }

        AuthenticatedUser authenticatedUser = toAuthenticatedUserAtLogin(user);
        if (authenticatedUser.roles().isEmpty()) {
            throw new InvalidCredentialsException();
        }
        String accessToken = jwtTokenService.issue(authenticatedUser);
        return new AuthenticationResult(
                accessToken,
                AuthenticationResult.BEARER_TOKEN_TYPE,
                jwtTokenService.expirationSeconds(),
                authenticatedUser);
    }

    @Transactional(readOnly = true)
    public AuthenticatedUser getCurrentUser(Jwt jwt) {
        Long userId = extractUserId(jwt);
        AppUser user = appUserRepository.findById(userId)
                .orElseThrow(InvalidCredentialsException::new);

        return new AuthenticatedUser(
                userId,
                user.getNome(),
                extractUsername(jwt),
                extractRoles(jwt),
                tenantQueryService.findAuthorizedActiveTenants(jwt));
    }

    private String normalizeUsername(String username) {
        if (username == null) {
            return "";
        }
        return username.trim().toLowerCase(Locale.ROOT);
    }

    private boolean matchesSafely(String rawPassword, String encodedPassword) {
        try {
            return rawPassword != null && passwordEncoder.matches(rawPassword, encodedPassword);
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private AuthenticatedUser toAuthenticatedUserAtLogin(AppUser user) {
        List<UserRole> roles = user.getRoles().stream()
                .sorted(Comparator.comparing(Enum::name))
                .toList();

        List<TenantSummary> tenants = user.getTenants().stream()
                .filter(Tenant::isAtivo)
                .sorted(TENANT_ORDER)
                .map(tenant -> new TenantSummary(tenant.getId(), tenant.getNome()))
                .toList();

        return new AuthenticatedUser(
                user.getId(), user.getNome(), user.getUsername(), roles, tenants);
    }

    private String extractUsername(Jwt jwt) {
        String username = jwt.getClaimAsString("username");
        if (username == null || username.isBlank()) {
            throw new InvalidCredentialsException();
        }
        return username;
    }

    private List<UserRole> extractRoles(Jwt jwt) {
        Set<String> tokenRoles = claimValues(jwt, "roles");
        return List.of(UserRole.values()).stream()
                .filter(role -> tokenRoles.contains(role.name()))
                .sorted(Comparator.comparing(Enum::name))
                .toList();
    }

    private Long extractUserId(Jwt jwt) {
        if (jwt == null) {
            throw new InvalidCredentialsException();
        }

        Object claim = jwt.getClaim("userId");
        if (claim instanceof Number number) {
            return number.longValue();
        }
        if (claim instanceof String value) {
            try {
                return Long.valueOf(value);
            } catch (NumberFormatException exception) {
                throw new InvalidCredentialsException();
            }
        }
        throw new InvalidCredentialsException();
    }

    private Set<String> claimValues(Jwt jwt, String claimName) {
        Object claim = jwt.getClaim(claimName);
        if (!(claim instanceof Collection<?> values)) {
            return Set.of();
        }

        Set<String> result = new HashSet<>();
        for (Object value : values) {
            if (value instanceof String text && !text.isBlank()) {
                result.add(text);
            }
        }
        return Set.copyOf(result);
    }
}
