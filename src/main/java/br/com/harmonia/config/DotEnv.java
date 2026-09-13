package br.com.harmonia.config;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Carrega variáveis de {@code .env} na raiz do projeto sem versioná-las.
 */
public final class DotEnv {

    private DotEnv() {
    }

    public static void carregar() {
        Path arquivo = localizar();
        if (arquivo == null) {
            return;
        }
        try {
            List<String> linhas = Files.readAllLines(arquivo, StandardCharsets.UTF_8);
            for (String linha : linhas) {
                String t = linha.strip();
                if (t.isEmpty() || t.startsWith("#")) {
                    continue;
                }
                int eq = t.indexOf('=');
                if (eq <= 0) {
                    continue;
                }
                String chave = t.substring(0, eq).strip();
                String valor = t.substring(eq + 1).strip();
                if (valor.length() >= 2 && valor.charAt(0) == '"' && valor.charAt(valor.length() - 1) == '"') {
                    valor = valor.substring(1, valor.length() - 1);
                }
                if (chave.isEmpty()) {
                    continue;
                }
                if (System.getenv(chave) == null || System.getenv(chave).isBlank()) {
                    System.setProperty(chave, valor);
                }
            }
        } catch (Exception ignored) {
            // ambiente local sem .env
        }
    }

    private static Path localizar() {
        Path dir = Path.of(System.getProperty("user.dir", ".")).toAbsolutePath().normalize();
        for (int i = 0; i < 6 && dir != null; i++) {
            Path candidato = dir.resolve(".env");
            if (Files.isRegularFile(candidato)) {
                return candidato;
            }
            dir = dir.getParent();
        }
        return null;
    }
}
