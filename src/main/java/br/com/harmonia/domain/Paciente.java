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

@Entity
@Table(name = "pacientes")
public class Paciente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "nome_completo", nullable = false, length = 180)
    private String nomeCompleto;

    @Column(name = "cpf_hmac", nullable = false, unique = true, length = 64)
    private String cpfHmac;

    @Column(name = "cpf_cifra", nullable = false, length = 512)
    private String cpfCifra;

    @Column(name = "telefone_cifra", length = 512)
    private String telefoneCifra;

    @Column(name = "email_cifra", length = 512)
    private String emailCifra;

    private LocalDate nascimento;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private StatusPaciente status = StatusPaciente.ATIVO;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "terapeuta_id")
    private Usuario terapeuta;

    @Column(name = "observacao_recepcao", length = 500)
    private String observacaoRecepcao;

    @Enumerated(EnumType.STRING)
    @Column(name = "metodo_pagamento", length = 24)
    private MetodoPagamento metodoPagamento;

    @Column(name = "valor_sessao_centavos", nullable = false)
    private int valorSessaoCentavos;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm = Instant.now();

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm = Instant.now();

    public Long getId() {
        return id;
    }

    public String getNomeCompleto() {
        return nomeCompleto;
    }

    public void setNomeCompleto(String nomeCompleto) {
        this.nomeCompleto = nomeCompleto;
    }

    public String getCpfHmac() {
        return cpfHmac;
    }

    public void setCpfHmac(String cpfHmac) {
        this.cpfHmac = cpfHmac;
    }

    public String getCpfCifra() {
        return cpfCifra;
    }

    public void setCpfCifra(String cpfCifra) {
        this.cpfCifra = cpfCifra;
    }

    public String getTelefoneCifra() {
        return telefoneCifra;
    }

    public void setTelefoneCifra(String telefoneCifra) {
        this.telefoneCifra = telefoneCifra;
    }

    public String getEmailCifra() {
        return emailCifra;
    }

    public void setEmailCifra(String emailCifra) {
        this.emailCifra = emailCifra;
    }

    public LocalDate getNascimento() {
        return nascimento;
    }

    public void setNascimento(LocalDate nascimento) {
        this.nascimento = nascimento;
    }

    public StatusPaciente getStatus() {
        return status;
    }

    public void setStatus(StatusPaciente status) {
        this.status = status;
    }

    public Usuario getTerapeuta() {
        return terapeuta;
    }

    public void setTerapeuta(Usuario terapeuta) {
        this.terapeuta = terapeuta;
    }

    public String getObservacaoRecepcao() {
        return observacaoRecepcao;
    }

    public void setObservacaoRecepcao(String observacaoRecepcao) {
        this.observacaoRecepcao = observacaoRecepcao;
    }

    public MetodoPagamento getMetodoPagamento() {
        return metodoPagamento;
    }

    public void setMetodoPagamento(MetodoPagamento metodoPagamento) {
        this.metodoPagamento = metodoPagamento;
    }

    public int getValorSessaoCentavos() {
        return valorSessaoCentavos;
    }

    public void setValorSessaoCentavos(int valorSessaoCentavos) {
        this.valorSessaoCentavos = valorSessaoCentavos;
    }

    public String getValorSessaoFormatado() {
        return String.format("R$ %d,%02d", valorSessaoCentavos / 100, Math.abs(valorSessaoCentavos % 100));
    }

    public String getValorSessaoCampo() {
        return String.format("%d,%02d", valorSessaoCentavos / 100, Math.abs(valorSessaoCentavos % 100));
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public Instant getAtualizadoEm() {
        return atualizadoEm;
    }

    public void setAtualizadoEm(Instant atualizadoEm) {
        this.atualizadoEm = atualizadoEm;
    }
}
