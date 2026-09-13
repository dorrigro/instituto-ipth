package br.com.harmonia.pagamento;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "harmonia.pagamentos")
public class PagamentoProperties {

    private String publicBaseUrl = "https://sysipth.com.br";
    private final MercadoPago mercadoPago = new MercadoPago();

    public String getPublicBaseUrl() {
        String u = publicBaseUrl == null || publicBaseUrl.isBlank() ? "https://sysipth.com.br" : publicBaseUrl.strip();
        if (!u.contains("://")) {
            u = "https://" + u;
        }
        return u.replaceAll("/+$", "");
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
        private String publicKey = "";

        public String getAccessToken() {
            return accessToken;
        }

        public void setAccessToken(String accessToken) {
            this.accessToken = accessToken;
        }

        public String getPublicKey() {
            return publicKey;
        }

        public void setPublicKey(String publicKey) {
            this.publicKey = publicKey;
        }
    }
}
