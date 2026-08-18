package br.com.desafio.multitenant.shared.config;

import br.com.desafio.multitenant.tenant.infrastructure.TenantContext;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@TestComponent
class SecurityProbeController {

    @GetMapping("/actuator/health")
    ResponseEntity<Void> health() {
        return ResponseEntity.ok().build();
    }

    @GetMapping("/swagger-ui/index.html")
    ResponseEntity<Void> swagger() {
        return ResponseEntity.ok().build();
    }

    @GetMapping("/v3/api-docs")
    ResponseEntity<Void> apiDocs() {
        return ResponseEntity.ok().build();
    }

    @GetMapping("/api/v1/beneficiarios")
    String beneficiaries() {
        return TenantContext.getRequiredTenantId();
    }
}
