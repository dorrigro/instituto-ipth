package br.com.harmonia.openfinance;

import java.util.List;

public record Snapshot(long saldoCentavos, List<MovimentoOpenFinance> movimentos) {
}
