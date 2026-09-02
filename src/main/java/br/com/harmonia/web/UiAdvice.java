package br.com.harmonia.web;

import org.springframework.http.HttpStatus;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import br.com.harmonia.domain.Clinica;
import br.com.harmonia.domain.Papel;
import br.com.harmonia.domain.TemaVisual;
import br.com.harmonia.domain.Usuario;
import br.com.harmonia.repo.ClinicaRepository;
import br.com.harmonia.security.SessaoAtual;
import br.com.harmonia.service.AcessoNegado;
import br.com.harmonia.service.NegocioException;
import br.com.harmonia.service.RecursoNaoEncontrado;
import jakarta.servlet.http.HttpServletRequest;

@ControllerAdvice
public class UiAdvice {

    private final SessaoAtual sessao;
    private final ClinicaRepository clinica;

    public UiAdvice(SessaoAtual sessao, ClinicaRepository clinica) {
        this.sessao = sessao;
        this.clinica = clinica;
    }

    @ModelAttribute
    public void globais(Model model, HttpServletRequest request) {
        CsrfToken csrf = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        if (csrf != null) {
            csrf.getToken();
            model.addAttribute("_csrf", csrf);
        }
        clinica.findById(1L).ifPresent(c -> model.addAttribute("clinica", c));
        if (request.getUserPrincipal() != null) {
            try {
                Usuario u = sessao.obrigatorio();
                model.addAttribute("eu", u);
                model.addAttribute("papel", u.getPapel().name());
                model.addAttribute("isAdmin", u.getPapel() == Papel.ADMIN);
                model.addAttribute("isFin", u.getPapel() == Papel.FINANCEIRO || u.getPapel() == Papel.ADMIN);
                model.addAttribute("isRec", u.getPapel() == Papel.RECEPCAO || u.getPapel() == Papel.ADMIN);
                model.addAttribute("isTer", u.getPapel() == Papel.TERAPEUTA);
                model.addAttribute("podePacientes", u.getPapel() != Papel.FINANCEIRO);
                model.addAttribute("podeAgenda", true);
                TemaVisual tema = u.getTema();
                model.addAttribute("temaRail", tema.getCss());
                model.addAttribute("logoRail", tema.getLogo());
            } catch (Exception ignored) {
                // página pública
            }
        }
        if (!model.containsAttribute("temaRail")) {
            model.addAttribute("temaRail", TemaVisual.AZUL.getCss());
            model.addAttribute("logoRail", TemaVisual.AZUL.getLogo());
        }
        if (!model.containsAttribute("clinica")) {
            Clinica c = new Clinica();
            c.setNome("Instituto Centro Terapêutico IPTH");
            model.addAttribute("clinica", c);
        }
    }

    @ExceptionHandler(NegocioException.class)
    public String negocio(NegocioException e, HttpServletRequest req, RedirectAttributes ra) {
        ra.addFlashAttribute("erro", e.getMessage());
        String ref = req.getHeader("Referer");
        if (ref != null) {
            try {
                java.net.URI u = java.net.URI.create(ref);
                String host = req.getServerName();
                if (host.equalsIgnoreCase(u.getHost()) && u.getPath() != null && u.getPath().startsWith("/")) {
                    return "redirect:" + u.getPath() + (u.getQuery() == null ? "" : "?" + u.getQuery());
                }
            } catch (Exception ignored) {
                // fallback
            }
        }
        return "redirect:/painel";
    }

    @ExceptionHandler(AcessoNegado.class)
    public String negado() {
        return "redirect:/negado";
    }

    @ResponseStatus(HttpStatus.NOT_FOUND)
    @ExceptionHandler(RecursoNaoEncontrado.class)
    public String ausente() {
        return "erro";
    }
}
