package br.com.desafio.multitenant.tenant.domain;

import br.com.desafio.multitenant.shared.audit.AuditableEntity;
import br.com.desafio.multitenant.shared.config.BooleanToNumberConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "tenant")
public class Tenant extends AuditableEntity {

    @Id
    @Column(name = "id", nullable = false, length = 64)
    private String id;

    @Column(name = "nome", nullable = false, length = 150)
    private String nome;

    @Convert(converter = BooleanToNumberConverter.class)
    @Column(name = "ativo", nullable = false, precision = 1, scale = 0)
    private Boolean ativo;

    protected Tenant() {
    }

    public String getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public boolean isAtivo() {
        return Boolean.TRUE.equals(ativo);
    }
}
