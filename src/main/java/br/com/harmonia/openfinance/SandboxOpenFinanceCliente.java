package br.com.harmonia.openfinance;

import br.com.harmonia.domain.ContaBancaria;
import br.com.harmonia.service.NegocioException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnMissingBean(PluggyOpenFinanceCliente.class)
public class SandboxOpenFinanceCliente implements OpenFinanceCliente {

    @Override
    public boolean usaWidget() {
        return false;
    }

    @Override
    public String tokenConexao(String referenciaUsuario) {
        return "sandbox";
    }

    @Override
    public Vinculo aposConsentimento(String itemId) {
        if (itemId == null || itemId.isBlank() || !itemId.startsWith("banco:")) {
            throw new NegocioException("Autorize o banco para vincular esta conta.");
        }
        String chave = itemId.substring(6);
        int extra = chave.indexOf(':');
        if (extra >= 0) {
            chave = chave.substring(0, extra);
        }
        return OfBrasilDcDados.vinculo(itemId, OfBrasilInstituicao.da(chave));
    }

    @Override
    public Snapshot puxar(ContaBancaria conta) {
        return OfBrasilDcDados.snapshot(conta);
    }
}
