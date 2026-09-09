package br.com.harmonia.openfinance;

import br.com.harmonia.domain.ContaBancaria;

import java.util.List;

/**
 * Sem saldo nem extrato inventados. Produção exige receptora no Diretório ou agregadora.
 */
public final class OfBrasilDcDados {

    private OfBrasilDcDados() {
    }

    public static OfBrasilInstituicao instituicaoDe(ContaBancaria conta) {
        String id = conta.getOfItemId();
        if (id != null && id.startsWith("banco:")) {
            String chave = id.substring(6);
            int extra = chave.indexOf(':');
            if (extra >= 0) {
                chave = chave.substring(0, extra);
            }
            return OfBrasilInstituicao.da(chave);
        }
        return OfBrasilInstituicao.porNome(conta.getBanco());
    }

    public static Vinculo vinculo(String itemId, OfBrasilInstituicao inst) {
        return new Vinculo(
                itemId,
                "acc-" + inst.getCompe() + "-" + inst.getId(),
                inst.getNome(),
                inst.getAgencia(),
                inst.getNumero(),
                0L,
                BancoMarca.local(inst.getNome())
        );
    }

    public static Snapshot snapshot(ContaBancaria conta) {
        return new Snapshot(0L, List.of());
    }
}
