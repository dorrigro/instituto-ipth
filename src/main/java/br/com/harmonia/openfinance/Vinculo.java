package br.com.harmonia.openfinance;

public record Vinculo(String itemId, String accountId, String banco, String agencia, String numero, long saldoCentavos, String logoUrl) {
}
