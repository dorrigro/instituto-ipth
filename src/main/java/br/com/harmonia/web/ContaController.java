package br.com.harmonia.web;

import br.com.harmonia.domain.TemaVisual;
import br.com.harmonia.security.SessaoAtual;
import br.com.harmonia.service.UsuarioService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/conta")
public class ContaController {

    private final SessaoAtual sessao;
    private final UsuarioService usuarios;

    public ContaController(SessaoAtual sessao, UsuarioService usuarios) {
        this.sessao = sessao;
        this.usuarios = usuarios;
    }

    @GetMapping
    public String abrir(Model model) {
        model.addAttribute("titulo", "Minha conta");
        model.addAttribute("conta", sessao.obrigatorio());
        return "conta";
    }

    @PostMapping("/perfil")
    public String perfil(@RequestParam String nome,
                         @RequestParam(required = false) String email,
                         @RequestParam(required = false) String telefone,
                         @RequestParam(required = false) String registro,
                         @RequestParam(required = false) String especialidade,
                         RedirectAttributes ra) {
        usuarios.atualizarPerfil(nome, email, telefone, registro, especialidade);
        ra.addFlashAttribute("ok", "Dados da conta atualizados.");
        return "redirect:/conta";
    }

    @PostMapping("/tema")
    public String tema(@RequestParam TemaVisual tema, RedirectAttributes ra) {
        usuarios.atualizarTema(tema);
        ra.addFlashAttribute("ok", "Visual da lateral atualizado.");
        return "redirect:/conta";
    }

    @PostMapping("/senha")
    public String senha(@RequestParam String atual,
                        @RequestParam String nova,
                        @RequestParam String confirmacao,
                        RedirectAttributes ra) {
        usuarios.alterarSenha(atual, nova, confirmacao);
        ra.addFlashAttribute("ok", "Senha alterada. Use a nova senha no próximo acesso.");
        return "redirect:/conta";
    }
}
