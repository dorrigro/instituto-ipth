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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

@Entity
@Table(name = "sessoes")
public class Sessao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "paciente_id", nullable = false)
    private Paciente paciente;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "terapeuta_id", nullable = false)
    private Usuario terapeuta;

    @Column(nullable = false)
    private Instant inicio;

    @Column(nullable = false)
    private Instant fim;

    @Column(nullable = false, length = 40)
    private String tipo = "INDIVIDUAL";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private StatusSessao status = StatusSessao.AGENDADA;

    @Column(name = "remarcada_para")
    private LocalDate remarcadaPara;

    @Column(name = "valor_centavos", nullable = false)
    private int valorCentavos;

    @Column(nullable = false)
    private boolean pago;

    @Enumerated(EnumType.STRING)
    @Column(length = 24)
    private MetodoPagamento metodo;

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

    public Usuario getTerapeuta() {
        return terapeuta;
    }

    public void setTerapeuta(Usuario terapeuta) {
        this.terapeuta = terapeuta;
    }

    public Instant getInicio() {
        return inicio;
    }

    public void setInicio(Instant inicio) {
        this.inicio = inicio;
    }

    public Instant getFim() {
        return fim;
    }

    public void setFim(Instant fim) {
        this.fim = fim;
    }

    public String getTipo() {
        return tipo;
    }

    public void setTipo(String tipo) {
        this.tipo = tipo;
    }

    public StatusSessao getStatus() {
        return status;
    }

    public void setStatus(StatusSessao status) {
        this.status = status;
    }

    public LocalDate getRemarcadaPara() {
        return remarcadaPara;
    }

    public void setRemarcadaPara(LocalDate remarcadaPara) {
        this.remarcadaPara = remarcadaPara;
    }

    public int getValorCentavos() {
        return valorCentavos;
    }

    public void setValorCentavos(int valorCentavos) {
        this.valorCentavos = valorCentavos;
    }

    public int getValorReais() {
        return valorCentavos / 100;
    }

    public int getValorCentavosParte() {
        return valorCentavos % 100;
    }

    public String getValorFormatado() {
        return String.format("R$ %d,%02d", valorCentavos / 100, valorCentavos % 100);
    }

    public boolean isPago() {
        return pago;
    }

    public void setPago(boolean pago) {
        this.pago = pago;
    }

    public MetodoPagamento getMetodo() {
        return metodo;
    }

    public void setMetodo(MetodoPagamento metodo) {
        this.metodo = metodo;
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

    public LocalDateTime getInicioLocal() {
        return inicio == null ? null : LocalDateTime.ofInstant(inicio, ZoneId.of("America/Sao_Paulo"));
    }

    public LocalDateTime getFimLocal() {
        return fim == null ? null : LocalDateTime.ofInstant(fim, ZoneId.of("America/Sao_Paulo"));
    }
}
