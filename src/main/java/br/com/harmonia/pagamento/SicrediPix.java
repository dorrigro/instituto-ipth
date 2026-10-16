package br.com.harmonia.pagamento;

import br.com.harmonia.service.NegocioException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.stereotype.Component;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

@Component
public class SicrediPix {

    private static final Logger LOG = LoggerFactory.getLogger(SicrediPix.class);
    private static final Pattern TXID = Pattern.compile("^[A-Za-z0-9]{26,35}$");
    private static final String ESCOPO_COB = "cob.write cob.read pix.read";
    private static final String ESCOPO_WEBHOOK = "webhook.write";

    private final PagamentoProperties props;
    private final Object tokenLock = new Object();
    private volatile HttpClient http;
    private volatile String tokenCob;
    private volatile long tokenCobAte;
    private volatile String tokenWebhook;
    private volatile long tokenWebhookAte;

    public SicrediPix(PagamentoProperties props) {
        this.props = props;
    }

    public boolean configurado() {
        if (!props.sicrediConfigurado()) {
            return false;
        }
        return Files.isRegularFile(Path.of(props.getSicredi().getCertP12().strip()));
    }

    public CobrancaPix criarImediata(String txid, int centavos, String solicitacao) {
        exigirTxid(txid);
        if (centavos <= 0) {
            throw new NegocioException("Informe o valor da cobrança.");
        }
        String chave = props.getSicredi().getChavePix().strip();
        if (chave.length() > 77) {
            throw new NegocioException("A chave Pix do Sicredi excede o tamanho permitido.");
        }
        String corpo = corpoCobranca(centavos, chave, solicitacao, props.getSicredi().getExpiracaoSegundos());
        String json = enviar("PUT", "/cob/" + txid, corpo, bearer(ESCOPO_COB, true), 201, 200);
        CobrancaPix cob = lerCobranca(json);
        if (cob.copiaCola() == null || cob.copiaCola().isBlank()) {
            throw new NegocioException("O Sicredi não devolveu o código Pix.");
        }
        if (cob.copiaCola().length() > 1024) {
            throw new NegocioException("O código Pix devolvido pelo Sicredi é longo demais.");
        }
        if (cob.txid() != null && !txid.equals(cob.txid())) {
            throw new NegocioException("O Sicredi devolveu outra cobrança.");
        }
        return new CobrancaPix(txid, cob.status(), cob.copiaCola(), cob.valorCentavos());
    }

    public Optional<CobrancaPix> consultar(String txid) {
        if (!configurado() || txid == null || !TXID.matcher(txid).matches()) {
            return Optional.empty();
        }
        try {
            String json = enviar("GET", "/cob/" + txid, null, bearer(ESCOPO_COB, true), 200);
            return Optional.of(lerCobranca(json));
        } catch (NegocioException e) {
            LOG.warn("Consulta Pix Sicredi não confirmou a cobrança");
            return Optional.empty();
        }
    }

    public void remover(String txid) {
        if (!configurado() || txid == null || !TXID.matcher(txid).matches()) {
            return;
        }
        try {
            enviar("PATCH", "/cob/" + txid,
                    "{\"status\":\"REMOVIDA_PELO_USUARIO_RECEBEDOR\"}",
                    bearer(ESCOPO_COB, true), 200);
        } catch (NegocioException e) {
            LOG.warn("Não foi possível remover a cobrança no Sicredi");
        }
    }

    public void registrarWebhook(String url) {
        if (!configurado() || url == null || !url.startsWith("https://")) {
            return;
        }
        String chave = URLEncoder.encode(props.getSicredi().getChavePix().strip(), StandardCharsets.UTF_8);
        try {
            enviar("PUT", "/webhook/" + chave,
                    "{\"webhookUrl\":" + json(url) + "}",
                    bearer(ESCOPO_WEBHOOK, false), 200, 201);
            LOG.info("Webhook Pix do Sicredi registrado.");
        } catch (NegocioException e) {
            LOG.warn("Webhook Pix do Sicredi não foi registrado. A baixa continua na consulta da cobrança.");
        }
    }

    static String corpoCobranca(int centavos, String chave, String solicitacao, int expiracao) {
        String texto = solicitacao == null ? "" : solicitacao.strip().replaceAll("[\\p{Cntrl}]", "");
        if (texto.length() > 140) {
            texto = texto.substring(0, 140);
        }
        StringBuilder b = new StringBuilder();
        b.append("{\"calendario\":{\"expiracao\":").append(expiracao).append("},");
        b.append("\"valor\":{\"original\":").append(json(original(centavos))).append(",\"modalidadeAlteracao\":0},");
        b.append("\"chave\":").append(json(chave));
        if (!texto.isBlank()) {
            b.append(",\"solicitacaoPagador\":").append(json(texto));
        }
        return b.append('}').toString();
    }

    static CobrancaPix lerCobranca(String json) {
        Map<String, Object> root = mapa(json);
        String txid = texto(root.get("txid"));
        String status = texto(root.get("status"));
        String copia = texto(root.get("pixCopiaECola"));
        Integer valor = null;
        if (root.get("valor") instanceof Map<?, ?> valorMap) {
            valor = centavos(texto(valorMap.get("original")));
        }
        return new CobrancaPix(txid.isBlank() ? null : txid, status.isBlank() ? null : status,
                copia.isBlank() ? null : copia, valor);
    }

    public static List<String> txids(String json) {
        List<String> ids = new ArrayList<>();
        if (json == null || json.isBlank() || !json.strip().startsWith("{")) {
            return ids;
        }
        Object pix;
        try {
            pix = mapa(json).get("pix");
        } catch (NegocioException e) {
            return ids;
        }
        if (!(pix instanceof List<?> lista)) {
            return ids;
        }
        for (Object item : lista) {
            if (ids.size() >= 20) {
                break;
            }
            if (item instanceof Map<?, ?> m) {
                String txid = texto(m.get("txid"));
                if (TXID.matcher(txid).matches()) {
                    ids.add(txid);
                }
            }
        }
        return ids;
    }

    static String original(int centavos) {
        return (centavos / 100) + "." + String.format(Locale.ROOT, "%02d", Math.abs(centavos % 100));
    }

    static Integer centavos(String original) {
        if (original == null || !original.matches("\\d{1,8}\\.\\d{2}")) {
            return null;
        }
        String[] p = original.split("\\.");
        try {
            long reais = Long.parseLong(p[0]);
            int frac = Integer.parseInt(p[1]);
            long total = reais * 100 + frac;
            if (total <= 0 || total > Integer.MAX_VALUE) {
                return null;
            }
            return (int) total;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static boolean concluidaComValor(CobrancaPix pix, int valorCentavos) {
        return pix != null
                && "CONCLUIDA".equals(pix.status())
                && pix.valorCentavos() != null
                && pix.valorCentavos() == valorCentavos;
    }

    private String bearer(String escopo, boolean cob) {
        long agora = System.currentTimeMillis();
        String atual = cob ? tokenCob : tokenWebhook;
        long ate = cob ? tokenCobAte : tokenWebhookAte;
        if (atual != null && agora < ate) {
            return atual;
        }
        synchronized (tokenLock) {
            agora = System.currentTimeMillis();
            atual = cob ? tokenCob : tokenWebhook;
            ate = cob ? tokenCobAte : tokenWebhookAte;
            if (atual != null && agora < ate) {
                return atual;
            }
            String corpo = "grant_type=client_credentials&scope="
                    + URLEncoder.encode(escopo, StandardCharsets.UTF_8);
            HttpRequest req = HttpRequest.newBuilder(URI.create(props.getSicredi().getTokenUrl()))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Basic " + basic())
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(corpo))
                    .build();
            String json = corpoResposta(trocar(req), 200);
            Map<String, Object> map = mapa(json);
            String access = texto(map.get("access_token"));
            if (access.isBlank()) {
                throw new NegocioException("O Sicredi não devolveu o token de acesso.");
            }
            int expires = numero(map.get("expires_in"), 300);
            long validade = System.currentTimeMillis() + Math.max(30, expires - 30) * 1000L;
            if (cob) {
                tokenCob = access;
                tokenCobAte = validade;
            } else {
                tokenWebhook = access;
                tokenWebhookAte = validade;
            }
            return access;
        }
    }

    private String basic() {
        String cru = props.getSicredi().getClientId().strip() + ":" + props.getSicredi().getClientSecret().strip();
        return Base64.getEncoder().encodeToString(cru.getBytes(StandardCharsets.UTF_8));
    }

    private String enviar(String metodo, String caminho, String corpo, String bearer, int... aceitos) {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(props.getSicredi().getApiBase() + caminho))
                .timeout(Duration.ofSeconds(20))
                .header("Authorization", "Bearer " + bearer)
                .header("Accept", "application/json");
        if (corpo == null) {
            b.method(metodo, HttpRequest.BodyPublishers.noBody());
        } else {
            b.header("Content-Type", "application/json");
            b.method(metodo, HttpRequest.BodyPublishers.ofString(corpo));
        }
        return corpoResposta(trocar(b.build()), aceitos);
    }

    private HttpResponse<String> trocar(HttpRequest req) {
        try {
            return cliente().send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException e) {
            LOG.warn("Sicredi indisponível");
            throw new NegocioException("Não foi possível falar com o Sicredi.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new NegocioException("Não foi possível falar com o Sicredi.");
        }
    }

    private static String corpoResposta(HttpResponse<String> resp, int... aceitos) {
        for (int ok : aceitos) {
            if (resp.statusCode() == ok) {
                return resp.body() == null ? "" : resp.body();
            }
        }
        LOG.warn("Sicredi recusou a chamada ({})", resp.statusCode());
        throw new NegocioException("O Sicredi recusou a cobrança Pix.");
    }

    private HttpClient cliente() {
        HttpClient atual = http;
        if (atual != null) {
            return atual;
        }
        synchronized (tokenLock) {
            if (http != null) {
                return http;
            }
            try {
                Path arquivo = Path.of(props.getSicredi().getCertP12().strip());
                char[] senha = props.getSicredi().getCertSenha() == null
                        ? new char[0]
                        : props.getSicredi().getCertSenha().toCharArray();
                KeyStore ks = KeyStore.getInstance("PKCS12");
                try (var in = Files.newInputStream(arquivo)) {
                    ks.load(in, senha);
                }
                KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
                kmf.init(ks, senha);
                SSLContext ssl = SSLContext.getInstance("TLS");
                ssl.init(kmf.getKeyManagers(), null, null);
                http = HttpClient.newBuilder()
                        .sslContext(ssl)
                        .connectTimeout(Duration.ofSeconds(10))
                        .build();
                return http;
            } catch (Exception e) {
                LOG.warn("Certificado Pix do Sicredi não pôde ser carregado");
                throw new NegocioException("O certificado Pix do Sicredi não pôde ser usado.");
            }
        }
    }

    private static void exigirTxid(String txid) {
        if (txid == null || !TXID.matcher(txid).matches()) {
            throw new NegocioException("Identificador Pix inválido.");
        }
    }

    private static Map<String, Object> mapa(String json) {
        try {
            return JsonParserFactory.getJsonParser().parseMap(json == null || json.isBlank() ? "{}" : json);
        } catch (Exception e) {
            throw new NegocioException("Resposta inválida do Sicredi.");
        }
    }

    private static String texto(Object v) {
        return v == null ? "" : String.valueOf(v).strip();
    }

    private static int numero(Object v, int padrao) {
        if (v instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.parseInt(texto(v));
        } catch (NumberFormatException e) {
            return padrao;
        }
    }

    private static String json(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> b.append("\\\"");
                case '\\' -> b.append("\\\\");
                case '\n' -> b.append("\\n");
                case '\r' -> b.append("\\r");
                case '\t' -> b.append("\\t");
                default -> {
                    if (c < 0x20) {
                        b.append(String.format("\\u%04x", (int) c));
                    } else {
                        b.append(c);
                    }
                }
            }
        }
        return b.append('"').toString();
    }

    public record CobrancaPix(String txid, String status, String copiaCola, Integer valorCentavos) {
    }
}
