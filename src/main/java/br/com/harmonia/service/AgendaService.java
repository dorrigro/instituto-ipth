package br.com.harmonia.service;

import br.com.harmonia.domain.Lancamento;
import br.com.harmonia.domain.MetodoPagamento;
import br.com.harmonia.domain.Paciente;
import br.com.harmonia.domain.Papel;
import br.com.harmonia.domain.Sessao;
import br.com.harmonia.domain.StatusLancamento;
import br.com.harmonia.domain.StatusSessao;
import br.com.harmonia.domain.TipoLancamento;
import br.com.harmonia.domain.Usuario;
import br.com.harmonia.repo.LancamentoRepository;
import br.com.harmonia.repo.SessaoRepository;
import br.com.harmonia.repo.UsuarioRepository;
import br.com.harmonia.security.SessaoAtual;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Service
public class AgendaService {

    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
    private static final List<StatusSessao> CANCELADOS = List.of(StatusSessao.CANCELADA, StatusSessao.REMARCADA);

    private final SessaoRepository repo;
    private final PacienteService pacientes;
    private final UsuarioRepository usuarios;
    private final LancamentoRepository lancamentos;
    private final FinanceiroService financeiro;
    private final SessaoAtual sessao;
    private final AuditoriaService auditoria;

    public AgendaService(SessaoRepository repo, PacienteService pacientes, UsuarioRepository usuarios,
                         LancamentoRepository lancamentos, FinanceiroService financeiro,
                         SessaoAtual sessao, AuditoriaService auditoria) {
        this.repo = repo;
        this.pacientes = pacientes;
        this.usuarios = usuarios;
        this.lancamentos = lancamentos;
        this.financeiro = financeiro;
        this.sessao = sessao;
        this.auditoria = auditoria;
    }

    public List<Sessao> doDia(LocalDate dia) {
        Instant de = dia.atStartOfDay(ZONE).toInstant();
        Instant ate = dia.plusDays(1).atStartOfDay(ZONE).toInstant();
        Usuario eu = sessao.obrigatorio();
        if (eu.getPapel() == Papel.TERAPEUTA) {
            return repo.findByTerapeutaIdAndInicioBetweenOrderByInicioAsc(eu.getId(), de, ate);
        }
        return repo.findByInicioBetweenOrderByInicioAsc(de, ate);
    }

    public List<Sessao> doPaciente(Long pacienteId) {
        pacientes.visivel(pacienteId);
        return repo.findByPacienteIdOrderByInicioDesc(pacienteId);
    }

    public Sessao visivel(Long id) {
        return repo.findComRelacoes(id).orElseThrow(RecursoNaoEncontrado::new);
    }

    @Transactional
    public Sessao agendar(Long pacienteId, Long terapeutaId, Instant inicio, Instant fim, String tipo) {
        if (!sessao.umDe(Papel.ADMINISTRADOR, Papel.RECEPCAO)) {
            throw new AcessoNegado();
        }
        if (fim == null || inicio == null || !fim.isAfter(inicio)) {
            throw new NegocioException("Horário inválido.");
        }
        if (terapeutaId == null) {
            throw new NegocioException("Selecione o terapeuta da sessão.");
        }
        Paciente p = pacientes.visivel(pacienteId);
        Usuario t = usuarios.findById(terapeutaId).orElseThrow(RecursoNaoEncontrado::new);
        if (t.getPapel() != Papel.TERAPEUTA || !t.isAtivo()) {
            throw new NegocioException("Terapeuta inválido.");
        }
        if (repo.conflitos(t.getId(), inicio, fim, null, CANCELADOS) > 0) {
            throw new NegocioException("Horário já ocupado para este terapeuta.");
        }
        Sessao s = new Sessao();
        s.setPaciente(p);
        s.setTerapeuta(t);
        s.setInicio(inicio);
        s.setFim(fim);
        s.setTipo(tipo == null || tipo.isBlank() ? "INDIVIDUAL" : tipo.strip());
        s.setStatus(StatusSessao.AGENDADA);
        if (p.getValorSessaoCentavos() > 0) {
            s.setValorCentavos(p.getValorSessaoCentavos());
        }
        if (p.getMetodoPagamento() != null) {
            s.setMetodo(p.getMetodoPagamento());
        }
        s.setCriadoPor(sessao.obrigatorio());
        repo.save(s);
        auditoria.registrar(sessao.obrigatorio(), "AGENDAR", "SESSAO", String.valueOf(s.getId()), sessao.ip(), p.getNomeCompleto());
        return s;
    }

    @Transactional
    public void atualizarSituacao(Long id, StatusSessao status, LocalDate remarcadaPara) {
        if (!sessao.umDe(Papel.ADMINISTRADOR, Papel.RECEPCAO)) {
            throw new AcessoNegado();
        }
        aplicarStatusRecepcao(visivel(id), status, remarcadaPara);
        auditoria.registrar(sessao.obrigatorio(), "RECEPCAO", "SESSAO", String.valueOf(id),
                sessao.ip(), status.name());
    }

    @Transactional
    public void atualizarRecepcao(Long id, StatusSessao status, LocalDate remarcadaPara,
                                 int reais, int centavos, boolean pago, MetodoPagamento metodo, Long contaId) {
        if (!sessao.umDe(Papel.ADMINISTRADOR, Papel.FINANCEIRO)) {
            throw new AcessoNegado();
        }
        if (reais < 0 || reais > 99_999 || centavos < 0 || centavos > 99) {
            throw new NegocioException("Valor inválido.");
        }
        Sessao s = visivel(id);
        aplicarStatusRecepcao(s, status, remarcadaPara);
        int valor = reais * 100 + centavos;
        s.setValorCentavos(valor);
        s.setPago(pago);
        s.setMetodo(metodo == null ? MetodoPagamento.PIX : metodo);
        repo.save(s);
        sincronizarLancamento(s, contaId);
        auditoria.registrar(sessao.obrigatorio(), "RECEPCAO", "SESSAO", String.valueOf(s.getId()),
                sessao.ip(), status.name() + (pago ? "/pago" : "/pendente"));
    }

    @Transactional
    public void refletirPagamentosNoCaixa() {
        if (!sessao.umDe(Papel.ADMINISTRADOR, Papel.FINANCEIRO)) {
            return;
        }
        for (Sessao s : repo.findByPagoTrue()) {
            sincronizarLancamento(s, null);
        }
    }

    private void aplicarStatusRecepcao(Sessao s, StatusSessao status, LocalDate remarcadaPara) {
        if (status != StatusSessao.AGENDADA && status != StatusSessao.AGUARDANDO
                && status != StatusSessao.REMARCADA && status != StatusSessao.CANCELADA
                && status != StatusSessao.PRESENTE && status != StatusSessao.FALTA) {
            throw new NegocioException("Status inválido para a recepção.");
        }
        if (status == StatusSessao.REMARCADA && remarcadaPara == null) {
            throw new NegocioException("Informe o dia da remarcação.");
        }
        s.setStatus(status);
        s.setRemarcadaPara(status == StatusSessao.REMARCADA ? remarcadaPara : null);
        repo.save(s);
    }

    @Transactional
    public void status(Long id, StatusSessao status) {
        if (status != StatusSessao.CONCLUIDA) {
            throw new NegocioException("Situação inválida.");
        }
        Sessao s = visivel(id);
        Usuario eu = sessao.obrigatorio();
        boolean admin = eu.getPapel() == Papel.ADMINISTRADOR;
        boolean dono = eu.getPapel() == Papel.TERAPEUTA
                && s.getTerapeuta() != null
                && eu.getId().equals(s.getTerapeuta().getId());
        if (!admin && !dono) {
            throw new AcessoNegado();
        }
        s.setStatus(status);
        if (status != StatusSessao.REMARCADA) {
            s.setRemarcadaPara(null);
        }
        repo.save(s);
        auditoria.registrar(eu, "STATUS", "SESSAO", String.valueOf(s.getId()), sessao.ip(), status.name());
    }

    private void sincronizarLancamento(Sessao s, Long contaId) {
        if (s.getValorCentavos() <= 0 && !s.isPago()) {
            lancamentos.findBySessaoId(s.getId()).ifPresent(l -> {
                l.setStatus(StatusLancamento.CANCELADO);
                lancamentos.save(l);
            });
            return;
        }
        Lancamento l = lancamentos.findBySessaoId(s.getId()).orElseGet(Lancamento::new);
        l.setSessao(s);
        l.setPaciente(s.getPaciente());
        if (l.getConta() == null || contaId != null) {
            l.setConta(financeiro.contaObrigatoria(contaId));
        }
        l.setValorCentavos(s.getValorCentavos());
        l.setMetodo(s.getMetodo() == null ? MetodoPagamento.PIX : s.getMetodo());
        l.setDescricao("Sessão clínica");
        if (s.isPago()) {
            l.setStatus(StatusLancamento.PAGO);
            if (l.getPagoEm() == null) {
                l.setPagoEm(Instant.now());
            }
        } else {
            l.setStatus(StatusLancamento.PENDENTE);
            l.setPagoEm(null);
        }
        if (l.getCriadoPor() == null) {
            l.setCriadoPor(sessao.obrigatorio());
        }
        l.setTipo(TipoLancamento.ENTRADA);
        lancamentos.save(l);
    }
}
