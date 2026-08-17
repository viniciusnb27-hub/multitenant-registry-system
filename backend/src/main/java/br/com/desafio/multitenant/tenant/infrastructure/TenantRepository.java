package br.com.desafio.multitenant.tenant.infrastructure;

import br.com.desafio.multitenant.tenant.domain.Tenant;
import org.springframework.data.repository.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TenantRepository extends Repository<Tenant, String> {

    Optional<Tenant> findByIdAndAtivoTrue(String id);

    List<Tenant> findAllByIdInAndAtivoTrueOrderByNomeAsc(Collection<String> ids);
}
