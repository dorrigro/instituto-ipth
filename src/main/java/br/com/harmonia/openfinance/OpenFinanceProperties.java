package br.com.harmonia.openfinance;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "harmonia.openfinance")
public class OpenFinanceProperties {

    private boolean enabled = false;
    private String provider = "sandbox";
    private long pollMs = 15000;
    private String redirectUri = "http://127.0.0.1:8080/financeiro/open-finance/retorno";
    private final Pluggy pluggy = new Pluggy();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getProvider() {
        return provider == null ? "sandbox" : provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }

    public long getPollMs() {
        return pollMs;
    }

    public void setPollMs(long pollMs) {
        this.pollMs = pollMs;
    }

    public String getRedirectUri() {
        return redirectUri == null || redirectUri.isBlank()
                ? "http://127.0.0.1:8080/financeiro/open-finance/retorno"
                : redirectUri;
    }

    public void setRedirectUri(String redirectUri) {
        this.redirectUri = redirectUri;
    }

    public Pluggy getPluggy() {
        return pluggy;
    }

    public boolean pluggyConfigurado() {
        return "pluggy".equalsIgnoreCase(getProvider())
                && pluggy.getClientId() != null && !pluggy.getClientId().isBlank()
                && pluggy.getClientSecret() != null && !pluggy.getClientSecret().isBlank();
    }

    public static class Pluggy {
        private String baseUrl = "https://api.pluggy.ai";
        private String clientId = "";
        private String clientSecret = "";

        public String getBaseUrl() {
            return baseUrl;
        }

        public void setBaseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
        }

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
    }
}
