package br.com.harmonia.repo;

import br.com.harmonia.domain.Prontuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ProntuarioRepository extends JpaRepository<Prontuario, Long> {
    Optional<Prontuario> findBySessaoId(Long sessaoId);
}
