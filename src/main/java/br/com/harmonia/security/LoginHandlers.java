package br.com.harmonia.security;

import br.com.harmonia.domain.Papel;
import br.com.harmonia.domain.Usuario;
import br.com.harmonia.repo.UsuarioRepository;
import br.com.harmonia.service.AuditoriaService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Component
public class LoginHandlers implements AuthenticationSuccessHandler, AuthenticationFailureHandler {

    private final UsuarioRepository usuarios;
    private final AuditoriaService auditoria;

    public LoginHandlers(UsuarioRepository usuarios, AuditoriaService auditoria) {
        this.usuarios = usuarios;
        this.auditoria = auditoria;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response, Authentication authentication) throws IOException {
        String login = authentication.getName();
        usuarios.findByLogin(login).ifPresent(u -> {
            u.setFalhasLogin(0);
            u.setBloqueadoAte(null);
            u.setUltimoAcesso(Instant.now());
            usuarios.save(u);
            auditoria.registrar(u, "LOGIN", "USUARIO", String.valueOf(u.getId()), ip(request), "acesso");
        });
        var u = usuarios.findByLogin(login).orElse(null);
        if (u != null && u.getPapel() == Papel.FINANCEIRO) {
            response.sendRedirect("/financeiro");
            return;
        }
        response.sendRedirect("/painel");
    }

    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response, AuthenticationException exception) throws IOException {
        String login = request.getParameter("username");
        if (login != null) {
            login = login.trim().toLowerCase();
            Usuario u = usuarios.findByLogin(login).orElse(null);
            if (u != null && u.isAtivo()) {
                int falhas = u.getFalhasLogin() + 1;
                u.setFalhasLogin(falhas);
                if (falhas >= 5) {
                    u.setBloqueadoAte(Instant.now().plus(20, ChronoUnit.MINUTES));
                    u.setFalhasLogin(0);
                }
                usuarios.save(u);
            }
            auditoria.registrar(null, "LOGIN_FALHA", "USUARIO", login, ip(request), "tentativa");
        }
        response.sendRedirect("/entrar?erro=1");
    }

    static String ip(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
