package br.com.harmonia.domain;

public enum Papel {
    ADMINISTRADOR,
    FINANCEIRO,
    RECEPCAO,
    TERAPEUTA;

    public String getRotulo() {
        return name();
    }
}
