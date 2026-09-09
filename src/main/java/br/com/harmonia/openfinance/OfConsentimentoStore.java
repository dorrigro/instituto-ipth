package br.com.harmonia.openfinance;

import br.com.harmonia.service.NegocioException;
import org.springframework.stereotype.Component;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class OfConsentimentoStore {

    private final Map<String, OfConsentimento> pedidos = new ConcurrentHashMap<>();

    public void guardar(OfConsentimento pedido) {
        limpar();
        pedidos.put(pedido.state(), pedido);
    }

    public OfConsentimento exigir(String state) {
        limpar();
        OfConsentimento p = state == null ? null : pedidos.get(state);
        if (p == null || p.vencido()) {
            throw new NegocioException("O pedido de consentimento expirou. Autorize o banco novamente.");
        }
        return p;
    }

    public OfConsentimento consumir(String state) {
        OfConsentimento p = exigir(state);
        pedidos.remove(state);
        return p;
    }

    private void limpar() {
        Iterator<Map.Entry<String, OfConsentimento>> it = pedidos.entrySet().iterator();
        while (it.hasNext()) {
            if (it.next().getValue().vencido()) {
                it.remove();
            }
        }
    }
}
