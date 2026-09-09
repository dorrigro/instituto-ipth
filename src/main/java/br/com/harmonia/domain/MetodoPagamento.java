package br.com.harmonia.domain;

import java.util.List;

public enum MetodoPagamento {
    PIX("Pix"),
    DINHEIRO("Dinheiro"),
    CARTAO("Cartão"),
    TRANSFERENCIA("Transferência");

    private final String rotulo;

    MetodoPagamento(String rotulo) {
        this.rotulo = rotulo;
    }

    public String getRotulo() {
        return rotulo;
    }

    public static List<MetodoPagamento> daRecepcao() {
        return List.of(PIX, CARTAO, DINHEIRO);
    }
}
