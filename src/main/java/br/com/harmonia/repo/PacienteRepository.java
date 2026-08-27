package br.com.harmonia.repo;

import br.com.harmonia.domain.Paciente;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PacienteRepository extends JpaRepository<Paciente, Long> {
    Optional<Paciente> findByCpfHmac(String cpfHmac);

    @Query("select p from Paciente p left join fetch p.terapeuta where p.cpfHmac = :hmac")
    Optional<Paciente> findComTerapeutaPorHmac(@Param("hmac") String hmac);

    @Query("select p from Paciente p left join fetch p.terapeuta where p.terapeuta.id = :tid order by p.nomeCompleto")
    List<Paciente> findByTerapeutaIdOrderByNomeCompletoAsc(@Param("tid") Long terapeutaId);

    @Query("select p from Paciente p left join fetch p.terapeuta where lower(p.nomeCompleto) like lower(concat('%', :q, '%')) order by p.nomeCompleto")
    List<Paciente> buscarPorNome(@Param("q") String q);

    @Query("select p from Paciente p left join fetch p.terapeuta order by p.nomeCompleto")
    List<Paciente> findAllByOrderByNomeCompletoAsc();

    @Query("select p from Paciente p left join fetch p.terapeuta where p.id = :id")
    Optional<Paciente> findComTerapeuta(@Param("id") Long id);
}
