package br.com.desafio.multitenant.shared.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class OpenApiConfiguration {

    public static final String BEARER_AUTH = "bearerAuth";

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
}
