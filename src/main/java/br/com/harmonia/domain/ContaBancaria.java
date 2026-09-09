package br.com.harmonia.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "contas_bancarias")
public class ContaBancaria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80)
    private String nome;

    @Column(length = 80)
    private String banco;

    @Column(length = 20)
    private String agencia;

    @Column(length = 24)
    private String numero;

    @Column(length = 120)
    private String pix;

    @Column(nullable = false)
    private boolean ativo = true;

    @Column(name = "of_item_id", length = 80)
    private String ofItemId;

    @Column(name = "of_account_id", length = 80)
    private String ofAccountId;

    @Column(name = "of_saldo_centavos", nullable = false)
    private long ofSaldoCentavos;

    @Column(name = "of_entrada_centavos", nullable = false)
    private long ofEntradaCentavos;

    @Column(name = "of_retirada_centavos", nullable = false)
    private long ofRetiradaCentavos;

    @Column(name = "of_sincronizado_em")
    private Instant ofSincronizadoEm;

    @Column(name = "of_sync_slot", nullable = false)
    private long ofSyncSlot;

    @Column(name = "of_logo", length = 240)
    private String ofLogo;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm = Instant.now();

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getBanco() {
        return banco;
    }

    public void setBanco(String banco) {
        this.banco = banco;
    }

    public String getAgencia() {
        return agencia;
    }

    public void setAgencia(String agencia) {
        this.agencia = agencia;
    }

    public String getNumero() {
        return numero;
    }

    public void setNumero(String numero) {
        this.numero = numero;
    }

    public String getPix() {
        return pix;
    }

    public void setPix(String pix) {
        this.pix = pix;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }

    public boolean isOpenFinance() {
        return ofItemId != null && !ofItemId.isBlank();
    }

    public String getOfItemId() {
        return ofItemId;
    }

    public void setOfItemId(String ofItemId) {
        this.ofItemId = ofItemId;
    }

    public String getOfAccountId() {
        return ofAccountId;
    }

    public void setOfAccountId(String ofAccountId) {
        this.ofAccountId = ofAccountId;
    }

    public long getOfSaldoCentavos() {
        return ofSaldoCentavos;
    }

    public void setOfSaldoCentavos(long ofSaldoCentavos) {
        this.ofSaldoCentavos = ofSaldoCentavos;
    }

    public long getOfEntradaCentavos() {
        return ofEntradaCentavos;
    }

    public void setOfEntradaCentavos(long ofEntradaCentavos) {
        this.ofEntradaCentavos = ofEntradaCentavos;
    }

    public long getOfRetiradaCentavos() {
        return ofRetiradaCentavos;
    }

    public void setOfRetiradaCentavos(long ofRetiradaCentavos) {
        this.ofRetiradaCentavos = ofRetiradaCentavos;
    }

    public Instant getOfSincronizadoEm() {
        return ofSincronizadoEm;
    }

    public void setOfSincronizadoEm(Instant ofSincronizadoEm) {
        this.ofSincronizadoEm = ofSincronizadoEm;
    }

    public long getOfSyncSlot() {
        return ofSyncSlot;
    }

    public void setOfSyncSlot(long ofSyncSlot) {
        this.ofSyncSlot = ofSyncSlot;
    }

    public String getOfLogo() {
        return ofLogo;
    }

    public void setOfLogo(String ofLogo) {
        this.ofLogo = ofLogo;
    }

    public String getLogoBanco() {
        return br.com.harmonia.openfinance.BancoMarca.dataUri(banco);
    }

    public String getCorBanco() {
        return br.com.harmonia.openfinance.BancoMarca.cor(banco);
    }

    public String getAgenciaExibicao() {
        return agencia == null || agencia.isBlank() ? "—" : agencia.strip();
    }

    public String getContaMascarada() {
        String d = numero == null ? "" : numero.replaceAll("\\D", "");
        if (d.isEmpty()) {
            return "—";
        }
        String ult = d.length() <= 3 ? d : d.substring(d.length() - 3);
        return "***" + ult;
    }

    public String getResumo() {
        StringBuilder b = new StringBuilder(nome);
        if (banco != null && !banco.isBlank()) {
            b.append(" · ").append(banco);
        }
        if (agencia != null && !agencia.isBlank() && numero != null && !numero.isBlank()) {
            b.append(" · ag ").append(agencia).append(" cc ").append(numero);
        }
        return b.toString();
    }
}
