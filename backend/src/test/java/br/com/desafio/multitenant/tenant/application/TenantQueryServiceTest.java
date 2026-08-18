package br.com.desafio.multitenant.tenant.application;

import br.com.desafio.multitenant.tenant.domain.Tenant;
import br.com.desafio.multitenant.tenant.infrastructure.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TenantQueryServiceTest {

    @Mock
    private TenantRepository tenantRepository;

    private TenantQueryService service;

    @BeforeEach
    void setUp() {
        service = new TenantQueryService(tenantRepository);
    }

    @Test
    void returnsOnlyActiveTenantsAuthorizedByJwtInRepositoryOrder() {
        Tenant florianopolis = tenant("unimed-florianopolis", "Unimed Florianópolis");
        Tenant curitiba = tenant("unimed-curitiba", "Unimed Curitiba");
        when(tenantRepository.findAllByIdInAndAtivoTrueOrderByNomeAsc(org.mockito.ArgumentMatchers.any()))
                .thenReturn(List.of(curitiba, florianopolis));
        Jwt jwt = jwtWithClaim(List.of(
                "unimed-florianopolis",
                "unimed-curitiba",
                "unimed-inativa",
                "unimed-curitiba",
                99,
                ""
        ));

        List<TenantSummary> result = service.findAuthorizedActiveTenants(jwt);

        assertEquals(
                List.of(
                        new TenantSummary("unimed-curitiba", "Unimed Curitiba"),
                        new TenantSummary("unimed-florianopolis", "Unimed Florianópolis")
                ),
                result
        );
        ArgumentCaptor<Collection<String>> ids = collectionCaptor();
        verify(tenantRepository).findAllByIdInAndAtivoTrueOrderByNomeAsc(ids.capture());
        assertEquals(
                List.of("unimed-florianopolis", "unimed-curitiba", "unimed-inativa"),
                List.copyOf(ids.getValue())
        );
        assertThrows(
                UnsupportedOperationException.class,
                () -> result.add(new TenantSummary("other", "Other"))
        );
    }

    @Test
    void missingTenantClaimReturnsEmptyListWithoutDatabaseQuery() {
        Jwt jwt = jwtWithClaim(null);

        assertEquals(List.of(), service.findAuthorizedActiveTenants(jwt));
        verifyNoInteractions(tenantRepository);
    }

    @Test
    void nonCollectionTenantClaimIsNotTrusted() {
        Jwt jwt = jwtWithClaim("unimed-curitiba");

        assertEquals(List.of(), service.findAuthorizedActiveTenants(jwt));
        verifyNoInteractions(tenantRepository);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static ArgumentCaptor<Collection<String>> collectionCaptor() {
        return (ArgumentCaptor) ArgumentCaptor.forClass(Collection.class);
    }

    private static Tenant tenant(String id, String nome) {
        Tenant tenant = mock(Tenant.class);
        when(tenant.getId()).thenReturn(id);
        when(tenant.getNome()).thenReturn(nome);
        return tenant;
    }

    private static Jwt jwtWithClaim(Object tenantIds) {
        Instant now = Instant.now();
        Jwt.Builder builder = Jwt.withTokenValue("unit-test-token")
                .header("alg", "HS256")
                .subject("1")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300));
        if (tenantIds != null) {
            builder.claim(TenantQueryService.TENANT_IDS_CLAIM, tenantIds);
        }
        return builder.build();
    }
}
