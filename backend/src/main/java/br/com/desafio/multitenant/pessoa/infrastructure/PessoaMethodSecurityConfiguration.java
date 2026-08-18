package br.com.desafio.multitenant.pessoa.infrastructure;

import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
public class PessoaMethodSecurityConfiguration {
}
