package br.com.harmonia.domain;

public enum TipoFicha {
    TERAPIA("Terapia"),
    CONSTELACAO("Constelação");

    private final String rotulo;

    TipoFicha(String rotulo) {
        this.rotulo = rotulo;
    }

    public String getRotulo() {
        return rotulo;
    }
}
