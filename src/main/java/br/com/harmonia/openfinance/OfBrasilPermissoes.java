package br.com.harmonia.openfinance;

import java.util.List;

/**
 * Agrupamentos de Dados Cadastrais e Transacionais (DC) do Open Finance Brasil:
 * contas — saldos, limites e extratos.
 */
public final class OfBrasilPermissoes {

    private OfBrasilPermissoes() {
    }

    public static List<String> contas() {
        return List.of(
                "ACCOUNTS_READ",
                "ACCOUNTS_BALANCES_READ",
                "ACCOUNTS_TRANSACTIONS_READ",
                "ACCOUNTS_OVERDRAFT_LIMITS_READ",
                "RESOURCES_READ"
        );
    }

    public static List<Rotulo> rotulosContas() {
        return List.of(
                new Rotulo("Dados da conta", "ACCOUNTS_READ"),
                new Rotulo("Saldos", "ACCOUNTS_BALANCES_READ"),
                new Rotulo("Extratos", "ACCOUNTS_TRANSACTIONS_READ"),
                new Rotulo("Limites", "ACCOUNTS_OVERDRAFT_LIMITS_READ")
        );
    }

    public record Rotulo(String nome, String permission) {
        public String getNome() {
            return nome;
        }

        public String getPermission() {
            return permission;
        }
    }
}
