package br.com.harmonia.pagamento;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "harmonia.pagamentos")
public class PagamentoProperties {

    private String publicBaseUrl = "http://127.0.0.1:8080";
    private final MercadoPago mercadoPago = new MercadoPago();

    public String getPublicBaseUrl() {
        return publicBaseUrl == null || publicBaseUrl.isBlank() ? "http://127.0.0.1:8080" : publicBaseUrl;
    }

    public void setPublicBaseUrl(String publicBaseUrl) {
        this.publicBaseUrl = publicBaseUrl;
    }

    public MercadoPago getMercadoPago() {
        return mercadoPago;
    }

    public boolean mercadoPagoConfigurado() {
        return mercadoPago.getAccessToken() != null && !mercadoPago.getAccessToken().isBlank();
    }

    public static class MercadoPago {
        private String accessToken = "";

        public String getAccessToken() {
            return accessToken;
        }

        public void setAccessToken(String accessToken) {
            this.accessToken = accessToken;
        }
    }
}
