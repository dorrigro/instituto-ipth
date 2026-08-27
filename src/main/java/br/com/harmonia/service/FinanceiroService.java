package br.com.harmonia.service;

import br.com.harmonia.domain.Lancamento;
import br.com.harmonia.domain.MetodoPagamento;
import br.com.harmonia.domain.Papel;
import br.com.harmonia.domain.StatusLancamento;
import br.com.harmonia.repo.LancamentoRepository;
import br.com.harmonia.security.SessaoAtual;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class FinanceiroService {

    private final LancamentoRepository repo;
    private final PacienteService pacientes;
    private final SessaoAtual sessao;
    private final AuditoriaService auditoria;

    public FinanceiroService(LancamentoRepository repo, PacienteService pacientes,
                             SessaoAtual sessao, AuditoriaService auditoria) {
        this.repo = repo;
        this.pacientes = pacientes;
        this.sessao = sessao;
        this.auditoria = auditoria;
    }

    public List<Lancamento> todos() {
        garantir();
        return repo.findAllByOrderByCriadoEmDesc();
    }

    public long totalPagoCentavos() {
        garantir();
        return repo.somaPorStatus(StatusLancamento.PAGO);
    }

    public long totalPendenteCentavos() {
        garantir();
        return repo.somaPorStatus(StatusLancamento.PENDENTE);
    }

    @Transactional
    public void lancar(Long pacienteId, String descricao, int reais, int centavos, MetodoPagamento metodo) {
        garantir();
        if (reais < 0 || centavos < 0 || centavos > 99) {
            throw new NegocioException("Valor inválido.");
        }
        int valor = reais * 100 + centavos;
        Lancamento l = new Lancamento();
        l.setPaciente(pacientes.visivel(pacienteId));
        l.setDescricao(descricao == null || descricao.isBlank() ? "Sessão clínica" : descricao.strip());
        l.setValorCentavos(valor);
        l.setMetodo(metodo);
        l.setStatus(StatusLancamento.PENDENTE);
        l.setCriadoPor(sessao.obrigatorio());
        repo.save(l);
        auditoria.registrar(sessao.obrigatorio(), "LANCAR", "FINANCEIRO", String.valueOf(l.getId()), sessao.ip(), "pendente");
    }

    @Transactional
    public void baixar(Long id) {
        garantir();
        Lancamento l = repo.findById(id).orElseThrow(RecursoNaoEncontrado::new);
        if (l.getStatus() != StatusLancamento.PENDENTE) {
            throw new NegocioException("Lançamento não pode ser baixado.");
        }
        l.setStatus(StatusLancamento.PAGO);
        l.setPagoEm(Instant.now());
        repo.save(l);
        auditoria.registrar(sessao.obrigatorio(), "BAIXAR", "FINANCEIRO", String.valueOf(id), sessao.ip(), "pago");
    }

    @Transactional
    public void cancelar(Long id) {
        garantir();
        Lancamento l = repo.findById(id).orElseThrow(RecursoNaoEncontrado::new);
        l.setStatus(StatusLancamento.CANCELADO);
        repo.save(l);
        auditoria.registrar(sessao.obrigatorio(), "CANCELAR", "FINANCEIRO", String.valueOf(id), sessao.ip(), "cancelado");
    }

    private void garantir() {
        if (!sessao.umDe(Papel.ADMIN, Papel.FINANCEIRO)) {
            throw new AcessoNegado();
        }
    }
}
