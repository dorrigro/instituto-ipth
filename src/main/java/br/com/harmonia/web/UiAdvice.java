package br.com.harmonia.web;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import br.com.harmonia.domain.Clinica;
import br.com.harmonia.domain.Papel;
import br.com.harmonia.domain.TemaVisual;
import br.com.harmonia.domain.Usuario;
import br.com.harmonia.repo.ClinicaRepository;
import br.com.harmonia.security.SessaoAtual;
import br.com.harmonia.service.AcessoNegado;
import br.com.harmonia.service.NegocioException;
import br.com.harmonia.service.NotificacaoService;
import br.com.harmonia.service.RecursoNaoEncontrado;
import jakarta.servlet.http.HttpServletRequest;

@ControllerAdvice
public class UiAdvice {

    private final SessaoAtual sessao;
    private final ClinicaRepository clinica;
    private final NotificacaoService notificacoes;

    public UiAdvice(SessaoAtual sessao, ClinicaRepository clinica, NotificacaoService notificacoes) {
        this.sessao = sessao;
        this.clinica = clinica;
        this.notificacoes = notificacoes;
    }

    @ModelAttribute
    public void globais(Model model, HttpServletRequest request) {
        CsrfToken csrf = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        if (csrf != null) {
            csrf.getToken();
            model.addAttribute("_csrf", csrf);
        }
        clinica.findById(1L).ifPresent(c -> model.addAttribute("clinica", c));
        model.addAttribute("temaRail", TemaVisual.AZUL.getCss());
        model.addAttribute("logoRail", TemaVisual.AZUL.getLogo());
        if (request.getUserPrincipal() != null) {
            try {
                Usuario u = sessao.obrigatorio();
                model.addAttribute("eu", u);
                model.addAttribute("papel", u.getPapel().getRotulo());
                model.addAttribute("isAdmin", u.getPapel() == Papel.ADMINISTRADOR);
                model.addAttribute("isFin", u.getPapel() == Papel.FINANCEIRO || u.getPapel() == Papel.ADMINISTRADOR);
                model.addAttribute("isRec", u.getPapel() == Papel.RECEPCAO || u.getPapel() == Papel.ADMINISTRADOR);
                model.addAttribute("isTer", u.getPapel() == Papel.TERAPEUTA);
                model.addAttribute("podePacientes", u.getPapel() != Papel.FINANCEIRO);
                model.addAttribute("podeAgenda", u.getPapel() != Papel.FINANCEIRO);
                model.addAttribute("podePainel", u.getPapel() != Papel.FINANCEIRO);
                TemaVisual tema = u.getTema();
                model.addAttribute("temaRail", tema.getCss());
                model.addAttribute("logoRail", tema.getLogo());
                model.addAttribute("temas", TemaVisual.values());
                try {
                    var avisos = notificacoes.daConta();
                    model.addAttribute("avisos", avisos);
                    model.addAttribute("avisosQtd", avisos.size());
                } catch (Exception ignored) {
                    model.addAttribute("avisos", java.util.List.of());
                    model.addAttribute("avisosQtd", 0);
                }
            } catch (Exception ignored) {
                // página pública
            }
        }
        if (!model.containsAttribute("clinica")) {
            Clinica c = new Clinica();
            c.setNome("Instituto Centro Terapêutico IPTH");
            model.addAttribute("clinica", c);
        }
        String path = request.getRequestURI();
        if (path != null && path.startsWith("/") && !path.startsWith("//") && !path.contains("/totais")) {
            String q = request.getQueryString();
            model.addAttribute("voltarPara", path + (q == null || q.isBlank() ? "" : "?" + q));
        }
    }

    @ExceptionHandler(NegocioException.class)
    public Object negocio(NegocioException e, HttpServletRequest req, RedirectAttributes ra) {
        if (api(req)) {
            return org.springframework.http.ResponseEntity.badRequest()
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .body(java.util.Map.of("erro", e.getMessage()));
        }
        ra.addFlashAttribute("erro", e.getMessage());
        return voltarErro(req);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public Object integridade(HttpServletRequest req, RedirectAttributes ra) {
        if (api(req)) {
            return org.springframework.http.ResponseEntity.badRequest()
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .body(java.util.Map.of("erro", "Não foi possível gravar. Revise os dados e tente de novo."));
        }
        ra.addFlashAttribute("erro", "Não foi possível gravar. Revise os dados e tente de novo.");
        return voltarErro(req);
    }

    private String voltarErro(HttpServletRequest req) {
        String path = req.getRequestURI();
        if (path != null && path.startsWith("/pagar")) {
            return "erro";
        }
        if (path != null && path.startsWith("/admin/clinica")) {
            return "redirect:/admin/clinica";
        }
        if (path != null && path.startsWith("/admin/auditoria")) {
            return "redirect:/admin/auditoria";
        }
        if (path != null && path.startsWith("/admin")) {
            return "redirect:/admin/usuarios";
        }
        if (path != null && path.startsWith("/financeiro/sessoes")) {
            return "redirect:/financeiro/sessoes";
        }
        if (path != null && (path.startsWith("/financeiro") || path.startsWith("/of/"))) {
            return "redirect:/financeiro";
        }
        String ref = req.getHeader("Referer");
        if (ref != null) {
            try {
                java.net.URI u = java.net.URI.create(ref);
                String host = req.getServerName();
                if (host.equalsIgnoreCase(u.getHost())) {
                    String destino = CaminhoInterno.seguro(u.getPath() + (u.getQuery() == null ? "" : "?" + u.getQuery()));
                    if (destino != null) {
                        if (destino.startsWith("/financeiro") || destino.startsWith("/of/")) {
                            return "redirect:/financeiro";
                        }
                        return "redirect:" + destino;
                    }
                }
            } catch (Exception ignored) {
                // fallback
            }
        }
        return "redirect:/painel";
    }

    private static boolean api(HttpServletRequest req) {
        String path = req.getRequestURI();
        return path != null && path.startsWith("/api/");
    }

    @ExceptionHandler(AcessoNegado.class)
    public Object negado(HttpServletRequest req) {
        if (api(req)) {
            return org.springframework.http.ResponseEntity.status(org.springframework.http.HttpStatus.FORBIDDEN)
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .body(java.util.Map.of("erro", "Acesso negado."));
        }
        return "redirect:/negado";
    }

    @ExceptionHandler(RecursoNaoEncontrado.class)
    public Object ausente(HttpServletRequest req) {
        if (api(req)) {
            return org.springframework.http.ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .body(java.util.Map.of("erro", "Não encontrado."));
        }
        org.springframework.web.servlet.ModelAndView mv = new org.springframework.web.servlet.ModelAndView("erro");
        mv.setStatus(HttpStatus.NOT_FOUND);
        return mv;
    }
}
