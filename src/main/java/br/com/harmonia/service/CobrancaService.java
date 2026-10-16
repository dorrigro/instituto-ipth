package br.com.harmonia.service;

import br.com.harmonia.domain.Cobranca;
import br.com.harmonia.domain.MetodoPagamento;
import br.com.harmonia.domain.Paciente;
import br.com.harmonia.domain.Papel;
import br.com.harmonia.domain.Sessao;
import br.com.harmonia.domain.StatusCobranca;
import br.com.harmonia.pagamento.SicrediPix;
import br.com.harmonia.pagamento.PagamentoProperties;
import br.com.harmonia.repo.CobrancaRepository;
import br.com.harmonia.repo.SessaoRepository;
import br.com.harmonia.security.SessaoAtual;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class CobrancaService {

    private final CobrancaRepository repo;
    private final SessaoRepository sessoes;
    private final PacienteService pacientes;
    private final SicrediPix sicredi;
    private final PagamentoProperties props;
    private final SessaoAtual sessao;
    private final AuditoriaService auditoria;
    private final TransactionTemplate tx;

    public CobrancaService(CobrancaRepository repo, SessaoRepository sessoes, PacienteService pacientes,
                           SicrediPix sicredi, PagamentoProperties props, SessaoAtual sessao,
                           AuditoriaService auditoria, PlatformTransactionManager tm) {
        this.repo = repo;
        this.sessoes = sessoes;
        this.pacientes = pacientes;
        this.sicredi = sicredi;
        this.props = props;
        this.sessao = sessao;
        this.auditoria = auditoria;
        this.tx = new TransactionTemplate(tm);
    }

    public List<Cobranca> doPaciente(Long pacienteId) {
        pacientes.visivel(pacienteId);
        return repo.findByPacienteIdOrderByCriadoEmDesc(pacienteId);
    }

    public Cobranca visivel(Long id) {
        return repo.findComRelacoes(id).orElseThrow(RecursoNaoEncontrado::new);
    }

    public Cobranca porToken(String token) {
        if (token == null || token.isBlank()) {
            throw new RecursoNaoEncontrado();
        }
        return repo.findByToken(token.strip()).orElseThrow(RecursoNaoEncontrado::new);
    }

    public String urlPublica(String token) {
        return props.getPublicBaseUrl() + "/pagar/" + token;
    }

    public String urlBasePublica() {
        return props.getPublicBaseUrl();
    }

    public boolean pixAtivo() {
        return sicredi.configurado();
    }

    public Cobranca gerar(Long pacienteId, Long sessaoId, String valorTxt, int parcelas, String descricao,
                          MetodoPagamento metodo) {
        if (!sessao.umDe(Papel.ADMINISTRADOR, Papel.RECEPCAO, Papel.FINANCEIRO)) {
            throw new AcessoNegado();
        }
        if (metodo != MetodoPagamento.PIX) {
            throw new NegocioException("A cobrança online é Pix pelo Sicredi.");
        }
        Paciente p = pacientes.visivel(pacienteId);
        int valor = FinanceiroService.parseValorCentavos(valorTxt);
        if (valor <= 0) {
            throw new NegocioException("Informe o valor da cobrança.");
        }
        String token = UUID.randomUUID().toString().replace("-", "");
        String titulo = descricao == null || descricao.isBlank() ? "Sessão" : descricao.strip();
        if (titulo.length() > 240) {
            titulo = titulo.substring(0, 240);
        }
        SicrediPix.CobrancaPix pix = null;
        if (sicredi.configurado()) {
            pix = sicredi.criarImediata(token, valor, titulo);
        }
        return gravarNova(p, sessaoId, token, valor, titulo, pix);
    }

    private Cobranca gravarNova(Paciente p, Long sessaoId, String token, int valor, String titulo,
                                SicrediPix.CobrancaPix pix) {
        return tx.execute(status -> {
            Cobranca c = new Cobranca();
            c.setPaciente(p);
            if (sessaoId != null) {
                Sessao s = sessoes.findComRelacoes(sessaoId).orElseThrow(RecursoNaoEncontrado::new);
                if (!s.getPaciente().getId().equals(p.getId())) {
                    throw new NegocioException("A sessão não pertence a este paciente.");
                }
                c.setSessao(s);
            }
            c.setToken(token);
            c.setValorCentavos(valor);
            c.setParcelas(1);
            c.setStatus(StatusCobranca.PENDENTE);
            c.setMetodo(MetodoPagamento.PIX);
            c.setDescricao(titulo);
            if (pix != null) {
                c.setPixTxid(token);
                c.setPixCopiaCola(pix.copiaCola());
            }
            c.setCriadoPor(sessao.obrigatorio());
            repo.save(c);
            auditoria.registrar(sessao.obrigatorio(), "COBRANCA", "PAGAMENTO", String.valueOf(c.getId()),
                    sessao.ip(), p.getNomeCompleto());
            return c;
        });
    }

    public Map<String, Object> resposta(Cobranca c) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", c.getId());
        out.put("token", c.getToken());
        out.put("url", urlPublica(c.getToken()));
        out.put("parcelas", c.getParcelas());
        out.put("valor", c.getValorFormatado());
        out.put("valorCentavos", c.getValorCentavos());
        out.put("status", c.getStatus().name());
        out.put("metodo", c.getMetodo() == null ? null : c.getMetodo().name());
        out.put("descricao", c.getDescricao());
        out.put("pix", c.getPixCopiaCola() != null && !c.getPixCopiaCola().isBlank());
        return out;
    }

    @Transactional
    public void confirmar(Long id) {
        if (!sessao.umDe(Papel.ADMINISTRADOR, Papel.FINANCEIRO)) {
            throw new AcessoNegado();
        }
        Cobranca c = visivel(id);
        baixar(c);
        auditoria.registrar(sessao.obrigatorio(), "BAIXAR_COBRANCA", "PAGAMENTO", String.valueOf(id),
                sessao.ip(), "baixa");
    }

    @Transactional
    public void cancelar(Long id) {
        if (!sessao.umDe(Papel.ADMINISTRADOR, Papel.RECEPCAO, Papel.FINANCEIRO)) {
            throw new AcessoNegado();
        }
        Cobranca c = visivel(id);
        if (c.getStatus() != StatusCobranca.PENDENTE) {
            throw new NegocioException("Só é possível cancelar cobrança pendente.");
        }
        if (c.getPixTxid() != null) {
            sicredi.remover(c.getPixTxid());
        }
        c.setStatus(StatusCobranca.CANCELADA);
        repo.save(c);
        auditoria.registrar(sessao.obrigatorio(), "CANCELAR_COBRANCA", "PAGAMENTO", String.valueOf(id),
                sessao.ip(), "cancelada");
    }

    public void sincronizar(String token) {
        Cobranca c = porToken(token);
        if (c.getStatus() != StatusCobranca.PENDENTE || c.getPixTxid() == null) {
            return;
        }
        sicredi.consultar(c.getPixTxid()).ifPresent(pix -> baixarSeConfirmado(c.getPixTxid(), pix));
    }

    public boolean notificacaoPix(String corpo) {
        if (!sicredi.configurado()) {
            return true;
        }
        boolean ok = true;
        for (String txid : SicrediPix.txids(corpo)) {
            try {
                sicredi.consultar(txid).ifPresent(pix -> baixarSeConfirmado(txid, pix));
            } catch (RuntimeException e) {
                ok = false;
            }
        }
        return ok;
    }

    private void baixarSeConfirmado(String txid, SicrediPix.CobrancaPix pix) {
        tx.executeWithoutResult(status -> repo.findByPixTxid(txid).ifPresent(c -> {
            if (!SicrediPix.concluidaComValor(pix, c.getValorCentavos())) {
                return;
            }
            if (!txid.equals(c.getPixTxid())) {
                return;
            }
            baixar(c);
        }));
    }

    private void baixar(Cobranca c) {
        if (c.getStatus() == StatusCobranca.PAGA || c.getStatus() == StatusCobranca.CANCELADA) {
            return;
        }
        c.setStatus(StatusCobranca.PAGA);
        c.setPagoEm(Instant.now());
        c.setMetodo(MetodoPagamento.PIX);
        repo.save(c);
        if (c.getSessao() != null) {
            Sessao s = c.getSessao().getId() == null ? c.getSessao()
                    : sessoes.findComRelacoes(c.getSessao().getId()).orElse(c.getSessao());
            s.setPago(true);
            s.setValorCentavos(c.getValorCentavos());
            s.setMetodo(MetodoPagamento.PIX);
            sessoes.save(s);
        }
    }
}
