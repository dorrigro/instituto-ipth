package br.com.harmonia.security;

import br.com.harmonia.domain.Papel;
import br.com.harmonia.domain.Usuario;
import br.com.harmonia.repo.UsuarioRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

@Component
@RequestScope
public class SessaoAtual {

    private final UsuarioRepository usuarios;
    private final HttpServletRequest request;

    public SessaoAtual(UsuarioRepository usuarios, HttpServletRequest request) {
        this.usuarios = usuarios;
        this.request = request;
    }

    public Usuario obrigatorio() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a == null || !a.isAuthenticated()) {
            throw new IllegalStateException("sessão");
        }
        return usuarios.findByLogin(a.getName()).orElseThrow(() -> new IllegalStateException("sessão"));
    }

    public boolean tem(Papel papel) {
        return obrigatorio().getPapel() == papel;
    }

    public boolean umDe(Papel... papeis) {
        Papel atual = obrigatorio().getPapel();
        for (Papel p : papeis) {
            if (p == atual) {
                return true;
            }
        }
        return false;
    }

    public String ip() {
        return LoginHandlers.ip(request);
    }
}
