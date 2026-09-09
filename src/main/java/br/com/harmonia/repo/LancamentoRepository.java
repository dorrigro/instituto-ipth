package br.com.harmonia.repo;

import br.com.harmonia.domain.Lancamento;
import br.com.harmonia.domain.StatusLancamento;
import br.com.harmonia.domain.TipoLancamento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface LancamentoRepository extends JpaRepository<Lancamento, Long> {

    @Query("select l from Lancamento l left join fetch l.paciente join fetch l.conta order by l.criadoEm desc")
    List<Lancamento> findAllByOrderByCriadoEmDesc();

    @Query("select l from Lancamento l left join fetch l.paciente join fetch l.conta where l.conta.id = :contaId order by l.criadoEm desc")
    List<Lancamento> findByContaIdOrderByCriadoEmDesc(Long contaId);

    @Query("select l from Lancamento l left join fetch l.paciente join fetch l.conta " +
            "where l.conta.id = :contaId and l.status <> br.com.harmonia.domain.StatusLancamento.CANCELADO " +
            "and l.criadoEm >= :de and l.criadoEm < :ateExcl order by l.criadoEm asc")
    List<Lancamento> findExtrato(Long contaId, java.time.Instant de, java.time.Instant ateExcl);

    @Query("select coalesce(sum(l.valorCentavos), 0) from Lancamento l where l.status = :status and l.tipo = :tipo")
    long somaPorStatusETipo(StatusLancamento status, TipoLancamento tipo);

    @Query("select coalesce(sum(l.valorCentavos), 0) from Lancamento l where l.conta.id = :contaId and l.status = :status and l.tipo = :tipo")
    long somaPorContaStatusETipo(Long contaId, StatusLancamento status, TipoLancamento tipo);

    @Query("select coalesce(sum(l.valorCentavos), 0) from Lancamento l where l.status = :status")
    long somaPorStatus(StatusLancamento status);

    @Query("select coalesce(sum(l.valorCentavos), 0) from Lancamento l where l.conta.id = :contaId and l.status = :status")
    long somaPorContaEStatus(Long contaId, StatusLancamento status);

    Optional<Lancamento> findBySessaoId(Long sessaoId);

    boolean existsByOfTxId(String ofTxId);

    @Query("select coalesce(sum(l.valorCentavos), 0) from Lancamento l where l.origem = br.com.harmonia.domain.OrigemLancamento.OPEN_FINANCE and l.conta.id = :contaId and l.status = :status and l.tipo = :tipo")
    long somaOpenFinance(Long contaId, StatusLancamento status, TipoLancamento tipo);

    List<Lancamento> findByPacienteId(Long pacienteId);

    List<Lancamento> findByContaId(Long contaId);

    List<Lancamento> findByCriadoPorId(Long criadoPorId);

    void deleteByContaIdAndOrigem(Long contaId, br.com.harmonia.domain.OrigemLancamento origem);
}
