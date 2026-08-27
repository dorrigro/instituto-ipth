package br.com.harmonia.web;

import br.com.harmonia.domain.MetodoPagamento;
import br.com.harmonia.domain.Papel;
import br.com.harmonia.domain.Sessao;
import br.com.harmonia.domain.StatusLancamento;
import br.com.harmonia.domain.StatusPaciente;
import br.com.harmonia.domain.StatusSessao;
import br.com.harmonia.repo.ClinicaRepository;
import br.com.harmonia.repo.LancamentoRepository;
import br.com.harmonia.repo.PacienteRepository;
import br.com.harmonia.repo.SessaoRepository;
import br.com.harmonia.repo.UsuarioRepository;
import br.com.harmonia.security.SessaoAtual;
import br.com.harmonia.service.AgendaService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.time.LocalDate;
import java.time.ZoneId;

@Controller
public class PainelController {

    private final SessaoAtual sessao;
    private final AgendaService agenda;
    private final PacienteRepository pacientes;
    private final UsuarioRepository usuarios;
    private final LancamentoRepository lancamentos;
    private final SessaoRepository sessoes;
    private final ClinicaRepository clinica;

    public PainelController(SessaoAtual sessao, AgendaService agenda, PacienteRepository pacientes,
                            UsuarioRepository usuarios, LancamentoRepository lancamentos,
                            SessaoRepository sessoes, ClinicaRepository clinica) {
        this.sessao = sessao;
        this.agenda = agenda;
        this.pacientes = pacientes;
        this.usuarios = usuarios;
        this.lancamentos = lancamentos;
        this.sessoes = sessoes;
        this.clinica = clinica;
    }

    @GetMapping("/entrar")
    public String entrar() {
        return "entrar";
    }

    @GetMapping("/")
    public String raiz() {
        return "redirect:/painel";
    }

    @GetMapping("/painel")
    public String painel(Model model) {
        var eu = sessao.obrigatorio();
        LocalDate hoje = LocalDate.now(ZoneId.of("America/Sao_Paulo"));
        var doDia = agenda.doDia(hoje);
        model.addAttribute("hoje", hoje);
        model.addAttribute("sessoesHoje", doDia);
        model.addAttribute("qtdHoje", doDia.size());
        model.addAttribute("presentes", doDia.stream().filter(s -> s.getStatus() == StatusSessao.PRESENTE).count());
        if (eu.getPapel() == Papel.TERAPEUTA) {
            model.addAttribute("meusPacientes", pacientes.findByTerapeutaIdOrderByNomeCompletoAsc(eu.getId()).size());
        } else {
            model.addAttribute("totalPacientes", pacientes.count());
            model.addAttribute("totalUsuarios", usuarios.count());
        }
        if (eu.getPapel() == Papel.FINANCEIRO || eu.getPapel() == Papel.ADMIN) {
            model.addAttribute("pago", lancamentos.somaPorStatus(StatusLancamento.PAGO));
            model.addAttribute("pendente", lancamentos.somaPorStatus(StatusLancamento.PENDENTE));
            model.addAttribute("pagoTxt", dinheiro(lancamentos.somaPorStatus(StatusLancamento.PAGO)));
            model.addAttribute("pendenteTxt", dinheiro(lancamentos.somaPorStatus(StatusLancamento.PENDENTE)));
        }
        model.addAttribute("titulo", "Painel");
        clinica.findById(1L).ifPresent(c -> model.addAttribute("clinica", c));
        return "painel";
    }

    static String dinheiro(long centavos) {
        return String.format("R$ %d,%02d", centavos / 100, Math.abs(centavos % 100));
    }

    @GetMapping("/negado")
    public String negado(Model model) {
        model.addAttribute("titulo", "Acesso restrito");
        return "negado";
    }

    @GetMapping("/erro")
    public String erro(Model model) {
        model.addAttribute("titulo", "Indisponível");
        return "erro";
    }
}
