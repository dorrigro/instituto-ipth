package br.com.harmonia.openfinance;

import br.com.harmonia.service.OpenFinanceService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class OpenFinanceSincronizador {

    private final OpenFinanceService openFinance;

    public OpenFinanceSincronizador(OpenFinanceService openFinance) {
        this.openFinance = openFinance;
    }

    @Scheduled(fixedDelayString = "${harmonia.openfinance.poll-ms:15000}")
    public void puxar() {
        openFinance.sincronizarTodas();
    }
}
