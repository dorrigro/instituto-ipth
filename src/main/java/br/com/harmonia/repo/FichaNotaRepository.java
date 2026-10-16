package br.com.harmonia.repo;

import br.com.harmonia.domain.FichaNota;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FichaNotaRepository extends JpaRepository<FichaNota, Long> {
    Optional<FichaNota> findByPacienteId(Long pacienteId);

    void deleteByPacienteId(Long pacienteId);

    List<FichaNota> findByAtualizadoPorId(Long atualizadoPorId);
}
