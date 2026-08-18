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
import java.util.regex.Pattern;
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
    private static final String TENANT_PARAMETER_COMPONENT = "XTenantId";
    private static final String TENANT_PARAMETER_REFERENCE =
            "#/components/parameters/" + TENANT_PARAMETER_COMPONENT;
    private static final String TENANT_ID_PATTERN = "^[a-z0-9]+(?:-[a-z0-9]+)*$";
    private static final String PROBLEM_SCHEMA = "#/components/schemas/ApiProblemDetail";
    private static final Pattern COMPACT_JWT = Pattern.compile(
            "eyJ[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+");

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
        assertTenantHeaderComponent(api);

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
        assertEnumValues(api, "BeneficiarioCreateRequest", "tipo", "TITULAR", "DEPENDENTE");
        assertEnumValues(api, "BeneficiarioCreateRequest", "status", "ATIVO", "INATIVO");
        assertEnumValues(api, "BeneficiarioUpdateRequest", "tipo", "TITULAR", "DEPENDENTE");
        assertEnumValues(api, "BeneficiarioUpdateRequest", "status", "ATIVO", "INATIVO");
        assertEnumValues(api, "BeneficiarioResponse", "tipo", "TITULAR", "DEPENDENTE");
        assertEnumValues(api, "BeneficiarioResponse", "status", "ATIVO", "INATIVO");
        assertPageSchema(api, "PageResponsePessoaResponse", "PessoaResponse");
        assertPageSchema(api, "PageResponseBeneficiarioResponse", "BeneficiarioResponse");
        assertProblemDetailTypes(api);

        assertListParameters(
                api,
                new Operation("/api/v1/pessoas", "get"),
                Set.of("page", "size", "nome", "cpf", "sort"));
        assertListParameters(
                api,
                new Operation("/api/v1/beneficiarios", "get"),
                Set.of("page", "size", "nome", "status", "matricula", "sort"));
        assertQueryParameterEnum(
                api,
                new Operation("/api/v1/beneficiarios", "get"),
                "status",
                "ATIVO",
                "INATIVO");
        assertQueryParameterConstraint(
                api,
                new Operation("/api/v1/beneficiarios", "get"),
                "matricula",
                "maxLength",
                64);

        for (Operation operation : List.of(
                new Operation("/api/v1/beneficiarios", "get"),
                new Operation("/api/v1/beneficiarios", "post"),
                new Operation("/api/v1/beneficiarios/{id}", "get"),
                new Operation("/api/v1/beneficiarios/{id}", "put"),
                new Operation("/api/v1/beneficiarios/{id}", "delete"))) {
            assertTenantHeaderReference(api, operation);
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
        Operation login = new Operation("/api/v1/auth/login", "post");
        assertNoTenantHeader(api, login);
        assertNoBearerSecurity(api, login);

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
        assertJsonResponseSchema(
                api,
                new Operation("/api/v1/pessoas", "get"),
                "200",
                "PageResponsePessoaResponse");
        assertJsonResponseSchema(
                api,
                new Operation("/api/v1/beneficiarios", "get"),
                "200",
                "PageResponseBeneficiarioResponse");

        assertProblemSchemas(api, paths);
        assertNoSensitiveExamples(document);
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

    private static void assertEnumValues(
            DocumentContext api,
            String schemaName,
            String propertyName,
            String... expectedValues
    ) {
        List<String> values = api.read(
                "$.components.schemas['" + schemaName + "'].properties['"
                        + propertyName + "'].enum",
                List.class);
        assertThat(values).containsExactly(expectedValues);
    }

    @SuppressWarnings("unchecked")
    private static void assertPageSchema(
            DocumentContext api,
            String pageSchemaName,
            String itemSchemaName
    ) {
        Map<String, Object> properties = api.read(
                "$.components.schemas['" + pageSchemaName + "'].properties", Map.class);
        assertThat(properties.keySet()).containsExactlyInAnyOrder(
                "content", "page", "size", "totalElements", "totalPages", "first", "last");

        Map<String, Object> content = (Map<String, Object>) properties.get("content");
        assertThat(content).containsEntry("type", "array");
        assertThat((Map<String, Object>) content.get("items"))
                .containsEntry("$ref", "#/components/schemas/" + itemSchemaName);
    }

    @SuppressWarnings("unchecked")
    private static void assertProblemDetailTypes(DocumentContext api) {
        Map<String, Object> properties = api.read(
                "$.components.schemas.ApiProblemDetail.properties", Map.class);
        assertThat((Map<String, Object>) properties.get("status"))
                .containsEntry("type", "integer")
                .containsEntry("format", "int32");
        assertThat((Map<String, Object>) properties.get("timestamp"))
                .containsEntry("type", "string")
                .containsEntry("format", "date-time");

        Map<String, Object> fieldErrors = (Map<String, Object>) properties.get("fieldErrors");
        assertThat(fieldErrors).containsEntry("type", "object");
        assertThat((Map<String, Object>) fieldErrors.get("additionalProperties"))
                .containsEntry("type", "string");
    }

    private static void assertListParameters(
            DocumentContext api,
            Operation operation,
            Set<String> expectedNames
    ) {
        List<Map<String, Object>> parameters = readList(
                api, operation.pathExpression() + ".parameters");
        assertThat(parameters.stream()
                .map(parameter -> parameter.get("name"))
                .filter(String.class::isInstance)
                .map(String.class::cast))
                .containsExactlyInAnyOrderElementsOf(expectedNames);

        assertThat(assertParameterSchema(api, operation, "page"))
                .containsEntry("type", "integer")
                .containsEntry("default", 0)
                .containsEntry("minimum", 0);
        assertThat(assertParameterSchema(api, operation, "size"))
                .containsEntry("type", "integer")
                .containsEntry("default", 20)
                .containsEntry("minimum", 1)
                .containsEntry("maximum", 100);
        assertThat(assertParameterSchema(api, operation, "sort"))
                .containsEntry("type", "string")
                .containsEntry("default", "nome,asc");

        Map<String, Object> sort = findParameter(api, operation, "sort");
        assertThat((String) sort.get("description")).contains("asc", "desc");
        assertThat(sort).containsEntry("example", "nome,asc");
    }

    private static void assertQueryParameterEnum(
            DocumentContext api,
            Operation operation,
            String parameterName,
            String... expectedValues
    ) {
        assertThat((List<String>) assertParameterSchema(api, operation, parameterName).get("enum"))
                .containsExactly(expectedValues);
    }

    private static void assertQueryParameterConstraint(
            DocumentContext api,
            Operation operation,
            String parameterName,
            String constraint,
            Object expectedValue
    ) {
        assertThat(assertParameterSchema(api, operation, parameterName))
                .containsEntry(constraint, expectedValue);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> assertParameterSchema(
            DocumentContext api,
            Operation operation,
            String parameterName
    ) {
        Map<String, Object> parameter = findParameter(api, operation, parameterName);
        assertThat(parameter).containsEntry("in", "query");
        Map<String, Object> schema = (Map<String, Object>) parameter.get("schema");
        assertThat(schema).isNotNull();
        return schema;
    }

    private static Map<String, Object> findParameter(
            DocumentContext api,
            Operation operation,
            String parameterName
    ) {
        List<Map<String, Object>> parameters = readList(
                api, operation.pathExpression() + ".parameters");
        return parameters.stream()
                .filter(parameter -> parameterName.equals(parameter.get("name")))
                .findFirst()
                .orElseThrow(() -> new AssertionError(
                        "Parâmetro OpenAPI ausente: " + parameterName));
    }

    @SuppressWarnings("unchecked")
    private static void assertTenantHeaderComponent(DocumentContext api) {
        Map<String, Object> parameter = api.read(
                "$.components.parameters['" + TENANT_PARAMETER_COMPONENT + "']", Map.class);
        assertThat(parameter)
                .containsEntry("name", TENANT_HEADER)
                .containsEntry("in", "header")
                .containsEntry("required", true)
                .containsEntry("example", "unimed-curitiba");
        assertThat((String) parameter.get("description"))
                .contains("tenant ativo", "seleciona", "autorização", "JWT");

        Map<String, Object> schema = (Map<String, Object>) parameter.get("schema");
        assertThat(schema)
                .containsEntry("type", "string")
                .containsEntry("maxLength", 64)
                .containsEntry("pattern", TENANT_ID_PATTERN);
    }

    private static void assertTenantHeaderReference(DocumentContext api, Operation operation) {
        List<Map<String, Object>> parameters = readList(
                api, operation.pathExpression() + ".parameters");
        assertThat(parameters)
                .filteredOn(OpenApiContractIT::isTenantHeaderParameter)
                .singleElement()
                .satisfies(parameter -> assertThat(parameter)
                        .containsEntry("$ref", TENANT_PARAMETER_REFERENCE));
    }

    private static void assertNoTenantHeader(DocumentContext api, Operation operation) {
        List<Map<String, Object>> parameters = readList(
                api, operation.pathExpression() + ".parameters");
        assertThat(parameters).noneMatch(OpenApiContractIT::isTenantHeaderParameter);
    }

    private static boolean isTenantHeaderParameter(Map<String, Object> parameter) {
        return TENANT_HEADER.equals(parameter.get("name"))
                || TENANT_PARAMETER_REFERENCE.equals(parameter.get("$ref"));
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
            String responseCode,
            String expectedSchema
    ) {
        Map<String, Object> schema = api.read(
                operation.pathExpression()
                        + ".responses['" + responseCode + "'].content['application/json'].schema",
                Map.class);
        assertThat(schema)
                .containsEntry("$ref", "#/components/schemas/" + expectedSchema);
    }

    private static void assertNoSensitiveExamples(String document) {
        assertThat(document).doesNotContain(
                "JWT_SECRET",
                "demo-only-jwt-secret",
                "passwordHash",
                "password_hash");
        assertThat(COMPACT_JWT.matcher(document).find()).isFalse();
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
