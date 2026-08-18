package br.com.desafio.multitenant.shared.error;

import br.com.desafio.multitenant.shared.web.CorrelationIdFilter;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import java.net.URI;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class GlobalExceptionHandlerTest {

    private static final String CORRELATION_ID = "integrity-correlation-id";

    private final GlobalExceptionHandler handler =
            new GlobalExceptionHandler(new ProblemDetailsFactory());

    @Test
    void mapsUnclassifiedDataIntegrityViolationWithoutExposingDatabaseDetails() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/v1/pessoas");
        request.setAttribute(CorrelationIdFilter.REQUEST_ATTRIBUTE, CORRELATION_ID);
        DataIntegrityViolationException failure = new DataIntegrityViolationException(
                "ORA-00001: unique constraint APP.UK_SENSITIVE violated; SQL insert into pessoa");

        ResponseEntity<ProblemDetail> response =
                handler.handleDataIntegrityViolation(failure, request);

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertEquals(MediaType.APPLICATION_PROBLEM_JSON, response.getHeaders().getContentType());

        ProblemDetail problem = response.getBody();
        assertNotNull(problem);
        assertEquals(HttpStatus.CONFLICT.value(), problem.getStatus());
        assertEquals(URI.create("urn:problem:data-integrity-violation"), problem.getType());
        assertEquals("Conflito de integridade", problem.getTitle());
        assertEquals(
                "A operação não pôde ser concluída devido a um conflito de integridade dos dados.",
                problem.getDetail());
        assertEquals(URI.create("/api/v1/pessoas"), problem.getInstance());
        assertEquals("DATA_INTEGRITY_VIOLATION", problem.getProperties().get("code"));
        assertEquals(CORRELATION_ID, problem.getProperties().get("correlationId"));

        String publicProblem = response.toString().toUpperCase();
        assertFalse(publicProblem.contains("ORA-00001"));
        assertFalse(publicProblem.contains("UK_SENSITIVE"));
        assertFalse(publicProblem.contains("INSERT INTO"));
    }
}
