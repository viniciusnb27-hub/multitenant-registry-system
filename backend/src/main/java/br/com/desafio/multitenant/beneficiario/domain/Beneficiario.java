package br.com.desafio.multitenant.beneficiario.domain;

import br.com.desafio.multitenant.pessoa.domain.Pessoa;
import br.com.desafio.multitenant.shared.audit.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.LocalDate;

@Entity
@Table(name = "beneficiario")
public class Beneficiario extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "beneficiario_sequence")
    @SequenceGenerator(name = "beneficiario_sequence", sequenceName = "beneficiario_seq", allocationSize = 1)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pessoa_id", nullable = false)
    private Pessoa pessoa;

    @Column(name = "tenant_id", nullable = false, length = 64, updatable = false)
    private String tenantId;

    @Column(name = "matricula", nullable = false, length = 64)
    private String matricula;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo", nullable = false, length = 16)
    private TipoBeneficiario tipo;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private StatusBeneficiario status;

    @Column(name = "data_adesao")
    private LocalDate dataAdesao;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected Beneficiario() {
    }

    public Beneficiario(
            Pessoa pessoa,
            String tenantId,
            String matricula,
            TipoBeneficiario tipo,
            StatusBeneficiario status,
            LocalDate dataAdesao
    ) {
        this.pessoa = pessoa;
        this.tenantId = tenantId;
        this.matricula = matricula;
        this.tipo = tipo;
        this.status = status;
        this.dataAdesao = dataAdesao;
    }

    public void update(
            Pessoa pessoa,
            String matricula,
            TipoBeneficiario tipo,
            StatusBeneficiario status,
            LocalDate dataAdesao
    ) {
        this.pessoa = pessoa;
        this.matricula = matricula;
        this.tipo = tipo;
        this.status = status;
        this.dataAdesao = dataAdesao;
    }

    public Long getId() {
        return id;
    }

    public Pessoa getPessoa() {
        return pessoa;
    }

    public String getTenantId() {
        return tenantId;
    }

    public String getMatricula() {
        return matricula;
    }

    public TipoBeneficiario getTipo() {
        return tipo;
    }

    public StatusBeneficiario getStatus() {
        return status;
    }

    public LocalDate getDataAdesao() {
        return dataAdesao;
    }

    public Long getVersion() {
        return version;
    }
}
