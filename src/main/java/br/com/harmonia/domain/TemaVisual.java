package br.com.harmonia.domain;

public enum TemaVisual {
    AZUL("/img/logo-ipth-white.png"),
    VERDE("/img/logo-ipth-beige.png"),
    LILAS("/img/logo-ipth.png");

    private final String logo;

    TemaVisual(String logo) {
        this.logo = logo;
    }

    public String getLogo() {
        return logo;
    }

    public String getCss() {
        return "tema-" + name().toLowerCase();
    }
}
