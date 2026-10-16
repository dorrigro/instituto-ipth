package br.com.harmonia.repo;

import br.com.harmonia.domain.FichaAnexo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FichaAnexoRepository extends JpaRepository<FichaAnexo, Long> {
    List<FichaAnexo> findByPacienteIdAndTipoOrderByCriadoEmDesc(Long pacienteId, FichaAnexo.Tipo tipo);

    Optional<FichaAnexo> findByIdAndPacienteId(Long id, Long pacienteId);

    long countByPacienteIdAndTipo(Long pacienteId, FichaAnexo.Tipo tipo);

    List<FichaAnexo> findByPacienteId(Long pacienteId);

    void deleteByPacienteId(Long pacienteId);

    List<FichaAnexo> findByCriadoPorId(Long criadoPorId);
}
