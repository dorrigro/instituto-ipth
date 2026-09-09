package br.com.harmonia.pagamento;

import br.com.harmonia.service.NegocioException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Checkout Pro do Mercado Pago para cobrança no cartão com parcelamento.
 */
@Component
public class MercadoPagoCheckout {

    private static final Logger LOG = LoggerFactory.getLogger(MercadoPagoCheckout.class);

    private final PagamentoProperties props;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(12)).build();

    public MercadoPagoCheckout(PagamentoProperties props) {
        this.props = props;
    }

    public boolean configurado() {
        return props.mercadoPagoConfigurado();
    }

    public Preferencia criar(String titulo, int valorCentavos, int parcelas, String token, String retornoOk, String retornoFalha) {
        if (!configurado()) {
            return Preferencia.vazia();
        }
        if (valorCentavos <= 0) {
            throw new NegocioException("Informe o valor da cobrança no cartão.");
        }
        double reais = valorCentavos / 100.0;
        String notif = props.getPublicBaseUrl().replaceAll("/+$", "") + "/api/cobrancas/notificacao";
        String corpo = "{"
                + "\"items\":[{\"title\":\"" + esc(titulo) + "\",\"quantity\":1,\"currency_id\":\"BRL\",\"unit_price\":"
                + String.format(Locale.US, "%.2f", reais) + "}],"
                + "\"payment_methods\":{\"installments\":" + parcelas + ",\"default_installments\":" + parcelas
                + ",\"excluded_payment_types\":[{\"id\":\"ticket\"},{\"id\":\"atm\"}]},"
                + "\"back_urls\":{\"success\":\"" + esc(retornoOk) + "\",\"pending\":\"" + esc(retornoFalha)
                + "\",\"failure\":\"" + esc(retornoFalha) + "\"},"
                + "\"auto_return\":\"approved\","
                + "\"external_reference\":\"" + esc(token) + "\"";
        if (notif.startsWith("https://")) {
            corpo += ",\"notification_url\":\"" + esc(notif) + "\"";
        }
        corpo += "}";
        try {
            HttpResponse<String> r = http.send(HttpRequest.newBuilder(URI.create("https://api.mercadopago.com/checkout/preferences"))
                    .timeout(Duration.ofSeconds(20))
                    .header("Authorization", "Bearer " + props.getMercadoPago().getAccessToken().strip())
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(corpo))
                    .build(), HttpResponse.BodyHandlers.ofString());
            if (r.statusCode() >= 400 || r.body() == null) {
                LOG.warn("Mercado Pago recusou a preferência ({})", r.statusCode());
                throw new NegocioException("A operadora de cartão recusou a geração da cobrança.");
            }
            Map<String, Object> json = JsonParserFactory.getJsonParser().parseMap(r.body());
            String id = texto(json.get("id"));
            String url = texto(json.get("init_point"));
            if (url == null || url.isBlank()) {
                url = texto(json.get("sandbox_init_point"));
            }
            if (url == null || url.isBlank()) {
                throw new NegocioException("A operadora não devolveu o link de pagamento.");
            }
            return new Preferencia(id, url);
        } catch (NegocioException e) {
            throw e;
        } catch (Exception e) {
            LOG.warn("Mercado Pago indisponível ({})", e.getMessage());
            throw new NegocioException("Não foi possível falar com a operadora de cartão.");
        }
    }

    private static String texto(Object v) {
        return v == null ? "" : String.valueOf(v);
    }

    private static String esc(String v) {
        if (v == null) {
            return "";
        }
        return v.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    public record Preferencia(String id, String checkoutUrl) {
        static Preferencia vazia() {
            return new Preferencia(null, null);
        }

        public boolean temCheckout() {
            return checkoutUrl != null && !checkoutUrl.isBlank();
        }
    }

    public Optional<Pagamento> pagamento(String paymentId) {
        if (!configurado() || paymentId == null || paymentId.isBlank()) {
            return Optional.empty();
        }
        try {
            HttpResponse<String> r = http.send(HttpRequest.newBuilder(
                            URI.create("https://api.mercadopago.com/v1/payments/" + paymentId.strip()))
                    .timeout(Duration.ofSeconds(20))
                    .header("Authorization", "Bearer " + props.getMercadoPago().getAccessToken().strip())
                    .header("Accept", "application/json")
                    .GET()
                    .build(), HttpResponse.BodyHandlers.ofString());
            if (r.statusCode() >= 400 || r.body() == null || r.body().isBlank()) {
                return Optional.empty();
            }
            Map<String, Object> json = JsonParserFactory.getJsonParser().parseMap(r.body());
            return Optional.of(new Pagamento(texto(json.get("status")), texto(json.get("external_reference"))));
        } catch (Exception e) {
            LOG.warn("Consulta de pagamento Mercado Pago falhou ({})", e.getMessage());
            return Optional.empty();
        }
    }

    public record Pagamento(String status, String token) {
        public boolean aprovado() {
            return "approved".equalsIgnoreCase(status);
        }
    }
}
