package br.com.desafio.multitenant.beneficiario.infrastructure;

import br.com.desafio.multitenant.beneficiario.domain.Beneficiario;
import br.com.desafio.multitenant.beneficiario.domain.StatusBeneficiario;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface BeneficiarioRepository extends Repository<Beneficiario, Long> {

    <S extends Beneficiario> S save(S beneficiario);

    void delete(Beneficiario beneficiario);

    @EntityGraph(attributePaths = "pessoa")
    Optional<Beneficiario> findByIdAndTenantId(Long id, String tenantId);

    boolean existsByTenantIdAndMatricula(String tenantId, String matricula);

    @Query("select count(b) > 0 from Beneficiario b where b.pessoa.id = :pessoaId")
    boolean existsByPessoaId(@Param("pessoaId") Long pessoaId);

    @Query(
            value = """
                    select b
                    from Beneficiario b
                    join fetch b.pessoa p
                    where b.tenantId = :tenantId
                      and (:nome is null or lower(p.nome) like lower(concat('%', concat(:nome, '%'))))
                      and (:status is null or b.status = :status)
                      and (:matricula is null or upper(b.matricula) like upper(concat('%', concat(:matricula, '%'))))
                    """,
            countQuery = """
                    select count(b)
                    from Beneficiario b
                    join b.pessoa p
                    where b.tenantId = :tenantId
                      and (:nome is null or lower(p.nome) like lower(concat('%', concat(:nome, '%'))))
                      and (:status is null or b.status = :status)
                      and (:matricula is null or upper(b.matricula) like upper(concat('%', concat(:matricula, '%'))))
                    """
    )
    Page<Beneficiario> findAllByTenantWithFilters(
            @Param("tenantId") String tenantId,
            @Param("nome") String nome,
            @Param("status") StatusBeneficiario status,
            @Param("matricula") String matricula,
            Pageable pageable
    );
}
