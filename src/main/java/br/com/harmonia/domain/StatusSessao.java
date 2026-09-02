package br.com.harmonia.domain;

public enum StatusSessao {
    AGENDADA("Agendada"),
    CONFIRMADA("Confirmada"),
    AGUARDANDO("Aguardando atendimento"),
    PRESENTE("Em atendimento"),
    CONCLUIDA("Concluída"),
    REMARCADA("Remarcada"),
    CANCELADA("Cancelada"),
    FALTA("Falta");

    private final String rotulo;

    StatusSessao(String rotulo) {
        this.rotulo = rotulo;
    }

    public String getRotulo() {
        return rotulo;
    }
}
