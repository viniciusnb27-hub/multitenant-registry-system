package br.com.desafio.multitenant.shared.error;

import br.com.desafio.multitenant.shared.web.CorrelationIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Component
public class ProblemDetailsFactory {

    public ProblemDetail create(
            HttpServletRequest request,
            HttpStatus status,
            String type,
            String title,
            String detail,
            String code
    ) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(status, detail);
        problemDetail.setType(URI.create(type));
        problemDetail.setTitle(title);
        problemDetail.setInstance(URI.create(request.getRequestURI()));
        problemDetail.setProperty("code", code);
        problemDetail.setProperty("timestamp", Instant.now());
        problemDetail.setProperty("correlationId", resolveCorrelationId(request));
        return problemDetail;
    }

    public ProblemDetail createValidationProblem(
            HttpServletRequest request,
            Map<String, String> fieldErrors
    ) {
        ProblemDetail problemDetail = create(
                request,
                HttpStatus.BAD_REQUEST,
                "urn:problem:validation-error",
                "Dados inválidos",
                "A requisição contém campos inválidos.",
                "VALIDATION_ERROR"
        );
        problemDetail.setProperty("fieldErrors", Map.copyOf(fieldErrors));
        return problemDetail;
    }

    public String resolveCorrelationId(HttpServletRequest request) {
        Object requestCorrelationId = request.getAttribute(CorrelationIdFilter.REQUEST_ATTRIBUTE);
        if (requestCorrelationId instanceof String value && !value.isBlank()) {
            return value;
        }

        String mdcCorrelationId = MDC.get(CorrelationIdFilter.MDC_KEY);
        if (mdcCorrelationId != null && !mdcCorrelationId.isBlank()) {
            request.setAttribute(CorrelationIdFilter.REQUEST_ATTRIBUTE, mdcCorrelationId);
            return mdcCorrelationId;
        }

        String generatedCorrelationId = UUID.randomUUID().toString();
        request.setAttribute(CorrelationIdFilter.REQUEST_ATTRIBUTE, generatedCorrelationId);
        return generatedCorrelationId;
    }
}
