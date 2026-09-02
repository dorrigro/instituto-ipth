package br.com.harmonia.domain;

public enum OrigemLancamento {
    CLINICA("Clínica"),
    OPEN_FINANCE("Open Finance");

    private final String rotulo;

    OrigemLancamento(String rotulo) {
        this.rotulo = rotulo;
    }

    public String getRotulo() {
        return rotulo;
    }
}
