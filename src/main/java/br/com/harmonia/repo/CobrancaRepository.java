package br.com.harmonia.repo;

import br.com.harmonia.domain.Cobranca;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CobrancaRepository extends JpaRepository<Cobranca, Long> {

    @Query("select c from Cobranca c join fetch c.paciente left join fetch c.sessao where c.token = :token")
    Optional<Cobranca> findByToken(@Param("token") String token);

    @Query("select c from Cobranca c join fetch c.paciente left join fetch c.sessao where c.id = :id")
    Optional<Cobranca> findComRelacoes(@Param("id") Long id);

    @Query("select c from Cobranca c join fetch c.paciente where c.paciente.id = :pid order by c.criadoEm desc")
    List<Cobranca> findByPacienteIdOrderByCriadoEmDesc(@Param("pid") Long pacienteId);

    void deleteByPacienteId(Long pacienteId);

    List<Cobranca> findByCriadoPorId(Long criadoPorId);

    List<Cobranca> findBySessaoId(Long sessaoId);

    @Query("select c from Cobranca c join fetch c.paciente left join fetch c.sessao where c.pixTxid = :txid")
    Optional<Cobranca> findByPixTxid(@Param("txid") String txid);
}
