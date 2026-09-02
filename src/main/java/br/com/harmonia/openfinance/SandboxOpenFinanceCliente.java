package br.com.harmonia.openfinance;

import br.com.harmonia.domain.ContaBancaria;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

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
        String id = itemId == null || itemId.isBlank() ? "sandbox-" + Instant.now().toEpochMilli() : itemId;
        return new Vinculo(id, "acc-" + id, "Itaú", null, null, 248_750, BancoMarca.local("Itaú"));
    }

    @Override
    public Snapshot puxar(ContaBancaria conta) {
        long slot = Instant.now().getEpochSecond() / 15;
        List<MovimentoOpenFinance> movs = new ArrayList<>();
        long saldo = 80_000;
        for (int dias = 360; dias >= 1; dias -= 8) {
            Instant quando = Instant.now().minus(dias, ChronoUnit.DAYS);
            boolean entrada = (conta.getId() + dias) % 3 != 0;
            long valor = 3_500 + (Math.abs(dias * 17) % 18_000);
            saldo = entrada ? saldo + valor : Math.max(0, saldo - valor);
            String desc = entrada ? "Pix recebido · histórico Open Finance" : "Pix enviado · histórico Open Finance";
            movs.add(new MovimentoOpenFinance(conta.getId() + "-h-" + dias, quando, desc, valor, entrada));
        }
        if (conta.getOfSyncSlot() < slot) {
            boolean entrada = (conta.getId() + slot) % 3 != 0;
            long valor = 2_500 + Math.abs(ThreadLocalRandom.current().nextInt(15_000));
            saldo = entrada ? saldo + valor : Math.max(0, saldo - valor);
            movs.add(new MovimentoOpenFinance(
                    conta.getId() + "-" + slot,
                    Instant.now(),
                    entrada ? "Pix recebido · Open Finance" : "Pix enviado · Open Finance",
                    valor,
                    entrada
            ));
            conta.setOfSyncSlot(slot);
        }
        return new Snapshot(saldo, movs);
    }
}
