package br.com.desafio.multitenant.pessoa.infrastructure;

import br.com.desafio.multitenant.pessoa.domain.Pessoa;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PessoaRepository extends Repository<Pessoa, Long> {

    Pessoa saveAndFlush(Pessoa pessoa);

    void delete(Pessoa pessoa);

    void flush();

    Optional<Pessoa> findById(Long id);

    boolean existsByCpf(String cpf);

    boolean existsByCpfAndIdNot(String cpf, Long id);

    @Query(
            value = """
                    select p
                    from Pessoa p
                    where (:nome is null
                           or locate(lower(:nome), lower(p.nome)) > 0)
                      and (:cpf is null
                           or locate(:cpf, p.cpf) > 0)
                    """,
            countQuery = """
                    select count(p)
                    from Pessoa p
                    where (:nome is null
                           or locate(lower(:nome), lower(p.nome)) > 0)
                      and (:cpf is null
                           or locate(:cpf, p.cpf) > 0)
                    """
    )
    Page<Pessoa> findAllWithFilters(
            @Param("nome") String nome,
            @Param("cpf") String cpf,
            Pageable pageable
    );
}
