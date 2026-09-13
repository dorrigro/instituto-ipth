package br.com.harmonia.repo;

import br.com.harmonia.domain.Papel;
import br.com.harmonia.domain.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    Optional<Usuario> findByLogin(String login);
    List<Usuario> findByPapelAndAtivoTrueOrderByNomeCompletoAsc(Papel papel);
    List<Usuario> findAllByOrderByNomeCompletoAsc();
    boolean existsByLogin(String login);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    long countByPapel(Papel papel);

    long countByPapelAndAtivoTrueAndIdNot(Papel papel, Long id);
}
