package br.com.harmonia.web;

import br.com.harmonia.domain.Paciente;
import br.com.harmonia.domain.Papel;
import br.com.harmonia.domain.StatusPaciente;
import br.com.harmonia.security.SessaoAtual;
import br.com.harmonia.service.PacienteService;
import br.com.harmonia.service.UsuarioService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Controller
@RequestMapping("/pacientes")
public class PacienteController {

    private final PacienteService service;
    private final UsuarioService usuarios;
    private final SessaoAtual sessao;

    public PacienteController(PacienteService service, UsuarioService usuarios, SessaoAtual sessao) {
        this.service = service;
        this.usuarios = usuarios;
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
        model.addAttribute("podeEditar", sessao.umDe(Papel.ADMIN, Papel.RECEPCAO));
        return "pacientes/lista";
    }

    @GetMapping("/novo")
    public String novo(Model model) {
        if (!sessao.umDe(Papel.ADMIN, Papel.RECEPCAO)) {
            return "redirect:/negado";
        }
        model.addAttribute("titulo", "Novo paciente");
        model.addAttribute("item", null);
        model.addAttribute("terapeutas", usuarios.terapeutas());
        model.addAttribute("status", StatusPaciente.values());
        model.addAttribute("podeEditar", true);
        return "pacientes/form";
    }

    @GetMapping("/{id}")
    public String editar(@PathVariable Long id, Model model) {
        Paciente p = service.visivel(id);
        model.addAttribute("titulo", "Paciente");
        model.addAttribute("item", p);
        model.addAttribute("cpf", service.cpf(p));
        model.addAttribute("telefone", service.telefone(p));
        model.addAttribute("email", service.email(p));
        model.addAttribute("terapeutas", usuarios.terapeutas());
        model.addAttribute("status", StatusPaciente.values());
        model.addAttribute("podeEditar", sessao.umDe(Papel.ADMIN, Papel.RECEPCAO));
        return "pacientes/form";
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
                         RedirectAttributes ra) {
        Paciente p = service.salvar(id, nome, cpf, telefone, email, nascimento, terapeutaId, obs, status);
        ra.addFlashAttribute("ok", "Paciente registrado com sigilo.");
        return "redirect:/pacientes/" + p.getId();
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

    public static class PacienteVm {
        public Long id;
        public String nome;
        public String cpf;
        public String status;
        public String terapeuta;
    }
}
