package br.com.harmonia.web;

import br.com.harmonia.domain.MetodoPagamento;
import br.com.harmonia.domain.Papel;
import br.com.harmonia.domain.StatusSessao;
import br.com.harmonia.security.SessaoAtual;
import br.com.harmonia.service.AgendaService;
import br.com.harmonia.service.FinanceiroService;
import br.com.harmonia.service.PacienteService;
import br.com.harmonia.service.UsuarioService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

@Controller
@RequestMapping("/agenda")
public class AgendaController {

    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");

    private final AgendaService agenda;
    private final PacienteService pacientes;
    private final UsuarioService usuarios;
    private final FinanceiroService financeiro;
    private final SessaoAtual sessao;

    public AgendaController(AgendaService agenda, PacienteService pacientes, UsuarioService usuarios,
                            FinanceiroService financeiro, SessaoAtual sessao) {
        this.agenda = agenda;
        this.pacientes = pacientes;
        this.usuarios = usuarios;
        this.financeiro = financeiro;
        this.sessao = sessao;
    }

    @GetMapping
    public String dia(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
                      Model model) {
        LocalDate dia = data == null ? LocalDate.now(ZONE) : data;
        model.addAttribute("dia", dia);
        model.addAttribute("sessoes", agenda.doDia(dia));
        model.addAttribute("pacientes", pacientes.listar(null));
        model.addAttribute("terapeutas", usuarios.terapeutas());
        model.addAttribute("podeAgendar", sessao.umDe(Papel.ADMINISTRADOR, Papel.RECEPCAO));
        model.addAttribute("statusRecepcao", new StatusSessao[] {
                StatusSessao.AGENDADA, StatusSessao.AGUARDANDO, StatusSessao.REMARCADA, StatusSessao.CANCELADA
        });
        model.addAttribute("metodos", MetodoPagamento.values());
        if (sessao.umDe(Papel.ADMINISTRADOR, Papel.FINANCEIRO)) {
            model.addAttribute("contas", financeiro.contasAtivas());
        }
        model.addAttribute("titulo", "Agenda");
        return "agenda/dia";
    }

    @PostMapping
    public String criar(@RequestParam Long pacienteId,
                        @RequestParam(required = false) Long terapeutaId,
                        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime inicio,
                        @RequestParam int duracao,
                        @RequestParam(required = false) String tipo,
                        RedirectAttributes ra) {
        if (duracao < 20 || duracao > 180) {
            ra.addFlashAttribute("erro", "Duração inválida.");
            return "redirect:/agenda";
        }
        var ini = inicio.atZone(ZONE).toInstant();
        var fim = inicio.plusMinutes(duracao).atZone(ZONE).toInstant();
        agenda.agendar(pacienteId, terapeutaId, ini, fim, tipo);
        ra.addFlashAttribute("ok", "Sessão agendada.");
        return "redirect:/agenda?data=" + inicio.toLocalDate();
    }

    @PostMapping("/{id}/situacao")
    public String situacao(@PathVariable Long id,
                           @RequestParam StatusSessao status,
                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate remarcadaPara,
                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
                           RedirectAttributes ra) {
        agenda.atualizarSituacao(id, status, remarcadaPara);
        ra.addFlashAttribute("ok", "Situação atualizada.");
        LocalDate dia = data == null ? LocalDate.now(ZONE) : data;
        return "redirect:/agenda?data=" + dia;
    }

    @PostMapping("/{id}/recepcao")
    public String recepcao(@PathVariable Long id,
                           @RequestParam StatusSessao status,
                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate remarcadaPara,
                           @RequestParam int reais,
                           @RequestParam int centavos,
                           @RequestParam(required = false) boolean pago,
                           @RequestParam(required = false) MetodoPagamento metodo,
                           @RequestParam(required = false) Long contaId,
                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
                           RedirectAttributes ra) {
        agenda.atualizarRecepcao(id, status, remarcadaPara, reais, centavos, pago, metodo, contaId);
        ra.addFlashAttribute("ok", "Atendimento da recepção atualizado.");
        LocalDate dia = data == null ? LocalDate.now(ZONE) : data;
        return "redirect:/agenda?data=" + dia;
    }

    @PostMapping("/{id}/status")
    public String status(@PathVariable Long id, @RequestParam StatusSessao status, RedirectAttributes ra) {
        agenda.status(id, status);
        ra.addFlashAttribute("ok", "Agenda atualizada.");
        return "redirect:/agenda";
    }
}
