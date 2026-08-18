package br.com.desafio.multitenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import com.jayway.jsonpath.PathNotFoundException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("oracle-integration-database")
class OpenApiContractIT extends OracleIntegrationTestSupport {

    private static final String TENANT_HEADER = "X-Tenant-ID";
    private static final String PROBLEM_SCHEMA = "#/components/schemas/ApiProblemDetail";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void generatedDocumentDescribesSecurityDtosPaginationAndErrors() throws Exception {
        String document = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn()
                .getResponse()
                .getContentAsString();
        DocumentContext api = JsonPath.parse(document);

        Map<String, Object> paths = api.read("$.paths", Map.class);
        assertThat(paths.keySet()).contains(
                "/api/v1/auth/login",
                "/api/v1/auth/me",
                "/api/v1/tenants",
                "/api/v1/pessoas",
                "/api/v1/pessoas/{id}",
                "/api/v1/beneficiarios",
                "/api/v1/beneficiarios/{id}");

        assertThat(api.read("$.components.securitySchemes.bearerAuth.type", String.class))
                .isEqualTo("http");
        assertThat(api.read("$.components.securitySchemes.bearerAuth.scheme", String.class))
                .isEqualTo("bearer");
        assertThat(api.read("$.components.securitySchemes.bearerAuth.bearerFormat", String.class))
                .isEqualTo("JWT");

        assertSchemaFields(api, "BeneficiarioCreateRequest",
                Set.of("pessoaId", "matricula", "tipo", "status", "dataAdesao"));
        assertSchemaFields(api, "BeneficiarioUpdateRequest",
                Set.of("pessoaId", "matricula", "tipo", "status", "dataAdesao", "version"));
        assertSchemaFields(api, "BeneficiarioResponse",
                Set.of("id", "pessoa", "matricula", "tipo", "status", "dataAdesao",
                        "version", "createdAt", "updatedAt"));
        assertSchemaFields(api, "BeneficiarioPessoaResponse", Set.of("id", "nome", "cpf"));
        assertSchemaFields(api, "PessoaCreateRequest",
                Set.of("nome", "cpf", "dataNascimento", "email"));
        assertSchemaFields(api, "PessoaUpdateRequest",
                Set.of("nome", "cpf", "dataNascimento", "email", "version"));
        assertSchemaFields(api, "PessoaResponse",
                Set.of("id", "nome", "cpf", "dataNascimento", "email", "version",
                        "createdAt", "updatedAt"));
        assertSchemaFields(api, "ApiProblemDetail",
                Set.of("type", "title", "status", "detail", "instance", "code", "timestamp",
                        "correlationId", "fieldErrors"));

        for (Operation operation : List.of(
                new Operation("/api/v1/beneficiarios", "get"),
                new Operation("/api/v1/beneficiarios", "post"),
                new Operation("/api/v1/beneficiarios/{id}", "get"),
                new Operation("/api/v1/beneficiarios/{id}", "put"),
                new Operation("/api/v1/beneficiarios/{id}", "delete"))) {
            assertRequiredTenantHeader(api, operation);
            assertBearerSecurity(api, operation);
        }

        for (Operation operation : List.of(
                new Operation("/api/v1/pessoas", "get"),
                new Operation("/api/v1/pessoas", "post"),
                new Operation("/api/v1/pessoas/{id}", "get"),
                new Operation("/api/v1/pessoas/{id}", "put"),
                new Operation("/api/v1/pessoas/{id}", "delete"),
                new Operation("/api/v1/auth/me", "get"),
                new Operation("/api/v1/tenants", "get"))) {
            assertNoTenantHeader(api, operation);
            assertBearerSecurity(api, operation);
        }
        assertNoBearerSecurity(api, new Operation("/api/v1/auth/login", "post"));

        assertResponseCodes(api, new Operation("/api/v1/auth/login", "post"),
                "200", "400", "401", "500");
        assertResponseCodes(api, new Operation("/api/v1/auth/me", "get"),
                "200", "401", "403", "500");
        assertResponseCodes(api, new Operation("/api/v1/tenants", "get"),
                "200", "401", "403", "500");

        assertResponseCodes(api, new Operation("/api/v1/pessoas", "post"),
                "201", "400", "401", "403", "409", "500");
        assertResponseCodes(api, new Operation("/api/v1/pessoas", "get"),
                "200", "400", "401", "500");
        assertResponseCodes(api, new Operation("/api/v1/pessoas/{id}", "get"),
                "200", "400", "401", "404", "500");
        assertResponseCodes(api, new Operation("/api/v1/pessoas/{id}", "put"),
                "200", "400", "401", "403", "404", "409", "500");
        assertResponseCodes(api, new Operation("/api/v1/pessoas/{id}", "delete"),
                "204", "400", "401", "403", "404", "409", "500");

        assertResponseCodes(api, new Operation("/api/v1/beneficiarios", "post"),
                "201", "400", "401", "403", "404", "409", "500");
        assertResponseCodes(api, new Operation("/api/v1/beneficiarios", "get"),
                "200", "400", "401", "403", "500");
        assertResponseCodes(api, new Operation("/api/v1/beneficiarios/{id}", "get"),
                "200", "400", "401", "403", "404", "500");
        assertResponseCodes(api, new Operation("/api/v1/beneficiarios/{id}", "put"),
                "200", "400", "401", "403", "404", "409", "500");
        assertResponseCodes(api, new Operation("/api/v1/beneficiarios/{id}", "delete"),
                "204", "400", "401", "403", "404", "409", "500");

        assertLocationHeader(api, new Operation("/api/v1/pessoas", "post"));
        assertLocationHeader(api, new Operation("/api/v1/beneficiarios", "post"));
        assertJsonResponseSchema(api, new Operation("/api/v1/pessoas", "get"), "200");
        assertJsonResponseSchema(api, new Operation("/api/v1/beneficiarios", "get"), "200");

        assertProblemSchemas(api, paths);
    }

    @SuppressWarnings("unchecked")
    private static void assertSchemaFields(
            DocumentContext api,
            String schemaName,
            Set<String> expectedFields
    ) {
        Map<String, Object> properties = api.read(
                "$.components.schemas['" + schemaName + "'].properties", Map.class);
        assertThat(properties.keySet()).containsExactlyInAnyOrderElementsOf(expectedFields);
        assertThat(properties).doesNotContainKey("tenantId");
    }

    private static void assertRequiredTenantHeader(DocumentContext api, Operation operation) {
        List<Map<String, Object>> parameters = readList(
                api, operation.pathExpression() + ".parameters");
        assertThat(parameters)
                .filteredOn(parameter -> TENANT_HEADER.equals(parameter.get("name")))
                .singleElement()
                .satisfies(parameter -> {
                    assertThat(parameter.get("in")).isEqualTo("header");
                    assertThat(parameter.get("required")).isEqualTo(true);
                });
    }

    private static void assertNoTenantHeader(DocumentContext api, Operation operation) {
        List<Map<String, Object>> parameters = readList(
                api, operation.pathExpression() + ".parameters");
        assertThat(parameters).noneMatch(parameter -> TENANT_HEADER.equals(parameter.get("name")));
    }

    private static void assertBearerSecurity(DocumentContext api, Operation operation) {
        List<Map<String, Object>> security = readList(
                api, operation.pathExpression() + ".security");
        assertThat(security).anyMatch(requirement -> requirement.containsKey("bearerAuth"));
    }

    private static void assertNoBearerSecurity(DocumentContext api, Operation operation) {
        List<Map<String, Object>> security = readList(
                api, operation.pathExpression() + ".security");
        assertThat(security).noneMatch(requirement -> requirement.containsKey("bearerAuth"));
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> readList(DocumentContext api, String path) {
        try {
            return api.read(path, List.class);
        } catch (PathNotFoundException exception) {
            return List.of();
        }
    }

    private static void assertResponseCodes(
            DocumentContext api,
            Operation operation,
            String... expectedCodes
    ) {
        Map<String, Object> responses = api.read(
                operation.pathExpression() + ".responses", Map.class);
        assertThat(responses.keySet()).containsExactlyInAnyOrder(expectedCodes);
    }

    private static void assertLocationHeader(DocumentContext api, Operation operation) {
        Map<String, Object> headers = api.read(
                operation.pathExpression() + ".responses['201'].headers", Map.class);
        assertThat(headers).containsKey("Location");
    }

    private static void assertJsonResponseSchema(
            DocumentContext api,
            Operation operation,
            String responseCode
    ) {
        Map<String, Object> schema = api.read(
                operation.pathExpression()
                        + ".responses['" + responseCode + "'].content['application/json'].schema",
                Map.class);
        assertThat(schema).isNotEmpty();
    }

    @SuppressWarnings("unchecked")
    private static void assertProblemSchemas(
            DocumentContext api,
            Map<String, Object> paths
    ) {
        for (Map.Entry<String, Object> pathEntry : paths.entrySet()) {
            Map<String, Object> operations = (Map<String, Object>) pathEntry.getValue();
            for (Object operationValue : operations.values()) {
                if (!(operationValue instanceof Map<?, ?> operation)) {
                    continue;
                }
                Object responsesValue = operation.get("responses");
                if (!(responsesValue instanceof Map<?, ?> responses)) {
                    continue;
                }
                for (Map.Entry<?, ?> responseEntry : responses.entrySet()) {
                    String code = String.valueOf(responseEntry.getKey());
                    if (!code.matches("[45]\\d\\d")) {
                        continue;
                    }
                    Map<String, Object> content = (Map<String, Object>)
                            ((Map<String, Object>) responseEntry.getValue()).get("content");
                    assertThat(content)
                            .as("conteúdo ProblemDetail de %s %s", pathEntry.getKey(), code)
                            .isNotNull()
                            .containsKey("application/problem+json");
                    Map<String, Object> media = (Map<String, Object>)
                            content.get("application/problem+json");
                    assertThat(media)
                            .as("media type ProblemDetail de %s %s", pathEntry.getKey(), code)
                            .isNotNull();
                    Map<String, Object> schema = (Map<String, Object>) media.get("schema");
                    assertThat(schema)
                            .as("schema ProblemDetail de %s %s", pathEntry.getKey(), code)
                            .containsEntry("$ref", PROBLEM_SCHEMA);
                }
            }
        }
    }

    private record Operation(String path, String method) {

        private String pathExpression() {
            return "$.paths['" + path + "']." + method;
        }
    }
}
