package br.com.desafio.multitenant.shared.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.desafio.multitenant.auth.api.AuthController;
import br.com.desafio.multitenant.auth.application.AuthenticatedUser;
import br.com.desafio.multitenant.auth.application.AuthenticationResult;
import br.com.desafio.multitenant.auth.application.AuthenticationService;
import br.com.desafio.multitenant.auth.application.InvalidCredentialsException;
import br.com.desafio.multitenant.auth.domain.UserRole;
import br.com.desafio.multitenant.auth.infrastructure.JwtConfiguration;
import br.com.desafio.multitenant.auth.infrastructure.ProblemAccessDeniedHandler;
import br.com.desafio.multitenant.auth.infrastructure.ProblemAuthenticationEntryPoint;
import br.com.desafio.multitenant.shared.error.GlobalExceptionHandler;
import br.com.desafio.multitenant.shared.error.ProblemDetailsFactory;
import br.com.desafio.multitenant.shared.error.ProblemResponseWriter;
import br.com.desafio.multitenant.shared.web.CorrelationIdFilter;
import br.com.desafio.multitenant.tenant.api.TenantController;
import br.com.desafio.multitenant.tenant.application.TenantQueryService;
import br.com.desafio.multitenant.tenant.application.TenantSummary;
import br.com.desafio.multitenant.tenant.domain.Tenant;
import br.com.desafio.multitenant.tenant.infrastructure.TenantContext;
import br.com.desafio.multitenant.tenant.infrastructure.TenantContextFilter;
import br.com.desafio.multitenant.tenant.infrastructure.TenantContextFilterRegistration;
import br.com.desafio.multitenant.tenant.infrastructure.TenantRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {
        AuthController.class,
        TenantController.class
})
@Import({
        SecurityProbeController.class,
        SecurityConfiguration.class,
        JwtConfiguration.class,
        CorrelationIdFilter.class,
        ProblemDetailsFactory.class,
        ProblemResponseWriter.class,
        GlobalExceptionHandler.class,
        ProblemAuthenticationEntryPoint.class,
        ProblemAccessDeniedHandler.class,
        TenantContextFilter.class,
        TenantContextFilterRegistration.class
})
@ActiveProfiles("test")
class SecurityMvcTest {

    private static final String CORRELATION_ID = "security-mvc-test";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoSpyBean
    private JwtAuthenticationConverter jwtAuthenticationConverter;

    @MockitoBean
    private AuthenticationService authenticationService;

    @MockitoBean
    private TenantQueryService tenantQueryService;

    @MockitoBean
    private TenantRepository tenantRepository;

    @AfterEach
    void clearTenantContext() {
        TenantContext.clear();
    }

    @Test
    void shouldReturnLoginResponseWithoutPasswordHash() throws Exception {
        var user = osvaldo();
        when(authenticationService.authenticate("osvaldo", "Osvaldo@123"))
                .thenReturn(new AuthenticationResult("signed-token", "Bearer", 3600, user));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"osvaldo","password":"Osvaldo@123"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("signed-token"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(3600))
                .andExpect(jsonPath("$.user.roles[0]").value("TENANT_OPERATOR"))
                .andExpect(jsonPath("$.user.tenants.length()").value(2))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist());
    }

    @Test
    void shouldConfigurePasswordEncoderWithBcryptCostTwelve() {
        String hash = passwordEncoder.encode("test-only-password");

        assertThat(hash).matches("^\\$2[aby]\\$12\\$[./A-Za-z0-9]{53}$");
        assertThat(passwordEncoder.matches("test-only-password", hash)).isTrue();
    }

    @Test
    void shouldReturnGenericProblemForInvalidCredentials() throws Exception {
        when(authenticationService.authenticate(any(), any()))
                .thenThrow(new InvalidCredentialsException());

        mockMvc.perform(post("/api/v1/auth/login")
                        .header(CorrelationIdFilter.HEADER_NAME, CORRELATION_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"unknown","password":"wrong"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().string(CorrelationIdFilter.HEADER_NAME, CORRELATION_ID))
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.detail").value("Usuário ou senha inválidos."))
                .andExpect(jsonPath("$.correlationId").value(CORRELATION_ID));
    }

    @Test
    void shouldRejectInvalidLoginPayloadAsProblemDetail() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"","password":""}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.username").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void shouldRejectUnknownLoginProperty() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"osvaldo","password":"Osvaldo@123","tenantId":"unimed-curitiba"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_JSON"));
    }

    @Test
    void shouldRequireJwtForMeAndTenants() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));

        mockMvc.perform(get("/api/v1/tenants"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
    }

    @Test
    void shouldRequireAuthenticationBeforeTenantHeaderForBeneficiaries() throws Exception {
        mockMvc.perform(get("/api/v1/beneficiarios"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
    }

    @Test
    void shouldRejectInvalidAndExpiredTokens() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));

        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredToken()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
    }

    @Test
    void shouldRejectSignedTokenWithMissingOrMalformedRequiredClaims() throws Exception {
        Instant now = Instant.now();
        String missingTenantIds = encode(JwtClaimsSet.builder()
                .subject("osvaldo")
                .claim("userId", 2L)
                .claim("username", "osvaldo")
                .claim("roles", List.of("TENANT_OPERATOR"))
                .issuedAt(now)
                .expiresAt(now.plusSeconds(3600))
                .build());
        String malformedRoles = encode(JwtClaimsSet.builder()
                .subject("osvaldo")
                .claim("userId", 2L)
                .claim("username", "osvaldo")
                .claim("roles", "TENANT_OPERATOR")
                .claim("tenantIds", List.of("unimed-curitiba"))
                .issuedAt(now)
                .expiresAt(now.plusSeconds(3600))
                .build());

        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + missingTenantIds))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));

        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + malformedRoles))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
    }

    @Test
    void shouldRejectEveryMalformedRequiredClaimVariant() throws Exception {
        Instant now = Instant.now();
        List<String> malformedTokens = List.of(
                encode(validClaims(now).subject("outro-usuario").build()),
                encode(validClaims(now).claim("userId", 0L).build()),
                encode(validClaims(now).claim("roles", List.of("UNKNOWN_ROLE")).build()),
                encode(validClaims(now).claim("roles", List.of()).build()),
                encode(validClaims(now).claim("tenantIds", "unimed-curitiba").build()),
                encode(JwtClaimsSet.builder()
                        .subject("osvaldo")
                        .claim("userId", 2L)
                        .claim("username", "osvaldo")
                        .claim("roles", List.of("TENANT_OPERATOR"))
                        .claim("tenantIds", List.of("unimed-curitiba"))
                        .expiresAt(now.plusSeconds(3600))
                        .build()),
                encode(JwtClaimsSet.builder()
                        .subject("osvaldo")
                        .claim("userId", 2L)
                        .claim("username", "osvaldo")
                        .claim("roles", List.of("TENANT_OPERATOR"))
                        .claim("tenantIds", List.of("unimed-curitiba"))
                        .issuedAt(now)
                        .build())
        );

        for (String token : malformedTokens) {
            mockMvc.perform(get("/api/v1/auth/me")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
        }
    }

    @Test
    void shouldAllowConfiguredCorsPreflightWithRequiredHeaders() throws Exception {
        mockMvc.perform(options("/api/v1/beneficiarios")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, HttpMethod.POST.name())
                        .header(
                                HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS,
                                String.join(",",
                                        HttpHeaders.AUTHORIZATION,
                                        HttpHeaders.CONTENT_TYPE,
                                        TenantContextFilter.TENANT_HEADER,
                                        CorrelationIdFilter.HEADER_NAME)))
                .andExpect(status().isOk())
                .andExpect(header().string(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN,
                        "http://localhost:5173"))
                .andExpect(header().string(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS,
                        org.hamcrest.Matchers.containsString(HttpMethod.POST.name())))
                .andExpect(header().string(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS,
                        org.hamcrest.Matchers.containsString(HttpHeaders.AUTHORIZATION)))
                .andExpect(header().string(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS,
                        org.hamcrest.Matchers.containsString(HttpHeaders.CONTENT_TYPE)))
                .andExpect(header().string(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS,
                        org.hamcrest.Matchers.containsString(TenantContextFilter.TENANT_HEADER)))
                .andExpect(header().string(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS,
                        org.hamcrest.Matchers.containsString(CorrelationIdFilter.HEADER_NAME)))
                .andExpect(header().string(
                        HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS,
                        org.hamcrest.Matchers.containsString(CorrelationIdFilter.HEADER_NAME)));
    }

    @Test
    void shouldRejectCorsPreflightFromUnconfiguredOrigin() throws Exception {
        mockMvc.perform(options("/api/v1/beneficiarios")
                        .header(HttpHeaders.ORIGIN, "https://malicious.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, HttpMethod.POST.name()))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    @Test
    void shouldKeepHealthAndSwaggerPublic() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk());
    }

    @Test
    void shouldReturnOsvaldoWithBothTenantsWithoutTenantHeader() throws Exception {
        when(authenticationService.getCurrentUser(any())).thenReturn(osvaldo());

        mockMvc.perform(get("/api/v1/auth/me").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.username").value("osvaldo"))
                .andExpect(jsonPath("$.user.tenants.length()").value(2))
                .andExpect(jsonPath("$.user.tenants[0].id").value("unimed-curitiba"))
                .andExpect(jsonPath("$.user.tenants[1].id").value("unimed-florianopolis"));
    }

    @Test
    void shouldReturnOnlyAuthorizedActiveTenantsWithoutTenantHeader() throws Exception {
        when(tenantQueryService.findAuthorizedActiveTenants(any()))
                .thenReturn(List.of(
                        new TenantSummary("unimed-curitiba", "Unimed Curitiba"),
                        new TenantSummary("unimed-florianopolis", "Unimed Florianópolis")));

        mockMvc.perform(get("/api/v1/tenants").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tenants.length()").value(2))
                .andExpect(jsonPath("$.tenants[0].id").value("unimed-curitiba"))
                .andExpect(jsonPath("$.tenants[1].id").value("unimed-florianopolis"));
    }

    @Test
    void shouldRequireExactlyOneValidTenantHeaderForBeneficiaries() throws Exception {
        var authorizedOperator = jwt()
                .jwt(token -> token.claim("tenantIds", List.of("unimed-curitiba")))
                .authorities(() -> "ROLE_TENANT_OPERATOR");

        mockMvc.perform(get("/api/v1/beneficiarios").with(authorizedOperator))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("TENANT_REQUIRED"));

        mockMvc.perform(get("/api/v1/beneficiarios")
                        .with(authorizedOperator)
                        .header(TenantContextFilter.TENANT_HEADER, ""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TENANT"));

        mockMvc.perform(get("/api/v1/beneficiarios")
                        .with(authorizedOperator)
                        .header(TenantContextFilter.TENANT_HEADER, "Invalid_Tenant"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TENANT"));

        mockMvc.perform(get("/api/v1/beneficiarios")
                        .with(authorizedOperator)
                        .header(TenantContextFilter.TENANT_HEADER,
                                "unimed-curitiba", "unimed-florianopolis"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TENANT"));

        mockMvc.perform(get("/api/v1/beneficiarios")
                        .with(authorizedOperator)
                        .header(TenantContextFilter.TENANT_HEADER,
                                "unimed-curitiba,unimed-florianopolis"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TENANT"));

        mockMvc.perform(get("/api/v1/beneficiarios")
                        .with(authorizedOperator)
                        .header(TenantContextFilter.TENANT_HEADER, " unimed-curitiba "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TENANT"));

        mockMvc.perform(get("/api/v1/beneficiarios")
                        .with(authorizedOperator)
                        .header(TenantContextFilter.TENANT_HEADER, "a".repeat(65)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TENANT"));
    }

    @Test
    void shouldDenyTenantOutsideJwtWithoutRevealingWhetherItExists() throws Exception {
        var operatorWithoutRequestedTenant = jwt()
                .jwt(token -> token.claim("tenantIds", List.of("unimed-florianopolis")))
                .authorities(() -> "ROLE_TENANT_OPERATOR");

        mockMvc.perform(get("/api/v1/beneficiarios")
                        .with(operatorWithoutRequestedTenant)
                        .header(TenantContextFilter.TENANT_HEADER, "unimed-curitiba"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("TENANT_ACCESS_DENIED"))
                .andExpect(jsonPath("$.detail")
                        .value("O usuário não possui acesso ao tenant selecionado."));
    }

    @Test
    void shouldDenyInactiveOrNonexistentTenantWithSameProblem() throws Exception {
        var authorizedOperator = jwt()
                .jwt(token -> token.claim("tenantIds", List.of("unimed-curitiba")))
                .authorities(() -> "ROLE_TENANT_OPERATOR");
        when(tenantRepository.findByIdAndAtivoTrue("unimed-curitiba"))
                .thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/beneficiarios")
                        .with(authorizedOperator)
                        .header(TenantContextFilter.TENANT_HEADER, "unimed-curitiba"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("TENANT_ACCESS_DENIED"));
    }

    @Test
    void shouldReturnSafeProblemWhenTenantLookupFails() throws Exception {
        var authorizedOperator = jwt()
                .jwt(token -> token.claim("tenantIds", List.of("unimed-curitiba")))
                .authorities(() -> "ROLE_TENANT_OPERATOR");
        when(tenantRepository.findByIdAndAtivoTrue("unimed-curitiba"))
                .thenThrow(new DataAccessResourceFailureException(
                        "ORA-01089; SQL select; SECRET_DATABASE_DETAIL"));

        var result = mockMvc.perform(get("/api/v1/beneficiarios")
                        .with(authorizedOperator)
                        .header(TenantContextFilter.TENANT_HEADER, "unimed-curitiba")
                        .header(CorrelationIdFilter.HEADER_NAME, CORRELATION_ID))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().string(
                        CorrelationIdFilter.HEADER_NAME, CORRELATION_ID))
                .andExpect(jsonPath("$.type").value("urn:problem:internal-error"))
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.correlationId").value(CORRELATION_ID))
                .andReturn();

        assertThat(result.getResponse().getContentAsString())
                .doesNotContain("ORA-01089", "select", "SECRET_DATABASE_DETAIL");
        assertThatIllegalStateException()
                .isThrownBy(TenantContext::getRequiredTenantId)
                .withMessageContaining("Nenhum tenant");
    }

    @Test
    void shouldDenyTenantSelectionForUserWithoutTenantClaims() throws Exception {
        var daniela = jwt()
                .jwt(token -> token.claim("tenantIds", List.of()))
                .authorities(() -> "ROLE_GLOBAL_ADMIN");

        mockMvc.perform(get("/api/v1/beneficiarios")
                        .with(daniela)
                        .header(TenantContextFilter.TENANT_HEADER, "unimed-curitiba"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("TENANT_ACCESS_DENIED"));
    }

    @Test
    void shouldUseSingleManagedJwtAuthenticationConverterAndClearTenantContext() throws Exception {
        assertThat(applicationContext.getBeansOfType(JwtAuthenticationConverter.class))
                .containsOnlyKeys("jwtAuthenticationConverter")
                .containsValue(jwtAuthenticationConverter);
        when(tenantRepository.findByIdAndAtivoTrue("unimed-curitiba"))
                .thenReturn(Optional.of(org.mockito.Mockito.mock(Tenant.class)));

        mockMvc.perform(get("/api/v1/beneficiarios")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + validOperatorToken())
                        .header(TenantContextFilter.TENANT_HEADER, "unimed-curitiba"))
                .andExpect(status().isOk())
                .andExpect(content().string("unimed-curitiba"));

        verify(jwtAuthenticationConverter).convert(any(Jwt.class));
        assertThatIllegalStateException()
                .isThrownBy(TenantContext::getRequiredTenantId)
                .withMessageContaining("Nenhum tenant");
    }

    private String validOperatorToken() {
        Instant now = Instant.now();
        return encode(validClaims(now).build());
    }

    private JwtClaimsSet.Builder validClaims(Instant now) {
        return JwtClaimsSet.builder()
                .subject("osvaldo")
                .claim("userId", 2L)
                .claim("username", "osvaldo")
                .claim("roles", List.of("TENANT_OPERATOR"))
                .claim("tenantIds", List.of("unimed-curitiba"))
                .issuedAt(now)
                .expiresAt(now.plusSeconds(3600));
    }

    private String expiredToken() {
        Instant now = Instant.now();
        return encode(JwtClaimsSet.builder()
                .subject("osvaldo")
                .claim("userId", 2L)
                .claim("username", "osvaldo")
                .claim("roles", List.of("TENANT_OPERATOR"))
                .claim("tenantIds", List.of("unimed-curitiba"))
                .issuedAt(now.minusSeconds(7200))
                .expiresAt(now.minusSeconds(3600))
                .build());
    }

    private String encode(JwtClaimsSet claims) {
        var header = JwsHeader.with(MacAlgorithm.HS256).type("JWT").build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    private static AuthenticatedUser osvaldo() {
        return new AuthenticatedUser(
                2L,
                "Osvaldo",
                "osvaldo",
                List.of(UserRole.TENANT_OPERATOR),
                List.of(
                        new TenantSummary("unimed-curitiba", "Unimed Curitiba"),
                        new TenantSummary("unimed-florianopolis", "Unimed Florianópolis")));
    }

}
