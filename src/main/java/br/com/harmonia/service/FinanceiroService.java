package br.com.harmonia.service;

import br.com.harmonia.domain.ContaBancaria;
import br.com.harmonia.domain.Lancamento;
import br.com.harmonia.domain.MetodoPagamento;
import br.com.harmonia.domain.Papel;
import br.com.harmonia.domain.StatusLancamento;
import br.com.harmonia.domain.TipoLancamento;
import br.com.harmonia.repo.ContaBancariaRepository;
import br.com.harmonia.repo.LancamentoRepository;
import br.com.harmonia.security.SessaoAtual;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

@Service
public class FinanceiroService {

    public static final int LIMITE_CONTAS = 10;

    private final LancamentoRepository repo;
    private final ContaBancariaRepository contas;
    private final PacienteService pacientes;
    private final SessaoAtual sessao;
    private final AuditoriaService auditoria;

    public FinanceiroService(LancamentoRepository repo, ContaBancariaRepository contas, PacienteService pacientes,
                             SessaoAtual sessao, AuditoriaService auditoria) {
        this.repo = repo;
        this.contas = contas;
        this.pacientes = pacientes;
        this.sessao = sessao;
        this.auditoria = auditoria;
    }

    public List<Lancamento> todos(Long contaId) {
        garantir();
        if (contaId == null) {
            return repo.findAllByOrderByCriadoEmDesc();
        }
        return repo.findByContaIdOrderByCriadoEmDesc(contaId);
    }

    public long totalPagoCentavos(Long contaId) {
        return soma(contaId, StatusLancamento.PAGO, TipoLancamento.ENTRADA);
    }

    public long totalPendenteCentavos(Long contaId) {
        return soma(contaId, StatusLancamento.PENDENTE, TipoLancamento.ENTRADA);
    }

    public long totalEntraCentavos(Long contaId) {
        garantir();
        if (contaId != null) {
            return resumoDa(contaId).getEntra();
        }
        return resumos().stream().mapToLong(ResumoConta::getEntra).sum();
    }

    public long totalSaiCentavos(Long contaId) {
        garantir();
        if (contaId != null) {
            return resumoDa(contaId).getSai();
        }
        return resumos().stream().mapToLong(ResumoConta::getSai).sum();
    }

    public long saldoCentavos(Long contaId) {
        garantir();
        if (contaId != null) {
            return resumoDa(contaId).getSaldo();
        }
        return resumos().stream().mapToLong(ResumoConta::getSaldo).sum();
    }

    private ResumoConta resumoDa(Long contaId) {
        return resumos().stream().filter(r -> r.getConta().getId().equals(contaId)).findFirst()
                .orElseThrow(RecursoNaoEncontrado::new);
    }

    public List<ContaBancaria> contas() {
        garantir();
        return contas.findAllByOrderByNomeAsc();
    }

    public List<ContaBancaria> contasAtivas() {
        garantir();
        return contas.findByAtivoTrueOrderByNomeAsc();
    }

    public List<ResumoConta> resumos() {
        garantir();
        List<ResumoConta> lista = new ArrayList<>();
        for (ContaBancaria c : contas.findAllByOrderByNomeAsc()) {
            long entra;
            long sai;
            long saldo;
            long pendente = repo.somaPorContaStatusETipo(c.getId(), StatusLancamento.PENDENTE, TipoLancamento.ENTRADA);
            if (c.isOpenFinance()) {
                entra = c.getOfEntradaCentavos();
                sai = c.getOfRetiradaCentavos();
                saldo = c.getOfSaldoCentavos();
            } else {
                entra = repo.somaPorContaStatusETipo(c.getId(), StatusLancamento.PAGO, TipoLancamento.ENTRADA);
                sai = repo.somaPorContaStatusETipo(c.getId(), StatusLancamento.PAGO, TipoLancamento.SAIDA);
                saldo = entra - sai;
            }
            lista.add(new ResumoConta(c, entra, sai, saldo, pendente));
        }
        return lista;
    }

    @Transactional
    public void criarConta(String nome, String banco, String agencia, String numero, String pix) {
        garantir();
        if (contas.count() >= LIMITE_CONTAS) {
            throw new NegocioException("O financeiro admite no máximo " + LIMITE_CONTAS + " contas bancárias.");
        }
        String n = limpar(nome, 80);
        if (n == null || n.length() < 2) {
            throw new NegocioException("Informe o nome da conta.");
        }
        ContaBancaria c = new ContaBancaria();
        c.setNome(n);
        c.setBanco(limpar(banco, 80));
        c.setAgencia(limpar(agencia, 20));
        c.setNumero(limpar(numero, 24));
        c.setPix(limpar(pix, 120));
        c.setAtivo(true);
        contas.save(c);
        auditoria.registrar(sessao.obrigatorio(), "CONTA_BANCARIA", "FINANCEIRO", String.valueOf(c.getId()), sessao.ip(), n);
    }

    @Transactional
    public void alterarAtivo(Long id, boolean ativo) {
        garantir();
        ContaBancaria c = contas.findById(id).orElseThrow(RecursoNaoEncontrado::new);
        if (!ativo && contas.countByAtivoTrue() <= 1 && c.isAtivo()) {
            throw new NegocioException("Mantenha pelo menos uma conta ativa.");
        }
        c.setAtivo(ativo);
        contas.save(c);
        auditoria.registrar(sessao.obrigatorio(), ativo ? "ATIVAR_CONTA" : "INATIVAR_CONTA",
                "FINANCEIRO", String.valueOf(id), sessao.ip(), c.getNome());
    }

    @Transactional
    public void excluirConta(Long id) {
        garantir();
        ContaBancaria c = contas.findById(id).orElseThrow(RecursoNaoEncontrado::new);
        repo.deleteAll(repo.findByContaId(id));
        contas.delete(c);
        auditoria.registrar(sessao.obrigatorio(), "EXCLUIR_CONTA", "FINANCEIRO", String.valueOf(id), sessao.ip(), c.getNome());
    }

    @Transactional
    public void lancar(Long pacienteId, Long contaId, String descricao, int reais, int centavos,
                      MetodoPagamento metodo, TipoLancamento tipo) {
        garantir();
        if (reais < 0 || centavos < 0 || centavos > 99) {
            throw new NegocioException("Valor inválido.");
        }
        TipoLancamento t = tipo == null ? TipoLancamento.ENTRADA : tipo;
        if (t == TipoLancamento.ENTRADA && pacienteId == null) {
            throw new NegocioException("Informe o paciente da entrada.");
        }
        int valor = reais * 100 + centavos;
        Lancamento l = new Lancamento();
        if (pacienteId != null) {
            l.setPaciente(pacientes.visivel(pacienteId));
        }
        l.setConta(contaObrigatoria(contaId));
        l.setTipo(t);
        l.setDescricao(descricao == null || descricao.isBlank()
                ? (t == TipoLancamento.SAIDA ? "Retirada" : "Sessão clínica")
                : descricao.strip());
        l.setValorCentavos(valor);
        l.setMetodo(metodo);
        l.setStatus(StatusLancamento.PAGO);
        l.setPagoEm(Instant.now());
        l.setCriadoPor(sessao.obrigatorio());
        l.setOrigem(br.com.harmonia.domain.OrigemLancamento.CLINICA);
        repo.save(l);
        auditoria.registrar(sessao.obrigatorio(), "LANCAR", "FINANCEIRO", String.valueOf(l.getId()),
                sessao.ip(), t.name());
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

    public ExtratoBancario extrato(Long contaId, LocalDate de, LocalDate ate) {
        garantir();
        if (contaId == null) {
            throw new NegocioException("Selecione a conta do extrato.");
        }
        if (de == null || ate == null) {
            throw new NegocioException("Informe o período do extrato.");
        }
        if (ate.isBefore(de)) {
            throw new NegocioException("A data final deve ser igual ou posterior à inicial.");
        }
        if (de.plusMonths(24).isBefore(ate)) {
            throw new NegocioException("O período máximo do extrato é de 24 meses.");
        }
        ContaBancaria c = contas.findById(contaId).orElseThrow(RecursoNaoEncontrado::new);
        ZoneId z = ZoneId.of("America/Sao_Paulo");
        Instant ini = de.atStartOfDay(z).toInstant();
        Instant fim = ate.plusDays(1).atStartOfDay(z).toInstant();
        List<Lancamento> itens = repo.findExtrato(contaId, ini, fim);
        long entra = 0;
        long sai = 0;
        for (Lancamento l : itens) {
            if (l.getStatus() != StatusLancamento.PAGO) {
                continue;
            }
            if (l.getTipo() == TipoLancamento.SAIDA) {
                sai += l.getValorCentavos();
            } else {
                entra += l.getValorCentavos();
            }
        }
        return new ExtratoBancario(c, de, ate, itens, entra, sai);
    }

    public void registrarExportacao(Long contaId, String formato, LocalDate de, LocalDate ate) {
        garantir();
        auditoria.registrar(sessao.obrigatorio(), "EXTRATO", "FINANCEIRO", String.valueOf(contaId),
                sessao.ip(), formato + " " + de + " " + ate);
    }

    public ContaBancaria contaObrigatoria(Long contaId) {
        if (contaId == null) {
            return contas.findByAtivoTrueOrderByNomeAsc().stream().findFirst()
                    .orElseThrow(() -> new NegocioException("Cadastre uma conta bancária no financeiro."));
        }
        ContaBancaria c = contas.findById(contaId).orElseThrow(RecursoNaoEncontrado::new);
        if (!c.isAtivo()) {
            throw new NegocioException("Conta bancária inativa.");
        }
        return c;
    }

    private long soma(Long contaId, StatusLancamento status, TipoLancamento tipo) {
        garantir();
        if (contaId == null) {
            return repo.somaPorStatusETipo(status, tipo);
        }
        return repo.somaPorContaStatusETipo(contaId, status, tipo);
    }

    private void garantir() {
        if (!sessao.umDe(Papel.ADMIN, Papel.FINANCEIRO)) {
            throw new AcessoNegado();
        }
    }

    private static String limpar(String v, int max) {
        if (v == null || v.isBlank()) {
            return null;
        }
        String t = v.strip();
        return t.length() > max ? t.substring(0, max) : t;
    }

    public static String formatar(long centavos) {
        return String.format("R$ %d,%02d", centavos / 100, Math.abs(centavos % 100));
    }

    public static class ResumoConta {
        private final ContaBancaria conta;
        private final long entra;
        private final long sai;
        private final long saldo;
        private final long pendente;

        public ResumoConta(ContaBancaria conta, long entra, long sai, long saldo, long pendente) {
            this.conta = conta;
            this.entra = entra;
            this.sai = sai;
            this.saldo = saldo;
            this.pendente = pendente;
        }

        public ContaBancaria getConta() {
            return conta;
        }

        public long getEntra() {
            return entra;
        }

        public long getSai() {
            return sai;
        }

        public long getSaldo() {
            return saldo;
        }

        public long getPendente() {
            return pendente;
        }

        public String getEntraTxt() {
            return formatar(entra);
        }

        public String getSaiTxt() {
            return formatar(sai);
        }

        public String getSaldoTxt() {
            return formatar(saldo);
        }

        public String getPendenteTxt() {
            return formatar(pendente);
        }
    }
}
