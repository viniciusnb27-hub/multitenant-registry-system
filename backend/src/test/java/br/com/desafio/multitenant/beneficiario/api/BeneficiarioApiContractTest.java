package br.com.desafio.multitenant.beneficiario.api;

import br.com.desafio.multitenant.beneficiario.application.BeneficiarioCreateCommand;
import br.com.desafio.multitenant.beneficiario.application.BeneficiarioSearchCriteria;
import br.com.desafio.multitenant.beneficiario.application.BeneficiarioService;
import br.com.desafio.multitenant.beneficiario.application.BeneficiarioUpdateCommand;
import br.com.desafio.multitenant.tenant.infrastructure.TenantContextFilter;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.models.media.Schema;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestHeader;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class BeneficiarioApiContractTest {

    @Test
    void requestCommandAndResponseRecordsNeverExposeTenantId() {
        assertRecordComponents(
                BeneficiarioCreateRequest.class,
                "pessoaId", "matricula", "tipo", "status", "dataAdesao");
        assertRecordComponents(
                BeneficiarioUpdateRequest.class,
                "pessoaId", "matricula", "tipo", "status", "dataAdesao", "version");
        assertRecordComponents(
                BeneficiarioResponse.class,
                "id", "pessoa", "matricula", "tipo", "status", "dataAdesao",
                "version", "createdAt", "updatedAt");
        assertRecordComponents(BeneficiarioPessoaResponse.class, "id", "nome", "cpf");
        assertRecordComponents(
                BeneficiarioCreateCommand.class,
                "pessoaId", "matricula", "tipo", "status", "dataAdesao");
        assertRecordComponents(
                BeneficiarioUpdateCommand.class,
                "pessoaId", "matricula", "tipo", "status", "dataAdesao", "version");
        assertRecordComponents(
                BeneficiarioSearchCriteria.class,
                "page", "size", "nome", "status", "matricula", "sort");
    }

    @Test
    void generatedOpenApiSchemasNeverExposeTenantId() {
        assertSchemaProperties(
                BeneficiarioCreateRequest.class,
                "pessoaId", "matricula", "tipo", "status", "dataAdesao");
        assertSchemaProperties(
                BeneficiarioUpdateRequest.class,
                "pessoaId", "matricula", "tipo", "status", "dataAdesao", "version");
        assertSchemaProperties(
                BeneficiarioResponse.class,
                "id", "pessoa", "matricula", "tipo", "status", "dataAdesao",
                "version", "createdAt", "updatedAt");
        assertSchemaProperties(BeneficiarioPessoaResponse.class, "id", "nome", "cpf");
    }

    @Test
    void controllerDocumentsTenantOnlyAsRequiredHeaderAndDependsOnlyOnService() {
        Set<Class<?>> instanceFieldTypes = Arrays.stream(
                        BeneficiarioController.class.getDeclaredFields())
                .filter(field -> !Modifier.isStatic(field.getModifiers()))
                .map(field -> field.getType())
                .collect(Collectors.toSet());
        assertThat(instanceFieldTypes).containsExactly(BeneficiarioService.class);

        Method[] endpoints = Arrays.stream(BeneficiarioController.class.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()))
                .toArray(Method[]::new);
        assertThat(endpoints).hasSize(5);
        for (Method endpoint : endpoints) {
            assertThat(Arrays.stream(endpoint.getParameters()))
                    .noneMatch(parameter -> parameter.isAnnotationPresent(RequestHeader.class))
                    .noneMatch(parameter -> "tenantId".equals(parameter.getName()));

            Operation operation = endpoint.getAnnotation(Operation.class);
            assertThat(operation).isNotNull();
            assertThat(operation.parameters()).anySatisfy(parameter -> {
                assertThat(parameter.name()).isEqualTo(TenantContextFilter.TENANT_HEADER);
                assertThat(parameter.in()).isEqualTo(ParameterIn.HEADER);
                assertThat(parameter.required()).isTrue();
            });
        }
    }

    @Test
    void everyPublicServiceOperationRequiresTenantOperator() {
        Method[] operations = Arrays.stream(BeneficiarioService.class.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()))
                .filter(method -> !method.isSynthetic())
                .toArray(Method[]::new);

        assertThat(Arrays.stream(operations).map(Method::getName))
                .containsExactlyInAnyOrder("create", "findAll", "findById", "update", "delete");
        for (Method operation : operations) {
            PreAuthorize authorization = operation.getAnnotation(PreAuthorize.class);
            assertThat(authorization).isNotNull();
            assertThat(authorization.value()).isEqualTo("hasRole('TENANT_OPERATOR')");
        }
    }

    private static void assertRecordComponents(Class<?> type, String... expectedNames) {
        assertThat(Arrays.stream(type.getRecordComponents()).map(RecordComponent::getName))
                .containsExactly(expectedNames)
                .doesNotContain("tenantId");
    }

    private static void assertSchemaProperties(Class<?> type, String... expectedNames) {
        Map<String, Schema> schemas = ModelConverters.getInstance().read(type);
        Schema<?> schema = schemas.get(type.getSimpleName());
        assertThat(schema).isNotNull();
        assertThat(schema.getProperties().keySet())
                .containsExactlyInAnyOrder(expectedNames)
                .doesNotContain("tenantId");
    }
}
