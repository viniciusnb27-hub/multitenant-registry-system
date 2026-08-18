package br.com.desafio.multitenant.shared.error;

import br.com.desafio.multitenant.shared.web.CorrelationIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import tools.jackson.databind.ObjectMapper;

@Component
public class ProblemResponseWriter {

    private final ObjectMapper objectMapper;
    private final ProblemDetailsFactory problemDetailsFactory;

    public ProblemResponseWriter(ObjectMapper objectMapper, ProblemDetailsFactory problemDetailsFactory) {
        this.objectMapper = objectMapper;
        this.problemDetailsFactory = problemDetailsFactory;
    }

    public void write(
            HttpServletRequest request,
            HttpServletResponse response,
            HttpStatus status,
            String type,
            String title,
            String detail,
            String code
    ) throws IOException {
        ProblemDetail problemDetail = problemDetailsFactory.create(
                request,
                status,
                type,
                title,
                detail,
                code
        );
        String correlationId = (String) problemDetail.getProperties().get("correlationId");

        response.setStatus(status.value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setHeader(CorrelationIdFilter.HEADER_NAME, correlationId);
        objectMapper.writeValue(response.getOutputStream(), problemDetail);
    }
}
