package br.com.harmonia.domain;

public enum TipoLancamento {
    ENTRADA("Entrada"),
    SAIDA("Retirada");

    private final String rotulo;

    TipoLancamento(String rotulo) {
        this.rotulo = rotulo;
    }

    public String getRotulo() {
        return rotulo;
    }
}
