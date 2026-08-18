package br.com.desafio.multitenant.tenant.infrastructure;

import br.com.desafio.multitenant.shared.error.ProblemResponseWriter;
import br.com.desafio.multitenant.tenant.domain.Tenant;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TenantContextFilterTest {

    @Mock
    private TenantRepository tenantRepository;

    @Mock
    private ProblemResponseWriter problemResponseWriter;

    private TenantContextFilter filter;

    @BeforeEach
    void setUp() {
        filter = new TenantContextFilter(tenantRepository, problemResponseWriter);
    }

    @AfterEach
    void clearContexts() {
        TenantContext.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    void missingHeaderReturnsTenantRequired() throws Exception {
        authenticateWithTenants("unimed-curitiba");
        MockHttpServletRequest request = beneficiaryRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        verifyProblem(
                request,
                response,
                HttpStatus.BAD_REQUEST,
                "urn:problem:tenant-required",
                "TENANT_REQUIRED"
        );
        verify(chain, never()).doFilter(request, response);
        verifyNoInteractions(tenantRepository);
        assertThrows(IllegalStateException.class, TenantContext::getRequiredTenantId);
    }

    @Test
    void blankHeaderReturnsInvalidTenant() throws Exception {
        authenticateWithTenants("unimed-curitiba");
        MockHttpServletRequest request = beneficiaryRequest();
        request.addHeader(TenantContextFilter.TENANT_HEADER, "   ");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, mock(FilterChain.class));

        verifyProblem(
                request,
                response,
                HttpStatus.BAD_REQUEST,
                "urn:problem:invalid-tenant",
                "INVALID_TENANT"
        );
        verifyNoInteractions(tenantRepository);
    }

    @Test
    void invalidFormatReturnsInvalidTenant() throws Exception {
        authenticateWithTenants("unimed-curitiba");
        MockHttpServletRequest request = beneficiaryRequest();
        request.addHeader(TenantContextFilter.TENANT_HEADER, "Unimed_Curitiba");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, mock(FilterChain.class));

        verifyProblem(
                request,
                response,
                HttpStatus.BAD_REQUEST,
                "urn:problem:invalid-tenant",
                "INVALID_TENANT"
        );
        verifyNoInteractions(tenantRepository);
    }

    @Test
    void identifierLongerThanDatabaseLimitReturnsInvalidTenant() throws Exception {
        authenticateWithTenants("a".repeat(65));
        MockHttpServletRequest request = beneficiaryRequest();
        request.addHeader(TenantContextFilter.TENANT_HEADER, "a".repeat(65));
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        verifyProblem(
                request,
                response,
                HttpStatus.BAD_REQUEST,
                "urn:problem:invalid-tenant",
                "INVALID_TENANT"
        );
        verify(chain, never()).doFilter(request, response);
        verifyNoInteractions(tenantRepository);
    }

    @Test
    void headerWithSpacesReturnsInvalidTenant() throws Exception {
        authenticateWithTenants("unimed-curitiba");
        MockHttpServletRequest request = beneficiaryRequest();
        request.addHeader(TenantContextFilter.TENANT_HEADER, " unimed-curitiba ");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        verifyProblem(
                request,
                response,
                HttpStatus.BAD_REQUEST,
                "urn:problem:invalid-tenant",
                "INVALID_TENANT"
        );
        verify(chain, never()).doFilter(request, response);
        verifyNoInteractions(tenantRepository);
    }

    @Test
    void multipleHeaderValuesReturnInvalidTenant() throws Exception {
        authenticateWithTenants("unimed-curitiba", "unimed-florianopolis");
        MockHttpServletRequest request = beneficiaryRequest();
        request.addHeader(TenantContextFilter.TENANT_HEADER, "unimed-curitiba");
        request.addHeader(TenantContextFilter.TENANT_HEADER, "unimed-florianopolis");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        verifyProblem(
                request,
                response,
                HttpStatus.BAD_REQUEST,
                "urn:problem:invalid-tenant",
                "INVALID_TENANT"
        );
        verify(chain, never()).doFilter(request, response);
        verifyNoInteractions(tenantRepository);
    }

    @Test
    void commaSeparatedHeaderValuesReturnInvalidTenant() throws Exception {
        authenticateWithTenants("unimed-curitiba", "unimed-florianopolis");
        MockHttpServletRequest request = beneficiaryRequest();
        request.addHeader(
                TenantContextFilter.TENANT_HEADER,
                "unimed-curitiba,unimed-florianopolis"
        );
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        verifyProblem(
                request,
                response,
                HttpStatus.BAD_REQUEST,
                "urn:problem:invalid-tenant",
                "INVALID_TENANT"
        );
        verify(chain, never()).doFilter(request, response);
        verifyNoInteractions(tenantRepository);
    }

    @Test
    void tenantOutsideJwtReturnsAccessDeniedBeforeDatabaseLookup() throws Exception {
        authenticateWithTenants("unimed-curitiba");
        MockHttpServletRequest request = beneficiaryRequest();
        request.addHeader(TenantContextFilter.TENANT_HEADER, "unimed-joinville");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, mock(FilterChain.class));

        verifyProblem(
                request,
                response,
                HttpStatus.FORBIDDEN,
                "urn:problem:tenant-access-denied",
                "TENANT_ACCESS_DENIED"
        );
        verifyNoInteractions(tenantRepository);
    }

    @Test
    void jwtWithoutTenantsCannotSelectTenant() throws Exception {
        authenticateWithTenants();
        MockHttpServletRequest request = beneficiaryRequest();
        request.addHeader(TenantContextFilter.TENANT_HEADER, "unimed-curitiba");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, mock(FilterChain.class));

        verifyProblem(
                request,
                response,
                HttpStatus.FORBIDDEN,
                "urn:problem:tenant-access-denied",
                "TENANT_ACCESS_DENIED"
        );
        verifyNoInteractions(tenantRepository);
    }

    @Test
    void missingOrInactiveTenantReturnsSameAccessDeniedResponse() throws Exception {
        authenticateWithTenants("unimed-curitiba");
        MockHttpServletRequest request = beneficiaryRequest();
        request.addHeader(TenantContextFilter.TENANT_HEADER, "unimed-curitiba");
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(tenantRepository.findByIdAndAtivoTrue("unimed-curitiba")).thenReturn(Optional.empty());

        filter.doFilter(request, response, mock(FilterChain.class));

        verifyProblem(
                request,
                response,
                HttpStatus.FORBIDDEN,
                "urn:problem:tenant-access-denied",
                "TENANT_ACCESS_DENIED"
        );
    }

    @Test
    void authorizedActiveTenantIsAvailableOnlyDuringFilterChain() throws Exception {
        authenticateWithTenants("unimed-curitiba");
        MockHttpServletRequest request = beneficiaryRequest("/api/v1/beneficiarios/10");
        request.addHeader(TenantContextFilter.TENANT_HEADER, "unimed-curitiba");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);
        when(tenantRepository.findByIdAndAtivoTrue("unimed-curitiba"))
                .thenReturn(Optional.of(mock(Tenant.class)));
        doAnswer(invocation -> {
            assertEquals("unimed-curitiba", TenantContext.getRequiredTenantId());
            return null;
        }).when(chain).doFilter(request, response);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verifyNoInteractions(problemResponseWriter);
        assertThrows(IllegalStateException.class, TenantContext::getRequiredTenantId);
    }

    @Test
    void tenantContextIsClearedWhenFilterChainFails() throws Exception {
        authenticateWithTenants("unimed-curitiba");
        MockHttpServletRequest request = beneficiaryRequest();
        request.addHeader(TenantContextFilter.TENANT_HEADER, "unimed-curitiba");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);
        when(tenantRepository.findByIdAndAtivoTrue("unimed-curitiba"))
                .thenReturn(Optional.of(mock(Tenant.class)));
        doThrow(new ServletException("failure")).when(chain).doFilter(request, response);

        assertThrows(ServletException.class, () -> filter.doFilter(request, response, chain));

        assertThrows(IllegalStateException.class, TenantContext::getRequiredTenantId);
    }

    @Test
    void contextIsClearedEvenWhenRequestIsRejected() throws Exception {
        authenticateWithTenants("unimed-curitiba");
        TenantContext.setTenantId("stale-tenant");
        MockHttpServletRequest request = beneficiaryRequest();

        filter.doFilter(request, new MockHttpServletResponse(), mock(FilterChain.class));

        assertThrows(IllegalStateException.class, TenantContext::getRequiredTenantId);
    }

    @Test
    void globalEndpointDoesNotRequireTenantHeader() throws Exception {
        authenticateWithTenants("unimed-curitiba");
        MockHttpServletRequest request = request("/api/v1/pessoas");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verifyNoInteractions(tenantRepository, problemResponseWriter);
    }

    @Test
    void nonJwtAuthenticationIsNotInterpretedAsTenantAuthorization() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("user", "password", List.of())
        );
        MockHttpServletRequest request = beneficiaryRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verifyNoInteractions(tenantRepository, problemResponseWriter);
    }

    private void verifyProblem(
            MockHttpServletRequest request,
            MockHttpServletResponse response,
            HttpStatus status,
            String type,
            String code
    ) throws IOException {
        verify(problemResponseWriter).write(
                same(request),
                same(response),
                eq(status),
                eq(type),
                anyString(),
                anyString(),
                eq(code)
        );
    }

    private static void authenticateWithTenants(String... tenantIds) {
        Instant now = Instant.now();
        Jwt jwt = Jwt.withTokenValue("unit-test-token")
                .header("alg", "HS256")
                .subject("2")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .claim("tenantIds", List.of(tenantIds))
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(jwt, List.of())
        );
    }

    private static MockHttpServletRequest beneficiaryRequest() {
        return beneficiaryRequest("/api/v1/beneficiarios");
    }

    private static MockHttpServletRequest beneficiaryRequest(String path) {
        return request(path);
    }

    private static MockHttpServletRequest request(String path) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        request.setServletPath(path);
        return request;
    }
}
