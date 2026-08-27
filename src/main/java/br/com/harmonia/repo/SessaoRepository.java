package br.com.harmonia.repo;

import br.com.harmonia.domain.Sessao;
import br.com.harmonia.domain.StatusSessao;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface SessaoRepository extends JpaRepository<Sessao, Long> {

    @Query("select s from Sessao s join fetch s.paciente join fetch s.terapeuta where s.inicio >= :de and s.inicio < :ate order by s.inicio")
    List<Sessao> findByInicioBetweenOrderByInicioAsc(@Param("de") Instant de, @Param("ate") Instant ate);

    @Query("select s from Sessao s join fetch s.paciente join fetch s.terapeuta where s.terapeuta.id = :tid and s.inicio >= :de and s.inicio < :ate order by s.inicio")
    List<Sessao> findByTerapeutaIdAndInicioBetweenOrderByInicioAsc(@Param("tid") Long terapeutaId, @Param("de") Instant de, @Param("ate") Instant ate);

    @Query("select s from Sessao s join fetch s.paciente join fetch s.terapeuta where s.id = :id")
    Optional<Sessao> findComRelacoes(@Param("id") Long id);

    @Query("""
            select count(s) from Sessao s
            where s.terapeuta.id = :tid
              and s.status not in :cancelados
              and s.inicio < :fim
              and s.fim > :inicio
              and (:id is null or s.id <> :id)
            """)
    long conflitos(@Param("tid") Long terapeutaId,
                   @Param("inicio") Instant inicio,
                   @Param("fim") Instant fim,
                   @Param("id") Long id,
                   @Param("cancelados") List<StatusSessao> cancelados);
}
