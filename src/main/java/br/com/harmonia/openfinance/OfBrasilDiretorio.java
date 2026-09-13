package br.com.harmonia.openfinance;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * API pública do Diretório (sem mTLS), conforme
 * https://openfinancebrasil.atlassian.net/wiki/spaces/OF/pages/941820454
 * Cache local de 900s (Cache-Control max-age do /participants).
 */
@Component
public class OfBrasilDiretorio {

    private static final Logger LOG = LoggerFactory.getLogger(OfBrasilDiretorio.class);
    static final String PARTICIPANTES = "https://data.directory.openbankingbrasil.org.br/participants";

    private final OpenFinanceProperties props;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
    private final Map<String, String> discoveryPorBanco = new ConcurrentHashMap<>();
    private final Map<String, String> nomePorBanco = new ConcurrentHashMap<>();
    private final Map<String, String> apiContasPorBanco = new ConcurrentHashMap<>();
    private volatile Instant expira = Instant.EPOCH;
    private volatile boolean ok;
    private volatile boolean carregando;

    public OfBrasilDiretorio(OpenFinanceProperties props) {
        this.props = props;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void aoSubir() {
        if (!props.isEnabled()) {
            return;
        }
        pedirAtualizacao();
    }

    public Optional<String> discovery(String bancoId) {
        pedirAtualizacao();
        return Optional.ofNullable(discoveryPorBanco.get(bancoId));
    }

    public Optional<String> nomeOficial(String bancoId) {
        pedirAtualizacao();
        return Optional.ofNullable(nomePorBanco.get(bancoId));
    }

    public Optional<String> apiContas(String bancoId) {
        pedirAtualizacao();
        return Optional.ofNullable(apiContasPorBanco.get(bancoId));
    }

    public boolean carregado() {
        pedirAtualizacao();
        return ok;
    }

    private void pedirAtualizacao() {
        if (props == null || !props.isEnabled()) {
            return;
        }
        if (carregando) {
            return;
        }
        if (ok && Instant.now().isBefore(expira)) {
            return;
        }
        Thread t = new Thread(this::garantir, "of-diretorio");
        t.setDaemon(true);
        t.start();
    }

    private void garantir() {
        synchronized (this) {
            if (ok && Instant.now().isBefore(expira)) {
                return;
            }
            if (carregando) {
                return;
            }
            carregando = true;
        }
        try {
            HttpResponse<String> r = http.send(HttpRequest.newBuilder(URI.create(PARTICIPANTES))
                    .header("Accept", "application/json")
                    .header("User-Agent", "Harmonia-IPTH/1.0 (Open Finance Brasil Directory)")
                    .timeout(Duration.ofSeconds(25))
                    .GET()
                    .build(), HttpResponse.BodyHandlers.ofString());
            if (r.statusCode() >= 400 || r.body() == null || r.body().isBlank()) {
                throw new IllegalStateException("HTTP " + r.statusCode());
            }
            ler(r.body());
            ok = !discoveryPorBanco.isEmpty();
            expira = Instant.now().plusSeconds(900);
            LOG.info("Open Finance Brasil: Diretório /participants com {} transmissoras de contas.",
                    discoveryPorBanco.size());
        } catch (Exception e) {
            LOG.warn("Open Finance Brasil: falha ao ler /participants ({})", e.getMessage());
            expira = Instant.now().plusSeconds(60);
        } finally {
            carregando = false;
        }
    }

    private void ler(String body) {
        discoveryPorBanco.clear();
        nomePorBanco.clear();
        apiContasPorBanco.clear();
        int from = 0;
        while (true) {
            int api = indexOfAccounts(body, from);
            if (api < 0) {
                break;
            }
            int start = Math.max(0, api - 10_000);
            String janela = body.substring(start, api);
            String depois = body.substring(api, Math.min(body.length(), api + 4_000));
            String friendly = ultimoCampo(janela, "CustomerFriendlyName");
            String disc = ultimoCampo(janela, "OpenIDDiscoveryDocument");
            String accountsApi = primeiroCampo(depois, "ApiEndpoint");
            String chave = casar(friendly);
            if (chave != null && (!disc.isBlank() || !accountsApi.isBlank())) {
                guardar(chave, friendly, disc, accountsApi);
            }
            from = api + 16;
        }
    }

    private void guardar(String chave, String friendly, String disc, String accountsApi) {
        String atual = nomePorBanco.get(chave);
        if (atual == null || (pj(friendly) && !pj(atual))) {
            if (!disc.isBlank()) {
                discoveryPorBanco.put(chave, disc);
            }
            nomePorBanco.put(chave, friendly);
            if (accountsApi != null && !accountsApi.isBlank()) {
                apiContasPorBanco.put(chave, accountsApi);
            }
        }
    }

    private static boolean pj(String nome) {
        String n = nome.toLowerCase(Locale.ROOT);
        return n.contains("jurídica") || n.contains("juridica") || n.contains(" pj")
                || n.endsWith(" pj") || n.contains("pessoa juridica") || n.contains("pessoa jurídica");
    }

    private static int indexOfAccounts(String body, int from) {
        int a = body.indexOf("\"ApiFamilyType\":\"accounts\"", from);
        int b = body.indexOf("\"ApiFamilyType\": \"accounts\"", from);
        if (a < 0) {
            return b;
        }
        if (b < 0) {
            return a;
        }
        return Math.min(a, b);
    }

    private static String primeiroCampo(String s, String nome) {
        return campo(s, nome, false);
    }

    private static String ultimoCampo(String s, String nome) {
        return campo(s, nome, true);
    }

    private static String campo(String s, String nome, boolean ultimo) {
        String key = "\"" + nome + "\"";
        int i = ultimo ? s.lastIndexOf(key) : s.indexOf(key);
        if (i < 0) {
            return "";
        }
        int colon = s.indexOf(':', i + key.length());
        if (colon < 0) {
            return "";
        }
        int q = s.indexOf('"', colon + 1);
        if (q < 0) {
            return "";
        }
        StringBuilder v = new StringBuilder();
        for (int p = q + 1; p < s.length(); p++) {
            char c = s.charAt(p);
            if (c == '\\' && p + 1 < s.length()) {
                v.append(s.charAt(p + 1));
                p++;
                continue;
            }
            if (c == '"') {
                break;
            }
            v.append(c);
        }
        return v.toString();
    }

    private static String casar(String friendly) {
        String n = friendly == null ? "" : friendly.toLowerCase(Locale.ROOT);
        if (n.contains("nubank") || n.contains("nu pagamentos")) {
            return "nubank";
        }
        if (n.contains("bradesco")) {
            return "bradesco";
        }
        if (n.contains("banco do brasil") || n.equals("bb")) {
            return "bb";
        }
        if (n.contains("caixa")) {
            return "caixa";
        }
        if (n.contains("santander")) {
            return "santander";
        }
        if (n.contains("itaú") || n.contains("itau")) {
            return "itau";
        }
        if (n.contains("inter") && !n.contains("international")) {
            return "inter";
        }
        if (n.contains("c6")) {
            return "c6";
        }
        if (n.contains("sicoob")) {
            return "sicoob";
        }
        if (n.contains("sicredi")) {
            return "sicredi";
        }
        if (n.contains("picpay")) {
            return "picpay";
        }
        if (n.contains("original")) {
            return "original";
        }
        return null;
    }
}
