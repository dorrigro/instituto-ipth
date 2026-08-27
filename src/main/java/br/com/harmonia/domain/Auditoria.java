package br.com.harmonia.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

@Entity
@Table(name = "auditoria")
public class Auditoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ator_id")
    private Long atorId;

    @Column(name = "ator_login", length = 64)
    private String atorLogin;

    @Column(nullable = false, length = 64)
    private String acao;

    @Column(nullable = false, length = 64)
    private String entidade;

    @Column(name = "entidade_id", length = 64)
    private String entidadeId;

    @Column(length = 64)
    private String ip;

    @Column(length = 400)
    private String detalhe;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm = Instant.now();

    public Long getId() {
        return id;
    }

    public Long getAtorId() {
        return atorId;
    }

    public void setAtorId(Long atorId) {
        this.atorId = atorId;
    }

    public String getAtorLogin() {
        return atorLogin;
    }

    public void setAtorLogin(String atorLogin) {
        this.atorLogin = atorLogin;
    }

    public String getAcao() {
        return acao;
    }

    public void setAcao(String acao) {
        this.acao = acao;
    }

    public String getEntidade() {
        return entidade;
    }

    public void setEntidade(String entidade) {
        this.entidade = entidade;
    }

    public String getEntidadeId() {
        return entidadeId;
    }

    public void setEntidadeId(String entidadeId) {
        this.entidadeId = entidadeId;
    }

    public String getIp() {
        return ip;
    }

    public void setIp(String ip) {
        this.ip = ip;
    }

    public String getDetalhe() {
        return detalhe;
    }

    public void setDetalhe(String detalhe) {
        this.detalhe = detalhe;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public LocalDateTime getCriadoLocal() {
        return criadoEm == null ? null : LocalDateTime.ofInstant(criadoEm, ZoneId.of("America/Sao_Paulo"));
    }
}
