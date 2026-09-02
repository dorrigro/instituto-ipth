package br.com.harmonia.openfinance;

import java.time.Instant;

public record MovimentoOpenFinance(String idExterno, Instant quando, String descricao, long valorCentavos, boolean entrada) {
}
