package br.com.harmonia.repo;

import br.com.harmonia.domain.Constelacao;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ConstelacaoRepository extends JpaRepository<Constelacao, Long> {
    Optional<Constelacao> findBySessaoId(Long sessaoId);

    @Query("select c from Constelacao c join fetch c.terapeuta join fetch c.sessao where c.paciente.id = :pid order by c.dataEvento desc, c.id desc")
    List<Constelacao> findByPacienteIdComTerapeuta(@Param("pid") Long pacienteId);

    void deleteBySessaoId(Long sessaoId);

    void deleteByPacienteId(Long pacienteId);

    void deleteByTerapeutaId(Long terapeutaId);
}
