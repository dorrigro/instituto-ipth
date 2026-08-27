package br.com.harmonia.web;

import br.com.harmonia.service.AgendaService;
import br.com.harmonia.service.ProntuarioService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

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
    public String abrir(@PathVariable Long sessaoId, Model model) {
        var s = agenda.visivel(sessaoId);
        model.addAttribute("sessao", s);
        model.addAttribute("nota", prontuario.abrir(sessaoId));
        model.addAttribute("titulo", "Prontuário");
        return "prontuario/nota";
    }

    @PostMapping("/{sessaoId}")
    public String gravar(@PathVariable Long sessaoId, @RequestParam String nota, RedirectAttributes ra) {
        prontuario.gravar(sessaoId, nota);
        ra.addFlashAttribute("ok", "Nota clínica protegida e armazenada.");
        return "redirect:/prontuario/" + sessaoId;
    }
}
