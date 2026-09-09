package br.com.harmonia.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

@Entity
@Table(name = "usuarios")
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String login;

    @Column(name = "senha_hash", nullable = false, length = 120)
    private String senhaHash;

    @Column(name = "nome_completo", nullable = false, length = 160)
    private String nomeCompleto;

    @Column(length = 180)
    private String email;

    @Column(length = 40)
    private String telefone;

    @Column(name = "registro_profissional", length = 40)
    private String registroProfissional;

    @Column(length = 80)
    private String especialidade;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private TemaVisual tema = TemaVisual.AZUL;

    @Column(name = "notificacoes_ativas", nullable = false)
    private boolean notificacoesAtivas = true;

    @Column(name = "notif_terapia", nullable = false)
    private boolean notifTerapia = true;

    @Column(name = "notif_financeiro", nullable = false)
    private boolean notifFinanceiro = true;

    @Column(name = "notif_recepcao", nullable = false)
    private boolean notifRecepcao = true;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private Papel papel;

    @Column(nullable = false)
    private boolean ativo = true;

    @Column(name = "bloqueado_ate")
    private Instant bloqueadoAte;

    @Column(name = "falhas_login", nullable = false)
    private int falhasLogin;

    @Column(name = "ultimo_acesso")
    private Instant ultimoAcesso;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm = Instant.now();

    public boolean estaBloqueado() {
        return bloqueadoAte != null && Instant.now().isBefore(bloqueadoAte);
    }

    public Long getId() {
        return id;
    }

    public String getLogin() {
        return login;
    }

    public void setLogin(String login) {
        this.login = login;
    }

    public String getSenhaHash() {
        return senhaHash;
    }

    public void setSenhaHash(String senhaHash) {
        this.senhaHash = senhaHash;
    }

    public String getNomeCompleto() {
        return nomeCompleto;
    }

    public void setNomeCompleto(String nomeCompleto) {
        this.nomeCompleto = nomeCompleto;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public Papel getPapel() {
        return papel;
    }

    public void setPapel(Papel papel) {
        this.papel = papel;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }

    public Instant getBloqueadoAte() {
        return bloqueadoAte;
    }

    public void setBloqueadoAte(Instant bloqueadoAte) {
        this.bloqueadoAte = bloqueadoAte;
    }

    public int getFalhasLogin() {
        return falhasLogin;
    }

    public void setFalhasLogin(int falhasLogin) {
        this.falhasLogin = falhasLogin;
    }

    public Instant getUltimoAcesso() {
        return ultimoAcesso;
    }

    public void setUltimoAcesso(Instant ultimoAcesso) {
        this.ultimoAcesso = ultimoAcesso;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public String getTelefone() {
        return telefone;
    }

    public void setTelefone(String telefone) {
        this.telefone = telefone;
    }

    public String getRegistroProfissional() {
        return registroProfissional;
    }

    public void setRegistroProfissional(String registroProfissional) {
        this.registroProfissional = registroProfissional;
    }

    public String getEspecialidade() {
        return especialidade;
    }

    public void setEspecialidade(String especialidade) {
        this.especialidade = especialidade;
    }

    public TemaVisual getTema() {
        return tema == null ? TemaVisual.AZUL : tema;
    }

    public void setTema(TemaVisual tema) {
        this.tema = tema == null ? TemaVisual.AZUL : tema;
    }

    public boolean isNotificacoesAtivas() {
        return notificacoesAtivas;
    }

    public void setNotificacoesAtivas(boolean notificacoesAtivas) {
        this.notificacoesAtivas = notificacoesAtivas;
    }

    public boolean isNotifTerapia() {
        return notifTerapia;
    }

    public void setNotifTerapia(boolean notifTerapia) {
        this.notifTerapia = notifTerapia;
    }

    public boolean isNotifFinanceiro() {
        return notifFinanceiro;
    }

    public void setNotifFinanceiro(boolean notifFinanceiro) {
        this.notifFinanceiro = notifFinanceiro;
    }

    public boolean isNotifRecepcao() {
        return notifRecepcao;
    }

    public void setNotifRecepcao(boolean notifRecepcao) {
        this.notifRecepcao = notifRecepcao;
    }

    public LocalDateTime getUltimoAcessoLocal() {
        return ultimoAcesso == null ? null : LocalDateTime.ofInstant(ultimoAcesso, ZoneId.of("America/Sao_Paulo"));
    }

    public LocalDateTime getCriadoLocal() {
        return criadoEm == null ? null : LocalDateTime.ofInstant(criadoEm, ZoneId.of("America/Sao_Paulo"));
    }
}
