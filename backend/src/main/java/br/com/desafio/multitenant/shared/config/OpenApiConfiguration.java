package br.com.desafio.multitenant.shared.config;

import br.com.desafio.multitenant.tenant.infrastructure.TenantContextFilter;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.security.SecurityScheme;
import java.util.function.Function;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class OpenApiConfiguration {

    public static final String BEARER_AUTH = "bearerAuth";
    public static final String TENANT_PARAMETER = "XTenantId";

    private static final String TENANT_PARAMETER_REFERENCE =
            "#/components/parameters/" + TENANT_PARAMETER;
    private static final String TENANT_ID_PATTERN = "^[a-z0-9]+(?:-[a-z0-9]+)*$";
    private static final String BENEFICIARIOS_PATH = "/api/v1/beneficiarios";
    private static final String BENEFICIARIO_BY_ID_PATH = "/api/v1/beneficiarios/{id}";

    @Bean
    OpenAPI multitenantOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Multitenant Registry API")
                        .version("v1")
                        .description("API com banco e schema compartilhados. O JWT autoriza os tenants "
                                + "do usuário e o header X-Tenant-ID seleciona o tenant ativo nas "
                                + "operações de Beneficiários." )
                        .license(new License().name("Desafio técnico")))
                .components(new Components().addSecuritySchemes(
                        BEARER_AUTH,
                        new SecurityScheme()
                                .name(BEARER_AUTH)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Token JWT obtido em POST /api/v1/auth/login")));
    }

    @Bean
    OpenApiCustomizer tenantHeaderOpenApiCustomizer() {
        return openApi -> {
            Components components = openApi.getComponents();
            if (components == null) {
                components = new Components();
                openApi.setComponents(components);
            }
            components.addParameters(TENANT_PARAMETER, tenantHeaderParameter());

            addTenantParameter(openApi, BENEFICIARIOS_PATH, PathItem::getPost);
            addTenantParameter(openApi, BENEFICIARIOS_PATH, PathItem::getGet);
            addTenantParameter(openApi, BENEFICIARIO_BY_ID_PATH, PathItem::getGet);
            addTenantParameter(openApi, BENEFICIARIO_BY_ID_PATH, PathItem::getPut);
            addTenantParameter(openApi, BENEFICIARIO_BY_ID_PATH, PathItem::getDelete);
        };
    }

    private static Parameter tenantHeaderParameter() {
        return new Parameter()
                .name(TenantContextFilter.TENANT_HEADER)
                .in("header")
                .required(true)
                .description("Identificador do tenant ativo. O header seleciona o tenant da operação, "
                        + "mas a autorização depende dos tenants permitidos no JWT do usuário.")
                .schema(new StringSchema()
                        .maxLength(64)
                        .pattern(TENANT_ID_PATTERN))
                .example("unimed-curitiba");
    }

    private static void addTenantParameter(
            OpenAPI openApi,
            String path,
            Function<PathItem, Operation> operationSelector
    ) {
        if (openApi.getPaths() == null) {
            return;
        }
        PathItem pathItem = openApi.getPaths().get(path);
        if (pathItem == null) {
            return;
        }
        Operation operation = operationSelector.apply(pathItem);
        if (operation == null || (operation.getParameters() != null
                && operation.getParameters().stream()
                        .anyMatch(parameter -> TENANT_PARAMETER_REFERENCE.equals(parameter.get$ref())))) {
            return;
        }
        operation.addParametersItem(new Parameter().$ref(TENANT_PARAMETER_REFERENCE));
    }
}
