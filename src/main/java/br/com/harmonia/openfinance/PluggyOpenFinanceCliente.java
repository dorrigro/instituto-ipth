package br.com.harmonia.openfinance;

import br.com.harmonia.domain.ContaBancaria;
import br.com.harmonia.service.NegocioException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.json.JsonParser;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
@ConditionalOnProperty(name = "harmonia.openfinance.enabled", havingValue = "true")
@ConditionalOnProperty(name = "harmonia.openfinance.provider", havingValue = "pluggy")
public class PluggyOpenFinanceCliente implements OpenFinanceCliente {

    private final OpenFinanceProperties props;
    private final JsonParser json = JsonParserFactory.getJsonParser();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(12)).build();
    private String apiKey;
    private Instant apiKeyExpira = Instant.EPOCH;

    public PluggyOpenFinanceCliente(OpenFinanceProperties props) {
        this.props = props;
    }

    @Override
    public boolean usaWidget() {
        return true;
    }

    @Override
    public String tokenConexao(String referenciaUsuario) {
        garantirCredenciais();
        Map<String, Object> n = post("/connect_token",
                "{\"options\":{"
                        + "\"clientUserId\":\"" + escapar(referenciaUsuario) + "\","
                        + "\"avoidDuplicates\":true,"
                        + "\"products\":[\"ACCOUNTS\",\"CREDIT_CARDS\",\"TRANSACTIONS\",\"IDENTITY\"]"
                        + "}}");
        String token = texto(n, "accessToken", "connectToken");
        if (token == null) {
            throw new NegocioException("A API Open Finance não devolveu o token de consentimento.");
        }
        return token;
    }

    @Override
    public Vinculo aposConsentimento(String itemId) {
        garantirCredenciais();
        if (itemId == null || itemId.isBlank()) {
            throw new NegocioException("Consentimento Open Finance incompleto.");
        }
        atualizarItem(itemId);
        Map<String, Object> item = get("/items/" + itemId);
        Map<String, Object> connector = mapa(item.get("connector"));
        String logo = primeiro(connector, "imageUrl", "imageUrlPng");
        String nomeBanco = primeiro(connector, "name", "institutionUrl");
        List<Map<String, Object>> results = lista(get("/accounts?itemId=" + itemId), "results");
        if (results.isEmpty()) {
            throw new NegocioException("Nenhuma conta bancária veio do Open Finance. Conclua o consentimento no banco.");
        }
        Map<String, Object> escolhida = results.get(0);
        for (Map<String, Object> a : results) {
            if ("BANK".equalsIgnoreCase(String.valueOf(a.getOrDefault("type", "")))) {
                escolhida = a;
                break;
            }
        }
        Map<String, Object> bank = mapa(escolhida.get("bankData"));
        String banco = primeiro(escolhida, "name", "marketingName");
        if (banco == null) {
            banco = nomeBanco;
        }
        return new Vinculo(
                itemId,
                String.valueOf(escolhida.get("id")),
                banco,
                primeiro(bank, "transferNumber", "agency"),
                primeiro(bank, "accountNumber", "closingDigits"),
                reaisParaCentavos(numero(escolhida.get("balance"))),
                BancoMarca.resolver(logo, banco)
        );
    }

    @Override
    public Snapshot puxar(ContaBancaria conta) {
        garantirCredenciais();
        atualizarItem(conta.getOfItemId());
        Map<String, Object> acc = get("/accounts/" + conta.getOfAccountId());
        long saldo = reaisParaCentavos(numero(acc.get("balance")));
        LocalDate de = LocalDate.now(ZoneOffset.UTC).minusYears(1);
        List<MovimentoOpenFinance> movs = new ArrayList<>();
        try {
            String next = "/v2/transactions?accountId=" + conta.getOfAccountId() + "&from=" + de + "&pageSize=500";
            while (next != null && !next.isBlank() && movs.size() < 2500) {
                Map<String, Object> page = get(pathRelativo(next));
                for (Map<String, Object> t : lista(page, "results")) {
                    if ("PENDING".equalsIgnoreCase(String.valueOf(t.getOrDefault("status", "")))) {
                        continue;
                    }
                    movs.add(paraMovimento(t));
                }
                Object n = page.get("next");
                next = n == null ? null : String.valueOf(n);
            }
        } catch (NegocioException e) {
            Map<String, Object> page = get("/transactions?accountId=" + conta.getOfAccountId() + "&from=" + de + "&pageSize=500");
            for (Map<String, Object> t : lista(page, "results")) {
                if ("PENDING".equalsIgnoreCase(String.valueOf(t.getOrDefault("status", "")))) {
                    continue;
                }
                movs.add(paraMovimento(t));
            }
        }
        return new Snapshot(saldo, movs);
    }

    private MovimentoOpenFinance paraMovimento(Map<String, Object> t) {
        double amount = numero(t.get("amount"));
        String type = String.valueOf(t.getOrDefault("type", ""));
        boolean entrada = "CREDIT".equalsIgnoreCase(type) || (!"DEBIT".equalsIgnoreCase(type) && amount > 0);
        Instant quando = Instant.now();
        try {
            quando = Instant.parse(String.valueOf(t.getOrDefault("date", Instant.now().toString())));
        } catch (Exception ignored) {
            // data do banco em formato inesperado
        }
        String desc = primeiro(t, "description", "descriptionRaw");
        if (desc == null) {
            desc = entrada ? "Entrada Open Finance" : "Retirada Open Finance";
        }
        return new MovimentoOpenFinance(String.valueOf(t.get("id")), quando, desc, reaisParaCentavos(amount), entrada);
    }

    private void atualizarItem(String itemId) {
        try {
            post("/items/" + itemId + "/refresh", "{}");
        } catch (NegocioException ignored) {
            // alguns conectores já estão atualizados
        }
    }

    private void garantirCredenciais() {
        if (!props.pluggyConfigurado()) {
            throw new NegocioException("Defina HARMONIA_PLUGGY_CLIENT_ID e HARMONIA_PLUGGY_CLIENT_SECRET para o Open Finance.");
        }
    }

    private String apiKey() {
        if (apiKey != null && Instant.now().isBefore(apiKeyExpira)) {
            return apiKey;
        }
        String body = "{\"clientId\":\"" + escapar(props.getPluggy().getClientId())
                + "\",\"clientSecret\":\"" + escapar(props.getPluggy().getClientSecret()) + "\"}";
        Map<String, Object> n = enviar(HttpRequest.newBuilder(uri("/auth"))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .timeout(Duration.ofSeconds(20))
                .build());
        apiKey = texto(n, "apiKey");
        if (apiKey == null || apiKey.isBlank()) {
            throw new NegocioException("Falha na autenticação da API Open Finance.");
        }
        apiKeyExpira = Instant.now().plusSeconds(90 * 60);
        return apiKey;
    }

    private Map<String, Object> get(String path) {
        return enviar(HttpRequest.newBuilder(uri(path))
                .header("Accept", "application/json")
                .header("X-API-KEY", apiKey())
                .GET()
                .timeout(Duration.ofSeconds(25))
                .build());
    }

    private Map<String, Object> post(String path, String body) {
        return enviar(HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .header("X-API-KEY", apiKey())
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .timeout(Duration.ofSeconds(25))
                .build());
    }

    private Map<String, Object> enviar(HttpRequest req) {
        try {
            HttpResponse<String> r = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (r.statusCode() >= 400) {
                throw new NegocioException("Open Finance recusou a consulta (" + r.statusCode() + ").");
            }
            if (r.body() == null || r.body().isBlank() || r.body().equals("{}")) {
                return Map.of();
            }
            return json.parseMap(r.body());
        } catch (NegocioException e) {
            throw e;
        } catch (Exception e) {
            throw new NegocioException("Não foi possível falar com a API Open Finance.");
        }
    }

    private String pathRelativo(String path) {
        String base = props.getPluggy().getBaseUrl();
        if (path.startsWith(base)) {
            return path.substring(base.length());
        }
        return path;
    }

    private URI uri(String path) {
        String base = props.getPluggy().getBaseUrl();
        if (path.startsWith("http")) {
            return URI.create(path);
        }
        if (!path.startsWith("/")) {
            path = "/" + path;
        }
        return URI.create(base + path);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> mapa(Object o) {
        return o instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> lista(Map<String, Object> n, String chave) {
        Object v = n.get(chave);
        if (!(v instanceof List<?> l)) {
            return List.of();
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object i : l) {
            if (i instanceof Map<?, ?> m) {
                out.add((Map<String, Object>) m);
            }
        }
        return out;
    }

    private static String texto(Map<String, Object> n, String... campos) {
        return primeiro(n, campos);
    }

    private static String primeiro(Map<String, Object> n, String... campos) {
        if (n == null) {
            return null;
        }
        for (String c : campos) {
            Object v = n.get(c);
            if (v != null && !String.valueOf(v).isBlank() && !"null".equals(String.valueOf(v))) {
                return String.valueOf(v);
            }
        }
        return null;
    }

    private static double numero(Object v) {
        if (v instanceof Number n) {
            return n.doubleValue();
        }
        if (v == null) {
            return 0;
        }
        try {
            return Double.parseDouble(String.valueOf(v));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static long reaisParaCentavos(double reais) {
        return Math.round(Math.abs(reais) * 100.0);
    }

    private static String escapar(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
