package br.com.harmonia.security;

import br.com.harmonia.domain.Usuario;
import br.com.harmonia.repo.UsuarioRepository;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class UsuarioDetalhesService implements UserDetailsService {

    private final UsuarioRepository usuarios;

    public UsuarioDetalhesService(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        String login = username == null ? "" : username.trim().toLowerCase();
        Usuario u = usuarios.findByLogin(login)
                .orElseThrow(() -> new UsernameNotFoundException("inválido"));
        if (!u.isAtivo()) {
            throw new UsernameNotFoundException("inválido");
        }
        if (u.estaBloqueado()) {
            throw new UsernameNotFoundException("inválido");
        }
        return User.withUsername(u.getLogin())
                .password(u.getSenhaHash())
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_" + u.getPapel().name())))
                .accountLocked(false)
                .disabled(!u.isAtivo())
                .build();
    }
}
