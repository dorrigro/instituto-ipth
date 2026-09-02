package br.com.harmonia.domain;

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
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

@Entity
@Table(name = "lancamentos")
public class Lancamento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "paciente_id")
    private Paciente paciente;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sessao_id")
    private Sessao sessao;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conta_id", nullable = false)
    private ContaBancaria conta;

    @Column(name = "valor_centavos", nullable = false)
    private int valorCentavos;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private TipoLancamento tipo = TipoLancamento.ENTRADA;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private OrigemLancamento origem = OrigemLancamento.CLINICA;

    @Column(name = "of_tx_id", length = 80)
    private String ofTxId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private MetodoPagamento metodo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private StatusLancamento status = StatusLancamento.PENDENTE;

    @Column(nullable = false, length = 240)
    private String descricao;

    @Column(name = "pago_em")
    private Instant pagoEm;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "criado_por", nullable = false)
    private Usuario criadoPor;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm = Instant.now();

    public Long getId() {
        return id;
    }

    public Paciente getPaciente() {
        return paciente;
    }

    public void setPaciente(Paciente paciente) {
        this.paciente = paciente;
    }

    public Sessao getSessao() {
        return sessao;
    }

    public void setSessao(Sessao sessao) {
        this.sessao = sessao;
    }

    public ContaBancaria getConta() {
        return conta;
    }

    public void setConta(ContaBancaria conta) {
        this.conta = conta;
    }

    public int getValorCentavos() {
        return valorCentavos;
    }

    public void setValorCentavos(int valorCentavos) {
        this.valorCentavos = valorCentavos;
    }

    public TipoLancamento getTipo() {
        return tipo == null ? TipoLancamento.ENTRADA : tipo;
    }

    public void setTipo(TipoLancamento tipo) {
        this.tipo = tipo == null ? TipoLancamento.ENTRADA : tipo;
    }

    public OrigemLancamento getOrigem() {
        return origem == null ? OrigemLancamento.CLINICA : origem;
    }

    public void setOrigem(OrigemLancamento origem) {
        this.origem = origem == null ? OrigemLancamento.CLINICA : origem;
    }

    public String getOfTxId() {
        return ofTxId;
    }

    public void setOfTxId(String ofTxId) {
        this.ofTxId = ofTxId;
    }

    public MetodoPagamento getMetodo() {
        return metodo;
    }

    public void setMetodo(MetodoPagamento metodo) {
        this.metodo = metodo;
    }

    public StatusLancamento getStatus() {
        return status;
    }

    public void setStatus(StatusLancamento status) {
        this.status = status;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    public Instant getPagoEm() {
        return pagoEm;
    }

    public void setPagoEm(Instant pagoEm) {
        this.pagoEm = pagoEm;
    }

    public Usuario getCriadoPor() {
        return criadoPor;
    }

    public void setCriadoPor(Usuario criadoPor) {
        this.criadoPor = criadoPor;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public void setCriadoEm(Instant criadoEm) {
        this.criadoEm = criadoEm;
    }

    public LocalDateTime getCriadoLocal() {
        return criadoEm == null ? null : LocalDateTime.ofInstant(criadoEm, ZoneId.of("America/Sao_Paulo"));
    }

    public String getValorFormatado() {
        return String.format("R$ %d,%02d", valorCentavos / 100, valorCentavos % 100);
    }
}
