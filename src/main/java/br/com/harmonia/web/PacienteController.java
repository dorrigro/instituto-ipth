package br.com.harmonia.web;

import br.com.harmonia.domain.Paciente;
import br.com.harmonia.domain.Papel;
import br.com.harmonia.domain.Sessao;
import br.com.harmonia.domain.StatusPaciente;
import br.com.harmonia.domain.TipoFicha;
import br.com.harmonia.domain.MetodoPagamento;
import br.com.harmonia.security.SessaoAtual;
import br.com.harmonia.service.AgendaService;
import br.com.harmonia.service.CobrancaService;
import br.com.harmonia.service.PacienteService;
import br.com.harmonia.service.ProntuarioService;
import br.com.harmonia.service.UsuarioService;
import br.com.harmonia.service.FichaPacienteService;
import br.com.harmonia.service.HtmlClinico;
import br.com.harmonia.service.NegocioException;
import br.com.harmonia.service.RecursoNaoEncontrado;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Controller
@RequestMapping("/pacientes")
public class PacienteController {

    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
    private static final DateTimeFormatter FMT_DT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter FMT_D = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final PacienteService service;
    private final UsuarioService usuarios;
    private final AgendaService agenda;
    private final ProntuarioService prontuario;
    private final FichaPacienteService fichasPaciente;
    private final CobrancaService cobrancas;
    private final SessaoAtual sessao;

    public PacienteController(PacienteService service, UsuarioService usuarios, AgendaService agenda,
                              ProntuarioService prontuario, FichaPacienteService fichasPaciente,
                              CobrancaService cobrancas, SessaoAtual sessao) {
        this.service = service;
        this.usuarios = usuarios;
        this.agenda = agenda;
        this.prontuario = prontuario;
        this.fichasPaciente = fichasPaciente;
        this.cobrancas = cobrancas;
        this.sessao = sessao;
    }

    @GetMapping
    public String lista(@RequestParam(required = false) String q, Model model) {
        List<Paciente> lista = service.listar(q);
        List<PacienteVm> vms = new ArrayList<>();
        for (Paciente p : lista) {
            vms.add(vm(p));
        }
        model.addAttribute("itens", vms);
        model.addAttribute("q", q == null ? "" : q);
        model.addAttribute("titulo", "Pacientes");
        model.addAttribute("podeEditar", sessao.umDe(Papel.ADMINISTRADOR, Papel.RECEPCAO));
        return "pacientes/lista";
    }

    @GetMapping("/novo")
    public String novo(Model model) {
        if (!sessao.umDe(Papel.ADMINISTRADOR, Papel.RECEPCAO)) {
            return "redirect:/negado";
        }
        model.addAttribute("titulo", "Novo paciente");
        model.addAttribute("item", null);
        model.addAttribute("terapeutas", usuarios.terapeutas());
        model.addAttribute("status", StatusPaciente.values());
        model.addAttribute("podeEditar", true);
        model.addAttribute("metodosRecepcao", MetodoPagamento.daRecepcao());
        return "pacientes/form";
    }

    @GetMapping("/{id}")
    public String editar(@PathVariable Long id, Model model) {
        Paciente p = service.visivel(id);
        model.addAttribute("titulo", "Paciente");
        model.addAttribute("item", p);
        model.addAttribute("cpf", service.cpfParaFormulario(p));
        model.addAttribute("telefone", service.telefone(p));
        model.addAttribute("email", service.email(p));
        model.addAttribute("terapeutas", usuarios.terapeutas());
        model.addAttribute("status", StatusPaciente.values());
        model.addAttribute("podeEditar", sessao.umDe(Papel.ADMINISTRADOR, Papel.RECEPCAO));
        model.addAttribute("isTer", sessao.tem(Papel.TERAPEUTA));
        model.addAttribute("podeHistorico", sessao.umDe(Papel.ADMINISTRADOR, Papel.RECEPCAO, Papel.TERAPEUTA));
        model.addAttribute("hoje", LocalDate.now(ZONE));
        model.addAttribute("metodosRecepcao", MetodoPagamento.daRecepcao());
        if (sessao.umDe(Papel.ADMINISTRADOR, Papel.RECEPCAO)) {
            model.addAttribute("cobrancas", cobrancas.doPaciente(id));
            model.addAttribute("urlPagamentoBase", cobrancas.urlBasePublica());
        }
        boolean podeAbrir = sessao.tem(Papel.TERAPEUTA);
        model.addAttribute("terapias", historicoTerapias(id, podeAbrir));
        model.addAttribute("constelacoes", historicoConstelacoes(id, podeAbrir));
        model.addAttribute("resumo", resumoProntuario(id, podeAbrir));
        return "pacientes/form";
    }

    @PostMapping("/{id}/historico")
    public String adicionarHistorico(@PathVariable Long id,
                                     @RequestParam TipoFicha tipo,
                                     @RequestParam LocalDate data,
                                     @RequestParam(required = false) Long terapeutaId,
                                     RedirectAttributes ra) {
        service.visivel(id);
        fichasPaciente.adicionarRegistro(id, tipo, data, terapeutaId);
        ra.addFlashAttribute("ok", tipo == TipoFicha.CONSTELACAO ? "Constelação registrada." : "Terapia registrada.");
        return "redirect:/pacientes/" + id;
    }

    @GetMapping("/{id}/fichas")
    public String fichas(@PathVariable Long id, Model model) {
        return telaFichas(id, null, model);
    }

    @GetMapping("/{id}/fichas/{registroId:\\d+}")
    public String fichaRegistro(@PathVariable Long id, @PathVariable Long registroId, Model model) {
        return telaFichas(id, registroId, model);
    }

    private String telaFichas(Long id, Long registroId, Model model) {
        if (sessao.obrigatorio().getPapel() != Papel.TERAPEUTA) {
            return "redirect:/negado";
        }
        Paciente p = service.visivel(id);
        List<FichaVm> fichas = new ArrayList<>();
        for (Sessao s : agenda.doPaciente(id)) {
            FichaVm f = new FichaVm();
            f.id = s.getId();
            f.quando = s.getInicioLocal();
            f.terapeuta = s.getTerapeuta().getNomeCompleto();
            f.status = s.getStatus().getRotulo();
            f.temSessao = prontuario.temFicha(s.getId());
            f.temConstelacao = prontuario.temConstelacao(s.getId());
            fichas.add(f);
        }
        LocalDate hoje = LocalDate.now(ZONE);
        model.addAttribute("titulo", "Fichas");
        model.addAttribute("paciente", p);
        model.addAttribute("fichas", fichas);
        model.addAttribute("hoje", hoje);
        model.addAttribute("anexos", fichasPaciente.arquivos(id));
        model.addAttribute("consulta", registroId != null);
        if (registroId != null) {
            var r = fichasPaciente.abrir(id, registroId);
            model.addAttribute("registroId", r.getId());
            model.addAttribute("notaHtml", fichasPaciente.html(r, id));
            model.addAttribute("tipo", r.getTipo());
            model.addAttribute("dataEvento", r.getDataEvento());
            model.addAttribute("alteradoEm", r.getAtualizadoLocal());
        } else {
            model.addAttribute("notaHtml", "");
            model.addAttribute("tipo", TipoFicha.TERAPIA);
            model.addAttribute("dataEvento", hoje);
        }
        return "pacientes/fichas";
    }

    @PostMapping("/{id}/fichas/nota")
    public String gravarNota(@PathVariable Long id,
                             @RequestParam(required = false) Long registroId,
                             @RequestParam String html,
                             @RequestParam TipoFicha tipo, @RequestParam LocalDate data,
                             RedirectAttributes ra) {
        if (registroId != null) {
            throw new NegocioException("O registro da evolução clínica não pode ser alterado.");
        }
        fichasPaciente.gravarNota(id, null, html, tipo, data);
        ra.addFlashAttribute("ok", tipo == TipoFicha.CONSTELACAO ? "Constelação registrada." : "Terapia registrada.");
        return "redirect:/pacientes/" + id;
    }

    @PostMapping("/{id}/fichas/arquivos")
    public String enviarArquivo(@PathVariable Long id, @RequestParam("arquivo") MultipartFile arquivo,
                                RedirectAttributes ra) throws IOException {
        if (arquivo == null || arquivo.isEmpty()) {
            throw new NegocioException("Escolha um arquivo PDF, TXT, DOC ou DOCX.");
        }
        fichasPaciente.salvarArquivo(id, arquivo.getOriginalFilename(), arquivo.getBytes());
        ra.addFlashAttribute("ok", "Arquivo anexado à ficha.");
        return "redirect:/pacientes/" + id + "/fichas";
    }

    @PostMapping("/{id}/fichas/imagens")
    @ResponseBody
    public ResponseEntity<java.util.Map<String, String>> enviarImagem(@PathVariable Long id,
                                                                      @RequestParam("arquivo") MultipartFile arquivo)
            throws IOException {
        try {
            if (arquivo == null || arquivo.isEmpty()) {
                throw new NegocioException("Escolha uma imagem.");
            }
            var a = fichasPaciente.salvarImagem(id, arquivo.getOriginalFilename(), arquivo.getBytes());
            return ResponseEntity.ok(java.util.Map.of("url", "/pacientes/" + id + "/fichas/arquivos/" + a.getId()));
        } catch (NegocioException e) {
            return ResponseEntity.badRequest().body(java.util.Map.of("erro", e.getMessage()));
        }
    }

    @GetMapping("/{id}/fichas/arquivos/{arquivoId}")
    public ResponseEntity<byte[]> abrirArquivo(@PathVariable Long id, @PathVariable Long arquivoId) {
        var meta = fichasPaciente.meta(id, arquivoId);
        byte[] dados = fichasPaciente.baixar(id, arquivoId);
        String ext = meta.getExtensao() == null ? "" : meta.getExtensao();
        boolean inline = "pdf".equals(ext) || "jpg".equals(ext) || "png".equals(ext) || "webp".equals(ext);
        String nome = "anexo-" + arquivoId + "." + ext;
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, meta.getMime())
                .header(HttpHeaders.CONTENT_DISPOSITION, (inline ? "inline" : "attachment") + "; filename=\"" + nome + "\"")
                .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
                .header("X-Content-Type-Options", "nosniff")
                .body(dados);
    }

    @PostMapping("/{id}/fichas/arquivos/{arquivoId}/excluir")
    public String excluirArquivo(@PathVariable Long id, @PathVariable Long arquivoId, RedirectAttributes ra) {
        fichasPaciente.excluirArquivo(id, arquivoId);
        ra.addFlashAttribute("ok", "Arquivo removido.");
        return "redirect:/pacientes/" + id + "/fichas";
    }

    @PostMapping
    public String salvar(@RequestParam(required = false) Long id,
                         @RequestParam String nome,
                         @RequestParam String cpf,
                         @RequestParam(required = false) String telefone,
                         @RequestParam(required = false) String email,
                         @RequestParam(required = false) LocalDate nascimento,
                         @RequestParam(required = false) Long terapeutaId,
                         @RequestParam(required = false) String obs,
                         @RequestParam(required = false) StatusPaciente status,
                         @RequestParam(required = false) MetodoPagamento metodoPagamento,
                         @RequestParam(required = false) String valorSessao,
                         RedirectAttributes ra) {
        Paciente p = service.salvar(id, nome, cpf, telefone, email, nascimento, terapeutaId, obs, status,
                metodoPagamento, valorSessao);
        ra.addFlashAttribute("ok", "Paciente registrado com sigilo.");
        return "redirect:/pacientes/" + p.getId();
    }

    @PostMapping("/{id}/cobrancas")
    public String gerarCobranca(@PathVariable Long id,
                                @RequestParam String valor,
                                @RequestParam int parcelas,
                                @RequestParam MetodoPagamento metodo,
                                @RequestParam(required = false) String descricao,
                                RedirectAttributes ra) {
        var c = cobrancas.gerar(id, null, valor, parcelas, descricao, metodo);
        ra.addFlashAttribute("linkCobranca", cobrancas.urlPublica(c.getToken()));
        return "redirect:/pacientes/" + id;
    }

    @PostMapping("/{id}/cobrancas/{cobrancaId}/confirmar")
    public String confirmarCobranca(@PathVariable Long id, @PathVariable Long cobrancaId, RedirectAttributes ra) {
        exigirCobrancaDoPaciente(id, cobrancaId);
        cobrancas.confirmar(cobrancaId);
        ra.addFlashAttribute("ok", "Pagamento confirmado.");
        return "redirect:/pacientes/" + id;
    }

    @PostMapping("/{id}/cobrancas/{cobrancaId}/cancelar")
    public String cancelarCobranca(@PathVariable Long id, @PathVariable Long cobrancaId, RedirectAttributes ra) {
        exigirCobrancaDoPaciente(id, cobrancaId);
        cobrancas.cancelar(cobrancaId);
        ra.addFlashAttribute("ok", "Cobrança cancelada.");
        return "redirect:/pacientes/" + id;
    }

    @PostMapping("/{id}/excluir")
    public String excluir(@PathVariable Long id, RedirectAttributes ra) {
        service.excluir(id);
        ra.addFlashAttribute("ok", "Paciente excluído.");
        return "redirect:/pacientes";
    }

    private void exigirCobrancaDoPaciente(Long pacienteId, Long cobrancaId) {
        var c = cobrancas.visivel(cobrancaId);
        if (c.getPaciente() == null || !pacienteId.equals(c.getPaciente().getId())) {
            throw new RecursoNaoEncontrado();
        }
    }

    private PacienteVm vm(Paciente p) {
        PacienteVm v = new PacienteVm();
        v.id = p.getId();
        v.nome = p.getNomeCompleto();
        v.cpf = service.cpf(p);
        v.status = p.getStatus().name();
        v.terapeuta = p.getTerapeuta() == null ? "—" : p.getTerapeuta().getNomeCompleto();
        return v;
    }

    private List<HistoricoVm> historicoTerapias(Long pacienteId, boolean podeAbrir) {
        List<HistoricoVm> out = new ArrayList<>();
        for (Sessao s : agenda.doPaciente(pacienteId)) {
            HistoricoVm h = new HistoricoVm();
            LocalDateTime ini = s.getInicioLocal();
            h.ordem = ini == null ? LocalDate.MIN : ini.toLocalDate();
            h.quando = ini == null ? "—" : ini.format(FMT_DT);
            h.terapeuta = s.getTerapeuta() == null ? "—" : s.getTerapeuta().getNomeCompleto();
            h.detalhe = s.getTipo() + " · " + s.getStatus().getRotulo();
            h.alterado = textoAlterado(prontuario.atualizadoDaSessao(s.getId()));
            if (podeAbrir) {
                h.href = "/prontuario/" + s.getId() + "?consulta=1";
            }
            out.add(h);
        }
        for (var r : fichasPaciente.registros(pacienteId, TipoFicha.TERAPIA)) {
            HistoricoVm h = new HistoricoVm();
            h.ordem = r.getDataEvento();
            h.quando = r.getDataEvento() == null ? "—" : r.getDataEvento().format(FMT_D);
            h.terapeuta = r.getTerapeuta() == null ? "—" : r.getTerapeuta().getNomeCompleto();
            h.detalhe = "Prontuário";
            h.alterado = textoAlterado(r.getAtualizadoEm());
            if (podeAbrir) {
                h.href = "/pacientes/" + pacienteId + "/fichas/" + r.getId();
            }
            out.add(h);
        }
        out.sort(Comparator.comparing((HistoricoVm x) -> x.ordem == null ? LocalDate.MIN : x.ordem).reversed());
        return out;
    }

    private List<HistoricoVm> historicoConstelacoes(Long pacienteId, boolean podeAbrir) {
        List<HistoricoVm> out = new ArrayList<>();
        for (var c : prontuario.doPaciente(pacienteId)) {
            HistoricoVm h = new HistoricoVm();
            h.ordem = c.getDataEvento();
            h.quando = c.getDataEvento() == null ? "—" : c.getDataEvento().format(FMT_D);
            h.terapeuta = c.getTerapeuta() == null ? "—" : c.getTerapeuta().getNomeCompleto();
            h.detalhe = "Sessão";
            h.alterado = textoAlterado(c.getAtualizadoEm());
            if (podeAbrir && c.getSessao() != null) {
                h.href = "/prontuario/" + c.getSessao().getId() + "?consulta=1";
            }
            out.add(h);
        }
        for (var r : fichasPaciente.registros(pacienteId, TipoFicha.CONSTELACAO)) {
            HistoricoVm h = new HistoricoVm();
            h.ordem = r.getDataEvento();
            h.quando = r.getDataEvento() == null ? "—" : r.getDataEvento().format(FMT_D);
            h.terapeuta = r.getTerapeuta() == null ? "—" : r.getTerapeuta().getNomeCompleto();
            h.detalhe = "Prontuário";
            h.alterado = textoAlterado(r.getAtualizadoEm());
            if (podeAbrir) {
                h.href = "/pacientes/" + pacienteId + "/fichas/" + r.getId();
            }
            out.add(h);
        }
        out.sort(Comparator.comparing((HistoricoVm x) -> x.ordem == null ? LocalDate.MIN : x.ordem).reversed());
        return out;
    }

    private List<HistoricoVm> resumoProntuario(Long pacienteId, boolean lerFicha) {
        List<HistoricoVm> out = new ArrayList<>();
        for (Sessao s : agenda.doPaciente(pacienteId)) {
            HistoricoVm h = new HistoricoVm();
            LocalDateTime ini = s.getInicioLocal();
            h.ordem = ini == null ? LocalDate.MIN : ini.toLocalDate();
            h.quando = ini == null ? "—" : ini.format(FMT_DT);
            h.terapeuta = s.getTerapeuta() == null ? "—" : s.getTerapeuta().getNomeCompleto();
            h.tipo = "Terapia";
            h.alterado = textoAlterado(prontuario.atualizadoDaSessao(s.getId()));
            if (lerFicha) {
                h.href = "/prontuario/" + s.getId() + "?consulta=1";
                h.trecho = HtmlClinico.textoPlano(prontuario.textoSessao(s.getId()), 100_000);
            }
            out.add(h);
        }
        for (var r : fichasPaciente.registros(pacienteId, TipoFicha.TERAPIA)) {
            HistoricoVm h = itemRegistro(pacienteId, r, "Terapia", lerFicha);
            out.add(h);
        }
        for (var c : prontuario.doPaciente(pacienteId)) {
            HistoricoVm h = new HistoricoVm();
            h.ordem = c.getDataEvento();
            h.quando = c.getDataEvento() == null ? "—" : c.getDataEvento().format(FMT_D);
            h.terapeuta = c.getTerapeuta() == null ? "—" : c.getTerapeuta().getNomeCompleto();
            h.tipo = "Constelação";
            h.alterado = textoAlterado(c.getAtualizadoEm());
            if (lerFicha) {
                if (c.getSessao() != null) {
                    h.href = "/prontuario/" + c.getSessao().getId() + "?consulta=1";
                }
                h.trecho = HtmlClinico.textoPlano(prontuario.textoConstelacao(c), 100_000);
            }
            out.add(h);
        }
        for (var r : fichasPaciente.registros(pacienteId, TipoFicha.CONSTELACAO)) {
            out.add(itemRegistro(pacienteId, r, "Constelação", lerFicha));
        }
        out.sort(Comparator.comparing((HistoricoVm x) -> x.ordem == null ? LocalDate.MIN : x.ordem).reversed());
        return out;
    }

    private HistoricoVm itemRegistro(Long pacienteId, br.com.harmonia.domain.FichaRegistro r, String tipo, boolean lerFicha) {
        HistoricoVm h = new HistoricoVm();
        h.ordem = r.getDataEvento();
        h.quando = r.getDataEvento() == null ? "—" : r.getDataEvento().format(FMT_D);
        h.terapeuta = r.getTerapeuta() == null ? "—" : r.getTerapeuta().getNomeCompleto();
        h.tipo = tipo;
        h.alterado = textoAlterado(r.getAtualizadoEm());
        if (lerFicha) {
            h.href = "/pacientes/" + pacienteId + "/fichas/" + r.getId();
            h.corpoHtml = fichasPaciente.html(r, pacienteId);
            h.trecho = HtmlClinico.textoPlano(h.corpoHtml, 100_000);
        }
        return h;
    }

    private static String textoAlterado(Instant quando) {
        if (quando == null) {
            return "—";
        }
        return LocalDateTime.ofInstant(quando, ZONE).format(FMT_DT);
    }

    public static class PacienteVm {
        public Long id;
        public String nome;
        public String cpf;
        public String status;
        public String terapeuta;
    }

    public static class FichaVm {
        public Long id;
        public LocalDateTime quando;
        public String terapeuta;
        public String status;
        public boolean temSessao;
        public boolean temConstelacao;
    }

    public static class HistoricoVm {
        public LocalDate ordem;
        public String quando;
        public String terapeuta;
        public String detalhe;
        public String alterado;
        public String href;
        public String tipo;
        public String trecho;
        public String corpoHtml;
    }
}
