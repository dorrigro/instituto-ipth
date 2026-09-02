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

@Entity
@Table(name = "fichas_anexos")
public class FichaAnexo {

    public enum Tipo {
        IMAGEM, ARQUIVO
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "paciente_id", nullable = false)
    private Paciente paciente;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Tipo tipo;

    @Column(name = "nome_original", nullable = false, length = 180)
    private String nomeOriginal;

    @Column(nullable = false, length = 80)
    private String mime;

    @Column(nullable = false)
    private int tamanho;

    @Column(name = "arquivo_id", nullable = false, unique = true, length = 40)
    private String arquivoId;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm = Instant.now();

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "criado_por", nullable = false)
    private Usuario criadoPor;

    public Long getId() {
        return id;
    }

    public Paciente getPaciente() {
        return paciente;
    }

    public void setPaciente(Paciente paciente) {
        this.paciente = paciente;
    }

    public Tipo getTipo() {
        return tipo;
    }

    public void setTipo(Tipo tipo) {
        this.tipo = tipo;
    }

    public String getNomeOriginal() {
        return nomeOriginal;
    }

    public void setNomeOriginal(String nomeOriginal) {
        this.nomeOriginal = nomeOriginal;
    }

    public String getMime() {
        return mime;
    }

    public void setMime(String mime) {
        this.mime = mime;
    }

    public int getTamanho() {
        return tamanho;
    }

    public void setTamanho(int tamanho) {
        this.tamanho = tamanho;
    }

    public String getArquivoId() {
        return arquivoId;
    }

    public void setArquivoId(String arquivoId) {
        this.arquivoId = arquivoId;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public java.time.LocalDateTime getCriadoLocal() {
        return criadoEm == null ? null : java.time.LocalDateTime.ofInstant(criadoEm, java.time.ZoneId.of("America/Sao_Paulo"));
    }

    public Usuario getCriadoPor() {
        return criadoPor;
    }

    public void setCriadoPor(Usuario criadoPor) {
        this.criadoPor = criadoPor;
    }

    public String getExtensao() {
        String n = nomeOriginal == null ? "" : nomeOriginal;
        int i = n.lastIndexOf('.');
        return i < 0 ? "" : n.substring(i + 1).toLowerCase();
    }

    public String getTamanhoTxt() {
        if (tamanho < 1024) {
            return tamanho + " B";
        }
        return String.format("%.1f KB", tamanho / 1024.0);
    }
}
