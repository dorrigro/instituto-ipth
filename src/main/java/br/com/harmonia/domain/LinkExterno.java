package br.com.harmonia.domain;

import java.net.URI;
import java.util.Locale;

public final class LinkExterno {

    private LinkExterno() {
    }

    public static boolean mercadopago(String url) {
        if (url == null || url.isBlank() || url.length() > 500) {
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
            return host.toLowerCase(Locale.ROOT).matches("([a-z0-9-]+\\.)*mercadopago\\.com(\\.br)?");
        } catch (Exception e) {
            return false;
        }
    }
}
