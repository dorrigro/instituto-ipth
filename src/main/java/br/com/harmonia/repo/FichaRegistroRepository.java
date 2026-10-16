package br.com.harmonia.repo;

import br.com.harmonia.domain.FichaRegistro;
import br.com.harmonia.domain.TipoFicha;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface FichaRegistroRepository extends JpaRepository<FichaRegistro, Long> {

    @Query("select r from FichaRegistro r join fetch r.terapeuta where r.paciente.id = :pid and r.tipo = :tipo order by r.dataEvento desc, r.id desc")
    List<FichaRegistro> findByPacienteAndTipo(@Param("pid") Long pacienteId, @Param("tipo") TipoFicha tipo);

    @Query("select r from FichaRegistro r join fetch r.terapeuta where r.id = :rid and r.paciente.id = :pid")
    java.util.Optional<FichaRegistro> findByIdAndPaciente(@Param("rid") Long id, @Param("pid") Long pacienteId);

    void deleteByPacienteId(Long pacienteId);

    List<FichaRegistro> findByTerapeutaId(Long terapeutaId);
}
