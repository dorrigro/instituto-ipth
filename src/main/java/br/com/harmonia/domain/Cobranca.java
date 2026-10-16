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
@Table(name = "cobrancas")
public class Cobranca {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "paciente_id", nullable = false)
    private Paciente paciente;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sessao_id")
    private Sessao sessao;

    @Column(nullable = false, unique = true, length = 64)
    private String token;

    @Column(name = "valor_centavos", nullable = false)
    private int valorCentavos;

    @Column(nullable = false)
    private int parcelas;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private StatusCobranca status = StatusCobranca.PENDENTE;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private MetodoPagamento metodo = MetodoPagamento.CARTAO;

    @Column(nullable = false, length = 240)
    private String descricao;

    @Column(name = "checkout_url", length = 500)
    private String checkoutUrl;

    @Column(name = "mp_preference_id", length = 80)
    private String mpPreferenceId;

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

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public int getValorCentavos() {
        return valorCentavos;
    }

    public void setValorCentavos(int valorCentavos) {
        this.valorCentavos = valorCentavos;
    }

    public int getParcelas() {
        return parcelas;
    }

    public void setParcelas(int parcelas) {
        this.parcelas = parcelas;
    }

    public StatusCobranca getStatus() {
        return status;
    }

    public void setStatus(StatusCobranca status) {
        this.status = status;
    }

    public MetodoPagamento getMetodo() {
        return metodo;
    }

    public void setMetodo(MetodoPagamento metodo) {
        this.metodo = metodo;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    public String getCheckoutUrl() {
        return LinkExterno.mercadopago(checkoutUrl) ? checkoutUrl : null;
    }

    public void setCheckoutUrl(String checkoutUrl) {
        this.checkoutUrl = checkoutUrl;
    }

    public String getMpPreferenceId() {
        return mpPreferenceId;
    }

    public void setMpPreferenceId(String mpPreferenceId) {
        this.mpPreferenceId = mpPreferenceId;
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

    public String getValorFormatado() {
        return String.format("R$ %d,%02d", valorCentavos / 100, Math.abs(valorCentavos % 100));
    }

    public String getParcelaFormatada() {
        int n = Math.max(1, parcelas);
        int cada = valorCentavos / n;
        return n + "x de " + String.format("R$ %d,%02d", cada / 100, Math.abs(cada % 100));
    }

    public LocalDateTime getCriadoLocal() {
        return criadoEm == null ? null : LocalDateTime.ofInstant(criadoEm, ZoneId.of("America/Sao_Paulo"));
    }
}
