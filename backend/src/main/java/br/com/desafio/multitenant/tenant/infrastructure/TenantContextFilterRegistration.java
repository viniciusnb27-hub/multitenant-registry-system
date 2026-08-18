package br.com.desafio.multitenant.tenant.infrastructure;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class TenantContextFilterRegistration {

    @Bean
    FilterRegistrationBean<TenantContextFilter> disableTenantContextFilterServletRegistration(
            TenantContextFilter tenantContextFilter
    ) {
        FilterRegistrationBean<TenantContextFilter> registration =
                new FilterRegistrationBean<>(tenantContextFilter);
        registration.setEnabled(false);
        return registration;
    }
}
