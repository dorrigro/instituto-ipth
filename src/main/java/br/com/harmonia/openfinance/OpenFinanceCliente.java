package br.com.harmonia.openfinance;

import br.com.harmonia.domain.ContaBancaria;

public interface OpenFinanceCliente {

    boolean usaWidget();

    String tokenConexao(String referenciaUsuario);

    Vinculo aposConsentimento(String itemId);

    Snapshot puxar(ContaBancaria conta);
}
