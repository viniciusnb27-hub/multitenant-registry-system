package br.com.desafio.multitenant.tenant.application;

import br.com.desafio.multitenant.tenant.infrastructure.TenantRepository;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class TenantQueryService {

    public static final String TENANT_IDS_CLAIM = "tenantIds";

    private final TenantRepository tenantRepository;

    public TenantQueryService(TenantRepository tenantRepository) {
        this.tenantRepository = tenantRepository;
    }

    @Transactional(readOnly = true)
    public List<TenantSummary> findAuthorizedActiveTenants(Jwt jwt) {
        Set<String> authorizedTenantIds = extractTenantIds(jwt);
        if (authorizedTenantIds.isEmpty()) {
            return List.of();
        }

        return tenantRepository.findAllByIdInAndAtivoTrueOrderByNomeAsc(authorizedTenantIds)
                .stream()
                .map(tenant -> new TenantSummary(tenant.getId(), tenant.getNome()))
                .toList();
    }

    static Set<String> extractTenantIds(Jwt jwt) {
        Object claim = jwt.getClaim(TENANT_IDS_CLAIM);
        if (!(claim instanceof Collection<?> values)) {
            return Set.of();
        }

        Set<String> tenantIds = new LinkedHashSet<>();
        for (Object value : values) {
            if (value instanceof String tenantId && !tenantId.isBlank()) {
                tenantIds.add(tenantId);
            }
        }
        return tenantIds;
    }
}
