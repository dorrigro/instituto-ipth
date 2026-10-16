package br.com.harmonia.pagamento;

import br.com.harmonia.domain.MetodoPagamento;
import br.com.harmonia.service.NegocioException;
import com.mercadopago.client.order.OrderClient;
import com.mercadopago.client.order.OrderConfigRequest;
import com.mercadopago.client.order.OrderCreateRequest;
import com.mercadopago.client.order.OrderItemRequest;
import com.mercadopago.client.order.OrderOnlineConfig;
import com.mercadopago.client.order.OrderPayerRequest;
import com.mercadopago.client.order.OrderPaymentMethodConfig;
import com.mercadopago.client.payment.PaymentClient;
import com.mercadopago.core.MPRequestOptions;
import com.mercadopago.exceptions.MPApiException;
import com.mercadopago.resources.order.Order;
import com.mercadopago.resources.order.OrderPayment;
import com.mercadopago.resources.order.OrderPaymentMethod;
import com.mercadopago.resources.order.OrderTransaction;
import com.mercadopago.resources.payment.Payment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Checkout Pro via Orders API ({@code POST /v1/orders}): Pix, cartão e demais meios.
 */
@Component
public class MercadoPagoCheckout {

    private static final Logger LOG = LoggerFactory.getLogger(MercadoPagoCheckout.class);

    private final PagamentoProperties props;
    private final OrderClient pedidos = new OrderClient();
    private final PaymentClient pagamentos = new PaymentClient();

    public MercadoPagoCheckout(PagamentoProperties props) {
        this.props = props;
    }

    public boolean configurado() {
        return props.mercadoPagoConfigurado();
    }

    public Preferencia criar(String titulo, int valorCentavos, int parcelas, String token,
                             String successUrl, String pendingUrl, String failureUrl, String email,
                             MetodoPagamento metodo) {
        if (!configurado()) {
            return Preferencia.vazia();
        }
        if (valorCentavos <= 0) {
            throw new NegocioException("Informe o valor da cobrança.");
        }
        boolean pix = metodo == MetodoPagamento.PIX;
        int n = pix ? 1 : Math.min(12, Math.max(1, parcelas));
        String valor = String.format(Locale.US, "%.2f", valorCentavos / 100.0);
        String notif = props.getPublicBaseUrl() + "/api/cobrancas/notificacao";
        boolean https = successUrl != null && successUrl.startsWith("https://");
        OrderOnlineConfig.OrderOnlineConfigBuilder online = OrderOnlineConfig.builder();
        if (https) {
            online.successUrl(successUrl)
                    .pendingUrl(pendingUrl)
                    .failureUrl(failureUrl)
                    .autoReturn("approved");
            if (notif.startsWith("https://")) {
                online.callbackUrl(notif);
            }
        }
        OrderPaymentMethodConfig.OrderPaymentMethodConfigBuilder meios = OrderPaymentMethodConfig.builder()
                .maxInstallments(pix ? 1 : 12)
                .defaultInstallments(n);
        if (pix) {
            meios.defaultId("pix");
        }
        OrderCreateRequest.OrderCreateRequestBuilder corpo = OrderCreateRequest.builder()
                .type("online")
                .processingMode("manual")
                .captureMode("automatic_async")
                .totalAmount(valor)
                .externalReference(token)
                .description(titulo)
                .expirationTime("P3D")
                .items(List.of(OrderItemRequest.builder()
                        .title(titulo)
                        .description(titulo)
                        .categoryId("services")
                        .quantity(1)
                        .unitPrice(valor)
                        .build()))
                .config(OrderConfigRequest.builder()
                        .statementDescriptor("IPTH")
                        .paymentMethod(meios.build())
                        .online(online.build())
                        .build());
        if (emailValido(email)) {
            corpo.payer(OrderPayerRequest.builder().email(email.strip()).build());
        }
        try {
            Order pedido = pedidos.create(corpo.build(), opcoes(token));
            String url = pedido.getCheckoutUrl();
            if (url == null || url.isBlank() || !br.com.harmonia.domain.LinkExterno.mercadopago(url)) {
                throw new NegocioException("A operadora não devolveu o link de pagamento.");
            }
            return new Preferencia(pedido.getId(), url);
        } catch (NegocioException e) {
            throw e;
        } catch (MPApiException e) {
            LOG.warn("Mercado Pago recusou o pedido ({}) {}", e.getStatusCode(), trecho(corpoApi(e)));
            throw new NegocioException("O Checkout Pro recusou a geração da cobrança. Confira o token e a URL pública.");
        } catch (Exception e) {
            LOG.warn("Mercado Pago indisponível ({})", e.getMessage());
            throw new NegocioException("Não foi possível falar com o Checkout Pro.");
        }
    }

    public Optional<Pagamento> pagamento(String paymentId) {
        if (!configurado() || paymentId == null || paymentId.isBlank()) {
            return Optional.empty();
        }
        if (ehPedido(paymentId)) {
            return pedido(paymentId);
        }
        Long id = longo(paymentId);
        if (id == null) {
            return Optional.empty();
        }
        try {
            Payment pg = pagamentos.get(id, opcoes(null));
            if (pg == null) {
                return Optional.empty();
            }
            return Optional.of(new Pagamento(
                    texto(pg.getStatus()),
                    texto(pg.getExternalReference()),
                    texto(pg.getPaymentMethodId()),
                    texto(pg.getPaymentTypeId())));
        } catch (Exception e) {
            LOG.warn("Consulta de pagamento Mercado Pago falhou ({})", e.getMessage());
            return Optional.empty();
        }
    }

    public Optional<Pagamento> pedido(String orderId) {
        if (!configurado() || orderId == null || orderId.isBlank()) {
            return Optional.empty();
        }
        try {
            Order o = pedidos.get(orderId.strip(), opcoes(null));
            if (o == null) {
                return Optional.empty();
            }
            Pagamento doPagamento = doPedido(o);
            if (doPagamento != null) {
                return Optional.of(doPagamento);
            }
            String status = texto(o.getStatus());
            if ("processed".equalsIgnoreCase(status) || "accredited".equalsIgnoreCase(o.getStatusDetail())) {
                return Optional.of(new Pagamento("approved", texto(o.getExternalReference()), "", ""));
            }
            return Optional.of(new Pagamento(status, texto(o.getExternalReference()), "", ""));
        } catch (Exception e) {
            LOG.warn("Consulta de pedido Mercado Pago falhou ({})", e.getMessage());
            return Optional.empty();
        }
    }

    private static Pagamento doPedido(Order o) {
        OrderTransaction tx = o.getTransactions();
        if (tx == null || tx.getPayments() == null || tx.getPayments().isEmpty()) {
            return null;
        }
        for (OrderPayment pg : tx.getPayments()) {
            if (pg != null && "approved".equalsIgnoreCase(texto(pg.getStatus()))) {
                OrderPaymentMethod m = pg.getPaymentMethod();
                return new Pagamento(
                        texto(pg.getStatus()),
                        texto(o.getExternalReference()),
                        m == null ? "" : texto(m.getId()),
                        m == null ? "" : texto(m.getType()));
            }
        }
        OrderPayment primeiro = tx.getPayments().getFirst();
        OrderPaymentMethod m = primeiro.getPaymentMethod();
        return new Pagamento(
                texto(primeiro.getStatus()),
                texto(o.getExternalReference()),
                m == null ? "" : texto(m.getId()),
                m == null ? "" : texto(m.getType()));
    }

    private MPRequestOptions opcoes(String idempotencia) {
        MPRequestOptions.MPRequestOptionsBuilder b = MPRequestOptions.builder()
                .accessToken(props.getMercadoPago().getAccessToken().strip())
                .connectionTimeout(12_000)
                .socketTimeout(20_000);
        if (idempotencia != null && !idempotencia.isBlank()) {
            b.customHeaders(Map.of("X-Idempotency-Key", idempotencia));
        }
        return b.build();
    }

    public static boolean ehPedido(String id) {
        String t = id == null ? "" : id.strip();
        return t.regionMatches(true, 0, "ORD", 0, 3);
    }

    private static boolean emailValido(String email) {
        if (email == null) {
            return false;
        }
        String t = email.strip();
        return t.contains("@") && t.length() > 5 && !"—".equals(t);
    }

    private static Long longo(String v) {
        try {
            return Long.parseLong(v.strip());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String corpoApi(MPApiException e) {
        if (e.getApiResponse() == null) {
            return "";
        }
        return e.getApiResponse().getContent();
    }

    private static String trecho(String corpo) {
        if (corpo == null || corpo.isBlank()) {
            return "";
        }
        String t = corpo.replace('\n', ' ').strip();
        return t.length() > 240 ? t.substring(0, 240) : t;
    }

    private static String texto(String v) {
        return v == null ? "" : v;
    }

    public record Preferencia(String id, String checkoutUrl) {
        static Preferencia vazia() {
            return new Preferencia(null, null);
        }

        public boolean temCheckout() {
            return checkoutUrl != null && !checkoutUrl.isBlank();
        }
    }

    public record Pagamento(String status, String token, String metodoId, String tipoId) {
        public boolean aprovado() {
            return "approved".equalsIgnoreCase(status);
        }

        public MetodoPagamento metodoClinica() {
            String m = (metodoId == null ? "" : metodoId).toLowerCase(Locale.ROOT);
            String t = (tipoId == null ? "" : tipoId).toLowerCase(Locale.ROOT);
            if (m.contains("pix") || t.contains("bank_transfer") || t.contains("account_money")) {
                return MetodoPagamento.PIX;
            }
            if (t.contains("ticket") || m.contains("bol") || m.contains("pec") || t.contains("atm")) {
                return MetodoPagamento.TRANSFERENCIA;
            }
            return MetodoPagamento.CARTAO;
        }
    }
}
