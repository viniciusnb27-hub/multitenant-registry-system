package br.com.desafio.multitenant.auth.infrastructure;

import br.com.desafio.multitenant.auth.domain.AppUser;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.repository.Repository;

import java.util.Optional;

public interface AppUserRepository extends Repository<AppUser, Long> {

    @EntityGraph(attributePaths = {"roles", "tenants"})
    Optional<AppUser> findByUsernameIgnoreCaseAndAtivoTrue(String username);

    Optional<AppUser> findById(Long id);
}
