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

    public String getLogoBanco() {
        return BancoMarca.dataUri(banco);
    }

    public String getCorBanco() {
        return BancoMarca.cor(banco);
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
