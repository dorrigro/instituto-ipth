package br.com.harmonia.repo;

import br.com.harmonia.domain.Prontuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProntuarioRepository extends JpaRepository<Prontuario, Long> {
    Optional<Prontuario> findBySessaoId(Long sessaoId);

    List<Prontuario> findByPacienteId(Long pacienteId);

    void deleteBySessaoId(Long sessaoId);

    void deleteByPacienteId(Long pacienteId);

    void deleteByTerapeutaId(Long terapeutaId);
}
