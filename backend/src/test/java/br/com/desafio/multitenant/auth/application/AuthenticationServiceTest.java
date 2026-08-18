package br.com.desafio.multitenant.auth.application;

import br.com.desafio.multitenant.auth.domain.AppUser;
import br.com.desafio.multitenant.auth.domain.UserRole;
import br.com.desafio.multitenant.auth.infrastructure.AppUserRepository;
import br.com.desafio.multitenant.auth.infrastructure.JwtTokenService;
import br.com.desafio.multitenant.tenant.application.TenantQueryService;
import br.com.desafio.multitenant.tenant.application.TenantSummary;
import br.com.desafio.multitenant.tenant.domain.Tenant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthenticationServiceTest {

    private static final long EXPIRATION_SECONDS = 3600L;

    @Mock
    private AppUserRepository appUserRepository;

    @Mock
    private JwtTokenService jwtTokenService;

    @Mock
    private TenantQueryService tenantQueryService;

    private PasswordEncoder passwordEncoder;
    private AuthenticationService authenticationService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder(4);
        authenticationService = new AuthenticationService(
                appUserRepository, passwordEncoder, jwtTokenService, tenantQueryService);
    }

    @Test
    void authenticatesAdminWithBothRolesAndThreeActiveTenants() {
        AppUser admin = user(
                1L,
                "Administrador",
                "admin",
                "Admin@123",
                Set.of(UserRole.TENANT_OPERATOR, UserRole.GLOBAL_ADMIN),
                tenant("unimed-joinville", "Unimed Joinville", true),
                tenant("unimed-curitiba", "Unimed Curitiba", true),
                tenant("unimed-florianopolis", "Unimed Florianópolis", true),
                tenant("unimed-inativa", "Unimed Inativa", false));
        prepareSuccessfulLogin("admin", admin);

        AuthenticationResult result = authenticationService.authenticate("admin", "Admin@123");

        assertThat(result.accessToken()).isEqualTo("signed.jwt");
        assertThat(result.tokenType()).isEqualTo("Bearer");
        assertThat(result.expiresIn()).isEqualTo(EXPIRATION_SECONDS);
        assertThat(result.user().roles())
                .containsExactly(UserRole.GLOBAL_ADMIN, UserRole.TENANT_OPERATOR);
        assertThat(result.user().tenants())
                .extracting(tenant -> tenant.id())
                .containsExactly(
                        "unimed-curitiba",
                        "unimed-florianopolis",
                        "unimed-joinville");
    }

    @Test
    void authenticatesOsvaldoWithTwoTenants() {
        AppUser osvaldo = user(
                2L,
                "Osvaldo",
                "osvaldo",
                "Osvaldo@123",
                Set.of(UserRole.TENANT_OPERATOR),
                tenant("unimed-florianopolis", "Unimed Florianópolis", true),
                tenant("unimed-curitiba", "Unimed Curitiba", true));
        prepareSuccessfulLogin("osvaldo", osvaldo);

        AuthenticationResult result = authenticationService.authenticate("osvaldo", "Osvaldo@123");

        assertThat(result.user().roles()).containsExactly(UserRole.TENANT_OPERATOR);
        assertThat(result.user().tenants())
                .extracting(tenant -> tenant.id())
                .containsExactly("unimed-curitiba", "unimed-florianopolis");
    }

    @Test
    void authenticatesFabricioWithOneTenant() {
        AppUser fabricio = user(
                3L,
                "Fabricio",
                "fabricio",
                "Fabricio@123",
                Set.of(UserRole.TENANT_OPERATOR),
                tenant("unimed-curitiba", "Unimed Curitiba", true));
        prepareSuccessfulLogin("fabricio", fabricio);

        AuthenticationResult result = authenticationService.authenticate("fabricio", "Fabricio@123");

        assertThat(result.user().roles()).containsExactly(UserRole.TENANT_OPERATOR);
        assertThat(result.user().tenants())
                .extracting(tenant -> tenant.id())
                .containsExactly("unimed-curitiba");
    }

    @Test
    void authenticatesDanielaWithoutTenants() {
        AppUser daniela = user(
                4L,
                "Daniela",
                "daniela",
                "Daniela@123",
                Set.of(UserRole.GLOBAL_ADMIN));
        prepareSuccessfulLogin("daniela", daniela);

        AuthenticationResult result = authenticationService.authenticate("daniela", "Daniela@123");

        assertThat(result.user().roles()).containsExactly(UserRole.GLOBAL_ADMIN);
        assertThat(result.user().tenants()).isEmpty();
    }

    @Test
    void trimsAndNormalizesUsernameCase() {
        AppUser osvaldo = user(
                2L,
                "Osvaldo",
                "osvaldo",
                "Osvaldo@123",
                Set.of(UserRole.TENANT_OPERATOR));
        prepareSuccessfulLogin("osvaldo", osvaldo);

        AuthenticationResult result = authenticationService.authenticate(
                "  OsVaLdO  ", "Osvaldo@123");

        assertThat(result.user().username()).isEqualTo("osvaldo");
        verify(appUserRepository).findByUsernameIgnoreCaseAndAtivoTrue("osvaldo");
    }

    @Test
    void rejectsWrongPasswordWithGenericFailure() {
        AppUser user = user(
                2L,
                "Osvaldo",
                "osvaldo",
                "Osvaldo@123",
                Set.of(UserRole.TENANT_OPERATOR));
        when(appUserRepository.findByUsernameIgnoreCaseAndAtivoTrue("osvaldo"))
                .thenReturn(Optional.of(user));

        assertGenericInvalidCredentials(() ->
                authenticationService.authenticate("osvaldo", "senha-incorreta"));
    }

    @Test
    void rejectsUnknownUserWithSameGenericFailure() {
        when(appUserRepository.findByUsernameIgnoreCaseAndAtivoTrue("inexistente"))
                .thenReturn(Optional.empty());

        assertGenericInvalidCredentials(() ->
                authenticationService.authenticate("inexistente", "qualquer-senha"));
    }

    @Test
    void rejectsInactiveUserBecauseRepositoryOnlyLoadsActiveUsers() {
        when(appUserRepository.findByUsernameIgnoreCaseAndAtivoTrue("inativo"))
                .thenReturn(Optional.empty());

        assertGenericInvalidCredentials(() ->
                authenticationService.authenticate("inativo", "Senha@123"));
        verify(appUserRepository).findByUsernameIgnoreCaseAndAtivoTrue("inativo");
    }

    @Test
    void rejectsUserWithoutPasswordHashWithGenericFailure() {
        AppUser user = mock(AppUser.class);
        when(user.getPasswordHash()).thenReturn(null);
        when(appUserRepository.findByUsernameIgnoreCaseAndAtivoTrue("sem-hash"))
                .thenReturn(Optional.of(user));

        assertGenericInvalidCredentials(() ->
                authenticationService.authenticate("sem-hash", "Senha@123"));
    }

    @Test
    void rejectsActiveUserWithoutRolesBeforeIssuingJwt() {
        AppUser userWithoutRoles = user(
                5L,
                "Usuário sem perfil",
                "sem-role",
                "Senha@123",
                Set.of());
        when(appUserRepository.findByUsernameIgnoreCaseAndAtivoTrue("sem-role"))
                .thenReturn(Optional.of(userWithoutRoles));

        assertGenericInvalidCredentials(() ->
                authenticationService.authenticate("sem-role", "Senha@123"));

        verify(jwtTokenService, never()).issue(any(AuthenticatedUser.class));
    }

    @Test
    void currentUserKeepsTenantSnapshotAfterLinkRemovalAndOmitsInactiveTenant() {
        AppUser storedUser = user(
                2L,
                "Osvaldo Atualizado",
                "username-do-banco",
                "Osvaldo@123",
                Set.of(),
                tenant("unimed-curitiba", "Unimed Curitiba", true),
                tenant("unimed-joinville", "Unimed Joinville", true));
        Jwt jwt = jwt(
                2L,
                "osvaldo-do-jwt",
                List.of("TENANT_OPERATOR"),
                List.of(
                        "unimed-curitiba",
                        "unimed-florianopolis",
                        "unimed-inativa"));
        when(appUserRepository.findById(2L)).thenReturn(Optional.of(storedUser));
        when(tenantQueryService.findAuthorizedActiveTenants(jwt)).thenReturn(List.of(
                new TenantSummary("unimed-curitiba", "Unimed Curitiba"),
                new TenantSummary("unimed-florianopolis", "Unimed Florianópolis")));

        AuthenticatedUser currentUser = authenticationService.getCurrentUser(jwt);

        assertThat(currentUser.id()).isEqualTo(2L);
        assertThat(currentUser.nome()).isEqualTo("Osvaldo Atualizado");
        assertThat(currentUser.username()).isEqualTo("osvaldo-do-jwt");
        assertThat(currentUser.roles()).containsExactly(UserRole.TENANT_OPERATOR);
        assertThat(currentUser.tenants())
                .extracting(tenant -> tenant.id())
                .containsExactly("unimed-curitiba", "unimed-florianopolis")
                .doesNotContain("unimed-joinville", "unimed-inativa");
        verify(tenantQueryService).findAuthorizedActiveTenants(jwt);
    }

    @Test
    void currentUserKeepsJwtRolesWithoutAddingDatabaseRoles() {
        AppUser storedUser = user(
                2L,
                "Nome de Exibição",
                "username-do-banco",
                "Osvaldo@123",
                Set.of(UserRole.GLOBAL_ADMIN));
        Jwt jwt = jwt(
                2L,
                "username-do-jwt",
                List.of("TENANT_OPERATOR"),
                List.of());
        when(appUserRepository.findById(2L)).thenReturn(Optional.of(storedUser));
        when(tenantQueryService.findAuthorizedActiveTenants(jwt)).thenReturn(List.of());

        AuthenticatedUser currentUser = authenticationService.getCurrentUser(jwt);

        assertThat(currentUser.nome()).isEqualTo("Nome de Exibição");
        assertThat(currentUser.username()).isEqualTo("username-do-jwt");
        assertThat(currentUser.roles())
                .containsExactly(UserRole.TENANT_OPERATOR)
                .doesNotContain(UserRole.GLOBAL_ADMIN);
        assertThat(currentUser.tenants()).isEmpty();
    }

    @Test
    void currentUserRejectsMissingDatabaseUser() {
        when(appUserRepository.findById(9L)).thenReturn(Optional.empty());

        assertGenericInvalidCredentials(() -> authenticationService.getCurrentUser(
                jwt(9L, "missing-user", List.of("GLOBAL_ADMIN"), List.of())));
    }

    private void prepareSuccessfulLogin(String username, AppUser user) {
        when(appUserRepository.findByUsernameIgnoreCaseAndAtivoTrue(username))
                .thenReturn(Optional.of(user));
        when(jwtTokenService.issue(any(AuthenticatedUser.class))).thenReturn("signed.jwt");
        when(jwtTokenService.expirationSeconds()).thenReturn(EXPIRATION_SECONDS);
    }

    private AppUser user(
            Long id,
            String nome,
            String username,
            String rawPassword,
            Set<UserRole> roles,
            Tenant... tenants) {
        AppUser user = mock(AppUser.class);
        lenient().when(user.getId()).thenReturn(id);
        lenient().when(user.getNome()).thenReturn(nome);
        lenient().when(user.getUsername()).thenReturn(username);
        lenient().when(user.getPasswordHash()).thenReturn(passwordEncoder.encode(rawPassword));
        lenient().when(user.getRoles()).thenReturn(new LinkedHashSet<>(roles));
        lenient().when(user.getTenants()).thenReturn(new LinkedHashSet<>(List.of(tenants)));
        return user;
    }

    private Tenant tenant(String id, String nome, boolean active) {
        Tenant tenant = mock(Tenant.class);
        lenient().when(tenant.getId()).thenReturn(id);
        lenient().when(tenant.getNome()).thenReturn(nome);
        lenient().when(tenant.isAtivo()).thenReturn(active);
        return tenant;
    }

    private Jwt jwt(
            Long userId,
            String username,
            List<String> roles,
            List<String> tenantIds) {
        Instant now = Instant.now();
        return Jwt.withTokenValue("signed.jwt")
                .header("alg", "HS256")
                .subject(username)
                .claim("userId", userId)
                .claim("username", username)
                .claim("roles", roles)
                .claim("tenantIds", tenantIds)
                .issuedAt(now)
                .expiresAt(now.plusSeconds(EXPIRATION_SECONDS))
                .build();
    }

    private void assertGenericInvalidCredentials(Runnable action) {
        assertThatThrownBy(action::run)
                .isExactlyInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Credenciais inválidas.");
    }
}
