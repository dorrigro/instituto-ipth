package br.com.harmonia.service;

import br.com.harmonia.domain.FichaAnexo;
import br.com.harmonia.domain.FichaRegistro;
import br.com.harmonia.domain.Paciente;
import br.com.harmonia.domain.Papel;
import br.com.harmonia.domain.TipoFicha;
import br.com.harmonia.domain.Usuario;
import br.com.harmonia.repo.FichaAnexoRepository;
import br.com.harmonia.repo.FichaNotaRepository;
import br.com.harmonia.repo.FichaRegistroRepository;
import br.com.harmonia.repo.PacienteRepository;
import br.com.harmonia.repo.UsuarioRepository;
import br.com.harmonia.security.CofreClinico;
import br.com.harmonia.security.SessaoAtual;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class FichaPacienteService {

    public static final int MAX_ARQUIVOS = 30;
    public static final int MAX_IMAGENS = 40;
    public static final int MAX_DOC_BYTES = 8 * 1024 * 1024;
    public static final int MAX_IMG_BYTES = 2 * 1024 * 1024;

    private final FichaNotaRepository notas;
    private final FichaRegistroRepository registroRepo;
    private final FichaAnexoRepository anexos;
    private final PacienteRepository pacientes;
    private final UsuarioRepository usuarios;
    private final CofreClinico cofre;
    private final SessaoAtual sessao;
    private final AuditoriaService auditoria;
    private final Path pasta;

    public FichaPacienteService(FichaNotaRepository notas, FichaRegistroRepository registros, FichaAnexoRepository anexos,
                                PacienteRepository pacientes, UsuarioRepository usuarios, CofreClinico cofre,
                                SessaoAtual sessao, AuditoriaService auditoria) {
        this.notas = notas;
        this.registroRepo = registros;
        this.anexos = anexos;
        this.pacientes = pacientes;
        this.usuarios = usuarios;
        this.cofre = cofre;
        this.sessao = sessao;
        this.auditoria = auditoria;
        this.pasta = Path.of(System.getProperty("user.dir"), "data", "fichas");
    }

    public List<FichaRegistro> registros(Long pacienteId, TipoFicha tipo) {
        sessao.obrigatorio();
        paciente(pacienteId);
        return registroRepo.findByPacienteAndTipo(pacienteId, tipo);
    }

    public FichaRegistro abrir(Long pacienteId, Long registroId) {
        terapeuta();
        paciente(pacienteId);
        return registroRepo.findByIdAndPaciente(registroId, pacienteId).orElseThrow(RecursoNaoEncontrado::new);
    }

    public String html(FichaRegistro r, Long pacienteId) {
        return HtmlClinico.limpar(cofre.decifrar(r.getHtmlCifra()), prefixoImg(pacienteId));
    }

    @Transactional
    public void gravarNota(Long pacienteId, Long registroId, String html, TipoFicha tipo, java.time.LocalDate data) {
        Usuario eu = terapeuta();
        if (registroId != null) {
            FichaRegistro r = registroRepo.findByIdAndPaciente(registroId, pacienteId).orElseThrow(RecursoNaoEncontrado::new);
            if (tipo == null) {
                throw new NegocioException("Selecione se é terapia ou constelação.");
            }
            if (data == null) {
                throw new NegocioException("Informe a data.");
            }
            String limpo = HtmlClinico.limpar(html, prefixoImg(pacienteId));
            r.setTipo(tipo);
            r.setDataEvento(data);
            r.setHtmlCifra(cofre.cifrar(limpo.isBlank() ? " " : limpo));
            r.setAtualizadoEm(Instant.now());
            registroRepo.save(r);
            auditoria.registrar(eu, "FICHA_REGISTRO", "PACIENTE", String.valueOf(pacienteId), sessao.ip(), tipo.name());
            return;
        }
        criarRegistro(eu, pacienteId, tipo, data, null, html);
    }

    @Transactional
    public void adicionarRegistro(Long pacienteId, TipoFicha tipo, java.time.LocalDate data, Long terapeutaId) {
        criarRegistro(autorClinico(), pacienteId, tipo, data, terapeutaId, " ");
    }

    private void criarRegistro(Usuario eu, Long pacienteId, TipoFicha tipo, java.time.LocalDate data, Long terapeutaId, String html) {
        Paciente p = paciente(pacienteId);
        if (tipo == null) {
            throw new NegocioException("Selecione se é terapia ou constelação.");
        }
        if (data == null) {
            throw new NegocioException("Informe a data.");
        }
        Usuario tera = eu.getPapel() == Papel.TERAPEUTA ? eu : resolverTerapeuta(terapeutaId, p);
        String limpo = HtmlClinico.limpar(html, prefixoImg(pacienteId));
        FichaRegistro r = new FichaRegistro();
        r.setPaciente(p);
        r.setTipo(tipo);
        r.setDataEvento(data);
        r.setTerapeuta(tera);
        r.setHtmlCifra(cofre.cifrar(limpo.isBlank() ? " " : limpo));
        Instant agora = Instant.now();
        r.setAtualizadoEm(agora);
        registroRepo.save(r);
        auditoria.registrar(eu, "FICHA_REGISTRO", "PACIENTE", String.valueOf(pacienteId), sessao.ip(), tipo.name());
    }

    private Usuario resolverTerapeuta(Long terapeutaId, Paciente p) {
        if (terapeutaId != null) {
            Usuario t = usuarios.findById(terapeutaId).orElseThrow(RecursoNaoEncontrado::new);
            if (t.getPapel() != Papel.TERAPEUTA) {
                throw new NegocioException("Terapeuta inválido.");
            }
            return t;
        }
        if (p.getTerapeuta() != null) {
            return p.getTerapeuta();
        }
        throw new NegocioException("Selecione o terapeuta.");
    }

    public List<AnexoVm> arquivos(Long pacienteId) {
        terapeuta();
        paciente(pacienteId);
        List<AnexoVm> lista = new ArrayList<>();
        for (FichaAnexo a : anexos.findByPacienteIdAndTipoOrderByCriadoEmDesc(pacienteId, FichaAnexo.Tipo.ARQUIVO)) {
            AnexoVm v = new AnexoVm();
            v.setId(a.getId());
            v.setNome(a.getNomeOriginal());
            v.setExt(a.getExtensao());
            v.setTamanho(a.getTamanhoTxt());
            v.setQuando(a.getCriadoLocal());
            v.setPdf("pdf".equals(a.getExtensao()));
            v.setTxt("txt".equals(a.getExtensao()));
            v.setDoc("doc".equals(a.getExtensao()) || "docx".equals(a.getExtensao()));
            if (v.isTxt()) {
                try {
                    byte[] d = cofre.decifrarBytes(Files.readAllBytes(caminho(a.getArquivoId())));
                    String t = new String(d, java.nio.charset.StandardCharsets.UTF_8).replace('\u0000', ' ').strip();
                    v.setPreview(t.length() > 320 ? t.substring(0, 320) + "…" : t);
                } catch (Exception ignored) {
                    v.setPreview("");
                }
            }
            lista.add(v);
        }
        return lista;
    }

    @Transactional
    public FichaAnexo salvarArquivo(Long pacienteId, String nome, byte[] dados) {
        return salvar(pacienteId, nome, dados, FichaAnexo.Tipo.ARQUIVO, MAX_DOC_BYTES, MAX_ARQUIVOS);
    }

    @Transactional
    public FichaAnexo salvarImagem(Long pacienteId, String nome, byte[] dados) {
        return salvar(pacienteId, nome, dados, FichaAnexo.Tipo.IMAGEM, MAX_IMG_BYTES, MAX_IMAGENS);
    }

    public byte[] baixar(Long pacienteId, Long anexoId) {
        terapeuta();
        paciente(pacienteId);
        FichaAnexo a = anexos.findByIdAndPacienteId(anexoId, pacienteId).orElseThrow(RecursoNaoEncontrado::new);
        try {
            byte[] cif = Files.readAllBytes(caminho(a.getArquivoId()));
            return cofre.decifrarBytes(cif);
        } catch (IOException e) {
            throw new RecursoNaoEncontrado();
        }
    }

    public FichaAnexo meta(Long pacienteId, Long anexoId) {
        terapeuta();
        paciente(pacienteId);
        return anexos.findByIdAndPacienteId(anexoId, pacienteId).orElseThrow(RecursoNaoEncontrado::new);
    }

    @Transactional
    public void excluirArquivo(Long pacienteId, Long anexoId) {
        Usuario eu = terapeuta();
        paciente(pacienteId);
        FichaAnexo a = anexos.findByIdAndPacienteId(anexoId, pacienteId).orElseThrow(RecursoNaoEncontrado::new);
        apagarDisco(a.getArquivoId());
        anexos.delete(a);
        auditoria.registrar(eu, "FICHA_ARQUIVO_EXCLUIR", "PACIENTE", String.valueOf(pacienteId), sessao.ip(), a.getNomeOriginal());
    }

    @Transactional
    public void excluirDoPaciente(Long pacienteId) {
        for (FichaAnexo a : anexos.findByPacienteId(pacienteId)) {
            apagarDisco(a.getArquivoId());
        }
        anexos.deleteByPacienteId(pacienteId);
        notas.deleteByPacienteId(pacienteId);
        registroRepo.deleteByPacienteId(pacienteId);
    }

    private FichaAnexo salvar(Long pacienteId, String nome, byte[] dados, FichaAnexo.Tipo tipo, int maxBytes, int maxQtd) {
        Usuario eu = terapeuta();
        Paciente p = paciente(pacienteId);
        if (dados == null || dados.length == 0) {
            throw new NegocioException("Arquivo vazio.");
        }
        if (dados.length > maxBytes) {
            throw new NegocioException("Arquivo excede o tamanho permitido.");
        }
        if (anexos.countByPacienteIdAndTipo(pacienteId, tipo) >= maxQtd) {
            throw new NegocioException("Limite de arquivos desta ficha atingido.");
        }
        TipoArquivoClinico.Detectado d = tipo == FichaAnexo.Tipo.IMAGEM
                ? TipoArquivoClinico.imagem(dados)
                : TipoArquivoClinico.documento(dados, nome);
        String id = UUID.randomUUID().toString().replace("-", "");
        try {
            Files.createDirectories(pasta);
            Files.write(caminho(id), cofre.cifrarBytes(dados));
        } catch (IOException e) {
            throw new IllegalStateException("Não foi possível guardar o arquivo.");
        }
        FichaAnexo a = new FichaAnexo();
        a.setPaciente(p);
        a.setTipo(tipo);
        a.setNomeOriginal(nomeSeguro(nome, d.extensao()));
        a.setMime(d.mime());
        a.setTamanho(dados.length);
        a.setArquivoId(id);
        a.setCriadoPor(eu);
        anexos.save(a);
        auditoria.registrar(eu, "FICHA_ARQUIVO", "PACIENTE", String.valueOf(pacienteId), sessao.ip(), a.getNomeOriginal());
        return a;
    }

    private Paciente paciente(Long id) {
        return pacientes.findComTerapeuta(id).orElseThrow(RecursoNaoEncontrado::new);
    }

    private Usuario terapeuta() {
        Usuario eu = sessao.obrigatorio();
        if (eu.getPapel() != Papel.TERAPEUTA) {
            throw new AcessoNegado();
        }
        return eu;
    }

    private Usuario autorClinico() {
        Usuario eu = sessao.obrigatorio();
        if (eu.getPapel() != Papel.ADMINISTRADOR && eu.getPapel() != Papel.RECEPCAO && eu.getPapel() != Papel.TERAPEUTA) {
            throw new AcessoNegado();
        }
        return eu;
    }

    private Path caminho(String arquivoId) {
        return pasta.resolve(arquivoId + ".bin");
    }

    private void apagarDisco(String arquivoId) {
        try {
            Files.deleteIfExists(caminho(arquivoId));
        } catch (IOException ignored) {
            // melhor esforço
        }
    }

    private static String prefixoImg(Long pacienteId) {
        return "/pacientes/" + pacienteId + "/fichas/arquivos/";
    }

    private static String nomeSeguro(String nome, String ext) {
        String n = nome == null ? "arquivo" : nome.replace('\\', '/');
        int barra = n.lastIndexOf('/');
        if (barra >= 0) {
            n = n.substring(barra + 1);
        }
        n = n.replaceAll("[^A-Za-z0-9._\\- áéíóúâêôãõçÁÉÍÓÚÂÊÔÃÕÇ]", "_").strip();
        if (n.length() > 160) {
            n = n.substring(0, 160);
        }
        if (n.isBlank()) {
            n = "arquivo." + ext;
        }
        return n;
    }

    public static class AnexoVm {
        private Long id;
        private String nome;
        private String ext;
        private String tamanho;
        private java.time.LocalDateTime quando;
        private String preview;
        private boolean pdf;
        private boolean txt;
        private boolean doc;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getNome() { return nome; }
        public void setNome(String nome) { this.nome = nome; }
        public String getExt() { return ext; }
        public void setExt(String ext) { this.ext = ext; }
        public String getTamanho() { return tamanho; }
        public void setTamanho(String tamanho) { this.tamanho = tamanho; }
        public java.time.LocalDateTime getQuando() { return quando; }
        public void setQuando(java.time.LocalDateTime quando) { this.quando = quando; }
        public String getPreview() { return preview; }
        public void setPreview(String preview) { this.preview = preview; }
        public boolean isPdf() { return pdf; }
        public void setPdf(boolean pdf) { this.pdf = pdf; }
        public boolean isTxt() { return txt; }
        public void setTxt(boolean txt) { this.txt = txt; }
        public boolean isDoc() { return doc; }
        public void setDoc(boolean doc) { this.doc = doc; }
    }
}
