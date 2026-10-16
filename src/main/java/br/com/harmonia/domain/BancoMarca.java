package br.com.harmonia.domain;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Base64;
import java.util.Locale;

public final class BancoMarca {

    public static final String COR_SICREDI = "#3FAE2A";
    public static final String COR_PADRAO = "#2F4F42";

    private BancoMarca() {
    }

    public static boolean sicredi(String banco) {
        return banco != null && banco.toLowerCase(Locale.ROOT).contains("sicredi");
    }

    public static String arquivo(String banco) {
        return sicredi(banco) ? "sicredi.svg" : "generico.svg";
    }

    public static String cor(String banco) {
        return sicredi(banco) ? COR_SICREDI : COR_PADRAO;
    }

    public static String corArgb(String banco) {
        return "FF" + cor(banco).substring(1).toUpperCase(Locale.ROOT);
    }

    public static String dataUri(String banco) {
        byte[] raw = ler("/static/img/bancos/" + arquivo(banco));
        if (raw.length == 0) {
            raw = ler("/static/img/bancos/generico.svg");
        }
        return "data:image/svg+xml;base64," + Base64.getEncoder().encodeToString(raw);
    }

    private static byte[] ler(String caminho) {
        try (InputStream in = BancoMarca.class.getResourceAsStream(caminho)) {
            if (in == null) {
                return new byte[0];
            }
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
