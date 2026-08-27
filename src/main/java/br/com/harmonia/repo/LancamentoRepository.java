package br.com.harmonia.repo;

import br.com.harmonia.domain.Lancamento;
import br.com.harmonia.domain.StatusLancamento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface LancamentoRepository extends JpaRepository<Lancamento, Long> {

    @Query("select l from Lancamento l join fetch l.paciente order by l.criadoEm desc")
    List<Lancamento> findAllByOrderByCriadoEmDesc();

    @Query("select coalesce(sum(l.valorCentavos), 0) from Lancamento l where l.status = :status")
    long somaPorStatus(StatusLancamento status);
}
