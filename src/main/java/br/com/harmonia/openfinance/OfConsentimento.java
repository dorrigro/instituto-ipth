package br.com.harmonia.openfinance;

import java.time.Instant;

public final class OfConsentimento {

    public enum Status {
        AWAITING_AUTHORISATION,
        AUTHORISED,
        REJECTED
    }

    private final String state;
    private final String consentId;
    private final Long contaId;
    private final String bancoId;
    private final Instant expira;
    private Status status = Status.AWAITING_AUTHORISATION;

    public OfConsentimento(String state, String consentId, Long contaId, String bancoId, Instant expira) {
        this.state = state;
        this.consentId = consentId;
        this.contaId = contaId;
        this.bancoId = bancoId;
        this.expira = expira;
    }

    public String state() {
        return state;
    }

    public String consentId() {
        return consentId;
    }

    public Long contaId() {
        return contaId;
    }

    public String bancoId() {
        return bancoId;
    }

    public Instant expira() {
        return expira;
    }

    public Status status() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public boolean vencido() {
        return Instant.now().isAfter(expira);
    }
}
