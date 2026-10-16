package br.com.harmonia.pagamento;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;
import java.util.Locale;

@ConfigurationProperties(prefix = "harmonia.pagamentos")
public class PagamentoProperties {

    private String publicBaseUrl = "https://sysipth.com.br";
    private final Sicredi sicredi = new Sicredi();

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

    public Sicredi getSicredi() {
        return sicredi;
    }

    public boolean sicrediConfigurado() {
        Sicredi s = sicredi;
        return preenchido(s.clientId)
                && preenchido(s.clientSecret)
                && preenchido(s.chavePix)
                && preenchido(s.certP12)
                && hostSicredi(s.apiBase)
                && hostSicredi(s.tokenUrl);
    }

    public static boolean hostSicredi(String url) {
        if (url == null || url.isBlank() || url.length() > 300) {
            return false;
        }
        try {
            URI u = URI.create(url.strip());
            if (!"https".equalsIgnoreCase(u.getScheme()) || u.getUserInfo() != null) {
                return false;
            }
            String host = u.getHost();
            if (host == null) {
                return false;
            }
            host = host.toLowerCase(Locale.ROOT);
            return "api-pix.sicredi.com.br".equals(host) || host.endsWith(".sicredi.com.br");
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean preenchido(String v) {
        return v != null && !v.isBlank();
    }

    public static class Sicredi {
        private String clientId = "";
        private String clientSecret = "";
        private String chavePix = "";
        private String certP12 = "";
        private String certSenha = "";
        private String apiBase = "https://api-pix.sicredi.com.br/api/v2";
        private String tokenUrl = "https://api-pix.sicredi.com.br/oauth/token";
        private int expiracaoSegundos = 86400;

        public String getClientId() {
            return clientId;
        }

        public void setClientId(String clientId) {
            this.clientId = clientId;
        }

        public String getClientSecret() {
            return clientSecret;
        }

        public void setClientSecret(String clientSecret) {
            this.clientSecret = clientSecret;
        }

        public String getChavePix() {
            return chavePix;
        }

        public void setChavePix(String chavePix) {
            this.chavePix = chavePix;
        }

        public String getCertP12() {
            return certP12;
        }

        public void setCertP12(String certP12) {
            this.certP12 = certP12;
        }

        public String getCertSenha() {
            return certSenha;
        }

        public void setCertSenha(String certSenha) {
            this.certSenha = certSenha;
        }

        public String getApiBase() {
            return apiBase == null ? "" : apiBase.strip().replaceAll("/+$", "");
        }

        public void setApiBase(String apiBase) {
            this.apiBase = apiBase;
        }

        public String getTokenUrl() {
            return tokenUrl == null ? "" : tokenUrl.strip();
        }

        public void setTokenUrl(String tokenUrl) {
            this.tokenUrl = tokenUrl;
        }

        public int getExpiracaoSegundos() {
            if (expiracaoSegundos < 60 || expiracaoSegundos > 864000) {
                return 86400;
            }
            return expiracaoSegundos;
        }

        public void setExpiracaoSegundos(int expiracaoSegundos) {
            this.expiracaoSegundos = expiracaoSegundos;
        }
    }
}
