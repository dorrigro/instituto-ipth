package br.com.harmonia.web;

import br.com.harmonia.service.AgendaService;
import br.com.harmonia.service.ProntuarioService;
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

@Controller
@RequestMapping("/prontuario")
public class ProntuarioController {

    private final ProntuarioService prontuario;
    private final AgendaService agenda;

    public ProntuarioController(ProntuarioService prontuario, AgendaService agenda) {
        this.prontuario = prontuario;
        this.agenda = agenda;
    }

    @GetMapping("/{sessaoId}")
    public String abrir(@PathVariable Long sessaoId,
                        @RequestParam(required = false) Boolean consulta,
                        Model model) {
        var s = agenda.visivel(sessaoId);
        model.addAttribute("sessao", s);
        model.addAttribute("nota", prontuario.abrir(sessaoId));
        model.addAttribute("constelacao", prontuario.abrirConstelacao(sessaoId));
        model.addAttribute("dataConstelacao", prontuario.dataConstelacao(sessaoId));
        model.addAttribute("consulta", Boolean.TRUE.equals(consulta));
        model.addAttribute("titulo", Boolean.TRUE.equals(consulta) ? "Consulta da ficha" : "Fichas da sessão");
        return "prontuario/nota";
    }

    @PostMapping("/{sessaoId}")
    public String gravar(@PathVariable Long sessaoId, @RequestParam String nota, RedirectAttributes ra) {
        prontuario.gravar(sessaoId, nota);
        ra.addFlashAttribute("ok", "Ficha da sessão guardada com proteção.");
        return "redirect:/prontuario/" + sessaoId;
    }

    @PostMapping("/{sessaoId}/constelacao")
    public String gravarConstelacao(@PathVariable Long sessaoId,
                                    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataEvento,
                                    @RequestParam String observacao,
                                    RedirectAttributes ra) {
        prontuario.gravarConstelacao(sessaoId, dataEvento, observacao);
        ra.addFlashAttribute("ok", "Ficha de constelação vinculada e protegida.");
        return "redirect:/prontuario/" + sessaoId;
    }
}
