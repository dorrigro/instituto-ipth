package br.com.harmonia.service;

import br.com.harmonia.domain.Cobranca;
import br.com.harmonia.domain.MetodoPagamento;
import br.com.harmonia.domain.Paciente;
import br.com.harmonia.domain.Papel;
import br.com.harmonia.domain.Sessao;
import br.com.harmonia.domain.StatusCobranca;
import br.com.harmonia.pagamento.MercadoPagoCheckout;
import br.com.harmonia.pagamento.PagamentoProperties;
import br.com.harmonia.repo.CobrancaRepository;
import br.com.harmonia.repo.SessaoRepository;
import br.com.harmonia.security.SessaoAtual;
import org.springframework.boot.json.JsonParserFactory;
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
    private final MercadoPagoCheckout mercadoPago;
    private final PagamentoProperties props;
    private final SessaoAtual sessao;
    private final AuditoriaService auditoria;
    private final TransactionTemplate tx;

    public CobrancaService(CobrancaRepository repo, SessaoRepository sessoes, PacienteService pacientes,
                           MercadoPagoCheckout mercadoPago, PagamentoProperties props, SessaoAtual sessao,
                           AuditoriaService auditoria, PlatformTransactionManager tm) {
        this.repo = repo;
        this.sessoes = sessoes;
        this.pacientes = pacientes;
        this.mercadoPago = mercadoPago;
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

    public boolean checkoutAtivo() {
        return mercadoPago.configurado();
    }

    public Cobranca gerar(Long pacienteId, Long sessaoId, String valorTxt, int parcelas, String descricao,
                          MetodoPagamento metodo) {
        if (!sessao.umDe(Papel.ADMINISTRADOR, Papel.RECEPCAO, Papel.FINANCEIRO)) {
            throw new AcessoNegado();
        }
        if (metodo != MetodoPagamento.PIX && metodo != MetodoPagamento.CARTAO) {
            throw new NegocioException("O link de pagamento é só para Pix ou cartão de crédito.");
        }
        Paciente p = pacientes.visivel(pacienteId);
        int valor = FinanceiroService.parseValorCentavos(valorTxt);
        if (valor <= 0) {
            throw new NegocioException("Informe o valor da cobrança.");
        }
        if (metodo == MetodoPagamento.PIX) {
            parcelas = 1;
        }
        if (parcelas < 1 || parcelas > 12) {
            throw new NegocioException("O parcelamento admite de 1 a 12 vezes.");
        }
        String token = UUID.randomUUID().toString().replace("-", "");
        String titulo = descricao == null || descricao.isBlank() ? "Sessão" : descricao.strip();
        if (titulo.length() > 240) {
            titulo = titulo.substring(0, 240);
        }
        String urlClinica = urlPublica(token);
        String email = pacientes.email(p);
        MercadoPagoCheckout.Preferencia pref = mercadoPago.criar(
                titulo, valor, parcelas, token,
                urlClinica,
                urlClinica + "?status=pending",
                urlClinica + "?status=rejected",
                email, metodo);
        return gravarNova(p, sessaoId, token, valor, parcelas, titulo, pref, metodo);
    }

    private Cobranca gravarNova(Paciente p, Long sessaoId, String token, int valor, int parcelas, String titulo,
                                MercadoPagoCheckout.Preferencia pref, MetodoPagamento metodo) {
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
        c.setParcelas(parcelas);
        c.setStatus(StatusCobranca.PENDENTE);
        c.setMetodo(metodo);
        c.setDescricao(titulo);
        c.setCheckoutUrl(pref.temCheckout() ? pref.checkoutUrl() : null);
        c.setMpPreferenceId(pref.id());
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
        out.put("checkoutUrl", c.getCheckoutUrl());
        out.put("parcelas", c.getParcelas());
        out.put("valor", c.getValorFormatado());
        out.put("valorCentavos", c.getValorCentavos());
        out.put("status", c.getStatus().name());
        out.put("metodo", c.getMetodo() == null ? null : c.getMetodo().name());
        out.put("descricao", c.getDescricao());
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
        c.setStatus(StatusCobranca.CANCELADA);
        repo.save(c);
        auditoria.registrar(sessao.obrigatorio(), "CANCELAR_COBRANCA", "PAGAMENTO", String.valueOf(id),
                sessao.ip(), "cancelada");
    }

    public void retornoPaciente(String token, String paymentId, String orderId) {
        if (orderId != null && !orderId.isBlank() && (paymentId == null || paymentId.isBlank())) {
            var pg = mercadoPago.pedido(orderId);
            if (pg.isEmpty() || !pg.get().aprovado()) {
                return;
            }
            String ref = pg.get().token();
            if (ref != null && !ref.isBlank() && !ref.equals(token)) {
                return;
            }
            baixarPorToken(token, pg.get());
            return;
        }
        retornoPaciente(token, paymentId);
    }

    public void retornoPaciente(String token, String paymentId) {
        if (paymentId == null || paymentId.isBlank()) {
            return;
        }
        var pg = mercadoPago.pagamento(paymentId);
        if (pg.isEmpty() || !pg.get().aprovado()) {
            return;
        }
        String ref = pg.get().token();
        if (ref != null && !ref.isBlank() && !ref.equals(token)) {
            return;
        }
        baixarPorToken(token, pg.get());
    }

    public void notificacao(String topic, String id, String corpo) {
        String paymentId = id;
        if (corpo != null && !corpo.isBlank() && corpo.strip().startsWith("{")) {
            try {
                Map<String, Object> json = JsonParserFactory.getJsonParser().parseMap(corpo);
                Object data = json.get("data");
                if (data instanceof Map<?, ?> m && m.get("id") != null) {
                    paymentId = String.valueOf(m.get("id"));
                }
                String tipo = texto(json.get("type"));
                if (tipo.isBlank()) {
                    tipo = texto(json.get("topic"));
                }
                if (!tipo.isBlank()) {
                    topic = tipo;
                }
            } catch (Exception ignored) {
                // IPN clássico usa query string
            }
        }
        if (topic != null && !topic.isBlank()
                && !"payment".equalsIgnoreCase(topic)
                && !"order".equalsIgnoreCase(topic)) {
            return;
        }
        var pg = MercadoPagoCheckout.ehPedido(paymentId)
                ? mercadoPago.pedido(paymentId)
                : mercadoPago.pagamento(paymentId);
        if (pg.isEmpty() || !pg.get().aprovado()) {
            return;
        }
        String token = pg.get().token();
        if (token == null || token.isBlank()) {
            return;
        }
        baixarPorToken(token, pg.get());
    }

    public void baixarPorToken(String token) {
        baixarPorToken(token, null);
    }

    public void baixarPorToken(String token, MercadoPagoCheckout.Pagamento pg) {
        tx.executeWithoutResult(status -> repo.findByToken(token).ifPresent(c -> baixar(c, pg)));
    }

    private void baixar(Cobranca c) {
        baixar(c, null);
    }

    private void baixar(Cobranca c, MercadoPagoCheckout.Pagamento pg) {
        if (c.getStatus() == StatusCobranca.PAGA) {
            return;
        }
        if (c.getStatus() == StatusCobranca.CANCELADA) {
            return;
        }
        if (pg != null && pg.token() != null && !pg.token().isBlank() && !pg.token().equals(c.getToken())) {
            return;
        }
        c.setStatus(StatusCobranca.PAGA);
        c.setPagoEm(Instant.now());
        if (pg != null) {
            c.setMetodo(pg.metodoClinica());
        }
        repo.save(c);
        if (c.getSessao() != null) {
            Sessao s = c.getSessao().getId() == null ? c.getSessao()
                    : sessoes.findComRelacoes(c.getSessao().getId()).orElse(c.getSessao());
            s.setPago(true);
            s.setValorCentavos(c.getValorCentavos());
            s.setMetodo(c.getMetodo());
            sessoes.save(s);
        }
    }

    private static String texto(Object v) {
        return v == null ? "" : String.valueOf(v);
    }
}
