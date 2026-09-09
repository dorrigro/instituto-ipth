package br.com.harmonia.web;

import br.com.harmonia.domain.Papel;
import br.com.harmonia.repo.ClinicaRepository;
import br.com.harmonia.service.AuditoriaService;
import br.com.harmonia.service.UsuarioService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin")
public class AdminController {

    private final UsuarioService usuarios;
    private final AuditoriaService auditoria;
    private final ClinicaRepository clinica;

    public AdminController(UsuarioService usuarios, AuditoriaService auditoria, ClinicaRepository clinica) {
        this.usuarios = usuarios;
        this.auditoria = auditoria;
        this.clinica = clinica;
    }

    @GetMapping("/usuarios")
    public String usuarios(Model model) {
        model.addAttribute("itens", usuarios.todos());
        model.addAttribute("papeis", Papel.values());
        model.addAttribute("titulo", "Equipe");
        return "admin/usuarios";
    }

    @PostMapping("/usuarios")
    public String criar(@RequestParam String login,
                        @RequestParam String senha,
                        @RequestParam String confirmacao,
                        @RequestParam String nome,
                        @RequestParam(required = false) String email,
                        @RequestParam Papel papel,
                        RedirectAttributes ra) {
        usuarios.criar(login, senha, confirmacao, nome, email, papel);
        ra.addFlashAttribute("ok", "Usuário criado.");
        return "redirect:/admin/usuarios";
    }

    @PostMapping("/usuarios/{id}")
    public String atualizar(@PathVariable Long id,
                            @RequestParam String nome,
                            @RequestParam(required = false) String email,
                            @RequestParam Papel papel,
                            @RequestParam(defaultValue = "false") boolean ativo,
                            @RequestParam(required = false) String senha,
                            RedirectAttributes ra) {
        usuarios.atualizar(id, nome, email, papel, ativo, senha);
        ra.addFlashAttribute("ok", "Usuário atualizado.");
        return "redirect:/admin/usuarios";
    }

    @PostMapping("/usuarios/{id}/papel")
    public String papel(@PathVariable Long id, @RequestParam Papel papel, RedirectAttributes ra) {
        usuarios.atualizarPapel(id, papel);
        ra.addFlashAttribute("ok", "Tipo de conta atualizado.");
        return "redirect:/admin/usuarios";
    }

    @PostMapping("/usuarios/{id}/excluir")
    public String excluir(@PathVariable Long id, RedirectAttributes ra) {
        usuarios.excluir(id);
        ra.addFlashAttribute("ok", "Membro excluído da equipe.");
        return "redirect:/admin/usuarios";
    }

    @PostMapping("/usuarios/{id}/senha")
    public String senha(@PathVariable Long id,
                        @RequestParam String atual,
                        @RequestParam String nova,
                        @RequestParam String confirmacao,
                        RedirectAttributes ra) {
        usuarios.redefinirSenha(id, atual, nova, confirmacao);
        ra.addFlashAttribute("ok", "Senha redefinida.");
        return "redirect:/admin/usuarios";
    }

    @GetMapping("/auditoria")
    public String logs(Model model) {
        model.addAttribute("itens", auditoria.recentes());
        model.addAttribute("titulo", "Auditoria");
        return "admin/auditoria";
    }

    @GetMapping("/clinica")
    public String clinica(Model model) {
        model.addAttribute("item", clinica.findById(1L).orElseThrow());
        model.addAttribute("titulo", "Instituição");
        return "admin/clinica";
    }

    @PostMapping("/clinica")
    public String salvarClinica(@RequestParam String nome,
                                @RequestParam(required = false) String fone,
                                @RequestParam(required = false) String cidade,
                                @RequestParam(required = false) String sobre,
                                RedirectAttributes ra) {
        var c = clinica.findById(1L).orElseThrow();
        c.setNome(nome.strip());
        c.setFone(fone);
        c.setCidade(cidade);
        c.setSobre(sobre);
        clinica.save(c);
        ra.addFlashAttribute("ok", "Instituição atualizada.");
        return "redirect:/admin/clinica";
    }
}
