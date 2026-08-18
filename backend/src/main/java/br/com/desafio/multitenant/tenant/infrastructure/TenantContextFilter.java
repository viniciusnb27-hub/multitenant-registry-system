package br.com.desafio.multitenant.tenant.infrastructure;

import br.com.desafio.multitenant.shared.error.ProblemResponseWriter;
import br.com.desafio.multitenant.shared.web.CorrelationIdFilter;
import br.com.desafio.multitenant.tenant.application.TenantQueryService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Enumeration;
import java.util.List;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.DataAccessException;

@Component
public class TenantContextFilter extends OncePerRequestFilter {

    private static final Logger LOGGER = LoggerFactory.getLogger(TenantContextFilter.class);

    public static final String TENANT_HEADER = "X-Tenant-ID";

    private static final String BENEFICIARIES_PATH = "/api/v1/beneficiarios";
    private static final Pattern TENANT_ID_PATTERN =
            Pattern.compile("^[a-z0-9]+(?:-[a-z0-9]+)*$");

    private final TenantRepository tenantRepository;
    private final ProblemResponseWriter problemResponseWriter;

    public TenantContextFilter(
            TenantRepository tenantRepository,
            ProblemResponseWriter problemResponseWriter
    ) {
        this.tenantRepository = tenantRepository;
        this.problemResponseWriter = problemResponseWriter;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (!contextPath.isEmpty() && path.startsWith(contextPath)) {
            path = path.substring(contextPath.length());
        }
        return !path.equals(BENEFICIARIES_PATH) && !path.startsWith(BENEFICIARIES_PATH + "/");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        try {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)
                    || !authentication.isAuthenticated()) {
                filterChain.doFilter(request, response);
                return;
            }

            List<String> headerValues = headerValues(request);
            if (headerValues.isEmpty()) {
                writeTenantRequired(request, response);
                return;
            }

            if (headerValues.size() != 1 || !isValidTenantId(headerValues.get(0))) {
                writeInvalidTenant(request, response);
                return;
            }

            String tenantId = headerValues.get(0);
            if (!authorizedTenantIds(jwtAuthentication).contains(tenantId)) {
                writeTenantAccessDenied(request, response);
                return;
            }

            boolean activeTenant;
            try {
                activeTenant = tenantRepository.findByIdAndAtivoTrue(tenantId).isPresent();
            } catch (DataAccessException exception) {
                writeInternalError(request, response, exception);
                return;
            }

            if (!activeTenant) {
                writeTenantAccessDenied(request, response);
                return;
            }

            TenantContext.setTenantId(tenantId);
            filterChain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }

    private static List<String> headerValues(HttpServletRequest request) {
        Enumeration<String> values = request.getHeaders(TENANT_HEADER);
        if (values == null) {
            return List.of();
        }

        List<String> result = new ArrayList<>();
        while (values.hasMoreElements()) {
            result.add(values.nextElement());
        }
        return result;
    }

    private static boolean isValidTenantId(String tenantId) {
        return tenantId != null
                && !tenantId.isBlank()
                && tenantId.length() <= 64
                && TENANT_ID_PATTERN.matcher(tenantId).matches();
    }

    private static Collection<?> authorizedTenantIds(JwtAuthenticationToken authentication) {
        Object claim = authentication.getToken().getClaim(TenantQueryService.TENANT_IDS_CLAIM);
        return claim instanceof Collection<?> values ? values : List.of();
    }

    private void writeTenantRequired(HttpServletRequest request, HttpServletResponse response) throws IOException {
        problemResponseWriter.write(
                request,
                response,
                HttpStatus.BAD_REQUEST,
                "urn:problem:tenant-required",
                "Tenant obrigatório",
                "O header X-Tenant-ID é obrigatório.",
                "TENANT_REQUIRED"
        );
    }

    private void writeInvalidTenant(HttpServletRequest request, HttpServletResponse response) throws IOException {
        problemResponseWriter.write(
                request,
                response,
                HttpStatus.BAD_REQUEST,
                "urn:problem:invalid-tenant",
                "Tenant inválido",
                "O header X-Tenant-ID deve conter um único identificador válido.",
                "INVALID_TENANT"
        );
    }

    private void writeTenantAccessDenied(HttpServletRequest request, HttpServletResponse response) throws IOException {
        problemResponseWriter.write(
                request,
                response,
                HttpStatus.FORBIDDEN,
                "urn:problem:tenant-access-denied",
                "Acesso ao tenant negado",
                "O usuário não possui acesso ao tenant selecionado.",
                "TENANT_ACCESS_DENIED"
        );
    }

    private void writeInternalError(
            HttpServletRequest request,
            HttpServletResponse response,
            DataAccessException exception
    ) throws IOException {
        LOGGER.error(
                "Falha ao validar o tenant ativo. correlationId={}, exceptionType={}",
                MDC.get(CorrelationIdFilter.MDC_KEY),
                exception.getClass().getName());
        problemResponseWriter.write(
                request,
                response,
                HttpStatus.INTERNAL_SERVER_ERROR,
                "urn:problem:internal-error",
                "Erro interno",
                "Ocorreu um erro inesperado. Tente novamente mais tarde.",
                "INTERNAL_ERROR"
        );
    }
}
