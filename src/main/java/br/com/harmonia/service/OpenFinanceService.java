package br.com.harmonia.service;

import br.com.harmonia.domain.ContaBancaria;
import br.com.harmonia.domain.Lancamento;
import br.com.harmonia.domain.MetodoPagamento;
import br.com.harmonia.domain.OrigemLancamento;
import br.com.harmonia.domain.Papel;
import br.com.harmonia.domain.StatusLancamento;
import br.com.harmonia.domain.TipoLancamento;
import br.com.harmonia.domain.Usuario;
import br.com.harmonia.openfinance.MovimentoOpenFinance;
import br.com.harmonia.openfinance.OpenFinanceCliente;
import br.com.harmonia.openfinance.OpenFinanceProperties;
import br.com.harmonia.openfinance.Snapshot;
import br.com.harmonia.openfinance.Vinculo;
import br.com.harmonia.repo.ContaBancariaRepository;
import br.com.harmonia.repo.LancamentoRepository;
import br.com.harmonia.repo.UsuarioRepository;
import br.com.harmonia.security.SessaoAtual;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class OpenFinanceService {

    private static final Logger LOG = LoggerFactory.getLogger(OpenFinanceService.class);

    private final OpenFinanceCliente cliente;
    private final OpenFinanceProperties props;
    private final ContaBancariaRepository contas;
    private final LancamentoRepository lancamentos;
    private final UsuarioRepository usuarios;
    private final SessaoAtual sessao;
    private final AuditoriaService auditoria;

    public OpenFinanceService(OpenFinanceCliente cliente, OpenFinanceProperties props,
                              ContaBancariaRepository contas, LancamentoRepository lancamentos,
                              UsuarioRepository usuarios, SessaoAtual sessao, AuditoriaService auditoria) {
        this.cliente = cliente;
        this.props = props;
        this.contas = contas;
        this.lancamentos = lancamentos;
        this.usuarios = usuarios;
        this.sessao = sessao;
        this.auditoria = auditoria;
    }

    public boolean ativo() {
        return props.isEnabled();
    }

    public boolean usaWidget() {
        return props.isEnabled() && cliente.usaWidget();
    }

    public String tokenConexao() {
        garantir();
        return cliente.tokenConexao(sessao.obrigatorio().getLogin());
    }

    @Transactional
    public void conectar(Long contaId, String itemId) {
        garantir();
        ContaBancaria c = contas.findById(contaId).orElseThrow(RecursoNaoEncontrado::new);
        Vinculo v = cliente.aposConsentimento(itemId);
        c.setOfItemId(v.itemId());
        c.setOfAccountId(v.accountId());
        if (v.banco() != null) {
            c.setBanco(v.banco());
        }
        if (v.agencia() != null) {
            c.setAgencia(v.agencia());
        }
        if (v.numero() != null) {
            c.setNumero(v.numero());
        }
        c.setOfLogo(v.logoUrl());
        c.setOfSyncSlot(0);
        c.setOfSaldoCentavos(v.saldoCentavos());
        c.setOfSincronizadoEm(Instant.now());
        contas.save(c);
        importar(c);
        auditoria.registrar(sessao.obrigatorio(), "OF_CONECTAR", "FINANCEIRO", String.valueOf(c.getId()),
                sessao.ip(), c.getNome());
    }

    @Transactional
    public void desconectar(Long contaId) {
        garantir();
        ContaBancaria c = contas.findById(contaId).orElseThrow(RecursoNaoEncontrado::new);
        c.setOfItemId(null);
        c.setOfAccountId(null);
        c.setOfLogo(null);
        c.setOfSyncSlot(0);
        c.setOfSincronizadoEm(null);
        contas.save(c);
        auditoria.registrar(sessao.obrigatorio(), "OF_DESCONECTAR", "FINANCEIRO", String.valueOf(c.getId()),
                sessao.ip(), c.getNome());
    }

    @Transactional
    public void sincronizarTodas() {
        if (!props.isEnabled()) {
            return;
        }
        for (ContaBancaria c : contas.findAll()) {
            if (!c.isOpenFinance()) {
                continue;
            }
            try {
                importar(c);
            } catch (Exception e) {
                LOG.warn("Open Finance: falha ao atualizar conta {}: {}", c.getId(), e.getMessage());
            }
        }
    }

    @Transactional
    public void sincronizarAgora(Long contaId) {
        garantir();
        ContaBancaria c = contas.findById(contaId).orElseThrow(RecursoNaoEncontrado::new);
        if (!c.isOpenFinance()) {
            throw new NegocioException("Esta conta ainda não está no Open Finance.");
        }
        importar(c);
    }

    private void importar(ContaBancaria c) {
        long jaImportado = lancamentos.somaOpenFinance(c.getId(), StatusLancamento.PAGO, TipoLancamento.ENTRADA)
                + lancamentos.somaOpenFinance(c.getId(), StatusLancamento.PAGO, TipoLancamento.SAIDA);
        if (jaImportado == 0) {
            c.setOfSyncSlot(0);
        }
        Snapshot snap = cliente.puxar(c);
        Usuario ator = atorSistema();
        for (MovimentoOpenFinance m : snap.movimentos()) {
            if (m.idExterno() == null || m.idExterno().isBlank() || lancamentos.existsByOfTxId(m.idExterno())) {
                continue;
            }
            Lancamento l = new Lancamento();
            l.setConta(c);
            l.setOrigem(OrigemLancamento.OPEN_FINANCE);
            l.setOfTxId(m.idExterno());
            l.setTipo(m.entrada() ? TipoLancamento.ENTRADA : TipoLancamento.SAIDA);
            l.setDescricao(m.descricao() == null ? (m.entrada() ? "Entrada" : "Retirada") : cortar(m.descricao(), 240));
            l.setValorCentavos((int) Math.min(Integer.MAX_VALUE, m.valorCentavos()));
            l.setMetodo(MetodoPagamento.PIX);
            l.setStatus(StatusLancamento.PAGO);
            l.setPagoEm(m.quando() == null ? Instant.now() : m.quando());
            l.setCriadoEm(m.quando() == null ? Instant.now() : m.quando());
            l.setCriadoPor(ator);
            lancamentos.save(l);
        }
        c.setOfEntradaCentavos(lancamentos.somaOpenFinance(c.getId(), StatusLancamento.PAGO, TipoLancamento.ENTRADA));
        c.setOfRetiradaCentavos(lancamentos.somaOpenFinance(c.getId(), StatusLancamento.PAGO, TipoLancamento.SAIDA));
        c.setOfSaldoCentavos(snap.saldoCentavos());
        c.setOfSincronizadoEm(Instant.now());
        contas.save(c);
    }

    private Usuario atorSistema() {
        try {
            return sessao.obrigatorio();
        } catch (RuntimeException e) {
            return usuarios.findByPapelAndAtivoTrueOrderByNomeCompletoAsc(Papel.ADMIN).stream()
                    .findFirst()
                    .orElseThrow(() -> new NegocioException("Cadastre um administrador para importar o Open Finance."));
        }
    }

    private void garantir() {
        if (!sessao.umDe(Papel.ADMIN, Papel.FINANCEIRO)) {
            throw new AcessoNegado();
        }
    }

    private static String cortar(String v, int max) {
        String t = v.strip();
        return t.length() > max ? t.substring(0, max) : t;
    }
}
