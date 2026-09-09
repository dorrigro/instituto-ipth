package br.com.harmonia.web;

import br.com.harmonia.domain.TemaVisual;
import br.com.harmonia.security.SessaoAtual;
import br.com.harmonia.service.UsuarioService;
import jakarta.servlet.http.HttpServletRequest;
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
    public String perfil(@RequestParam(required = false) String nome,
                         @RequestParam(required = false) String email,
                         @RequestParam(required = false) String telefone,
                         RedirectAttributes ra) {
        usuarios.atualizarPerfil(nome, email, telefone);
        ra.addFlashAttribute("ok", "Dados da conta atualizados.");
        return "redirect:/conta";
    }

    @PostMapping("/tema")
    public String tema(@RequestParam TemaVisual tema,
                       @RequestParam(required = false) String voltar,
                       HttpServletRequest req) {
        usuarios.atualizarTema(tema);
        return "redirect:" + destino(voltar, req);
    }

    @PostMapping("/notificacoes")
    public String notificacoes(@RequestParam(required = false) Boolean ativas,
                               @RequestParam(required = false) Boolean terapia,
                               @RequestParam(required = false) Boolean financeiro,
                               @RequestParam(required = false) Boolean recepcao,
                               RedirectAttributes ra) {
        usuarios.atualizarNotificacoes(
                Boolean.TRUE.equals(ativas),
                Boolean.TRUE.equals(terapia),
                Boolean.TRUE.equals(financeiro),
                Boolean.TRUE.equals(recepcao));
        ra.addFlashAttribute("ok", "Preferências de notificação atualizadas.");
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

    private String destino(String voltar, HttpServletRequest req) {
        String d = caminhoSeguro(voltar);
        if (d == null) {
            String ref = req.getHeader("Referer");
            if (ref != null) {
                try {
                    java.net.URI u = java.net.URI.create(ref);
                    if (req.getServerName().equalsIgnoreCase(u.getHost())) {
                        d = caminhoSeguro(u.getPath() + (u.getQuery() == null ? "" : "?" + u.getQuery()));
                    }
                } catch (Exception ignored) {
                    // painel
                }
            }
        }
        if (d == null || d.startsWith("/conta/tema")) {
            return "/painel";
        }
        return d;
    }

    private static String caminhoSeguro(String p) {
        if (p == null || p.isBlank() || !p.startsWith("/") || p.startsWith("//") || p.contains("://") || p.contains("\\")) {
            return null;
        }
        if (p.indexOf('\n') >= 0 || p.indexOf('\r') >= 0) {
            return null;
        }
        return p;
    }
}
