package br.com.harmonia.openfinance;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Base64;
import java.util.Locale;

public final class BancoMarca {

    private BancoMarca() {
    }

    public static String local(String banco) {
        return "/img/bancos/" + arquivo(banco);
    }

    public static String arquivo(String banco) {
        String n = banco == null ? "" : banco.toLowerCase(Locale.ROOT);
        if (contem(n, "itaú", "itau")) {
            return "itau.svg";
        }
        if (contem(n, "bradesco")) {
            return "bradesco.svg";
        }
        if (contem(n, "banco do brasil", "banco brasil", "bb ")) {
            return "bb.svg";
        }
        if (contem(n, "caixa")) {
            return "caixa.svg";
        }
        if (contem(n, "santander")) {
            return "santander.svg";
        }
        if (contem(n, "nubank", "nu pag")) {
            return "nubank.svg";
        }
        if (contem(n, "inter")) {
            return "inter.svg";
        }
        if (contem(n, "c6")) {
            return "c6.svg";
        }
        if (contem(n, "sicoob")) {
            return "sicoob.svg";
        }
        if (contem(n, "sicredi")) {
            return "sicredi.svg";
        }
        if (contem(n, "picpay")) {
            return "picpay.svg";
        }
        if (contem(n, "original")) {
            return "original.svg";
        }
        return "generico.svg";
    }

    public static String cor(String banco) {
        String f = arquivo(banco);
        return switch (f) {
            case "itau.svg" -> "#EC7000";
            case "bradesco.svg" -> "#CC092F";
            case "bb.svg" -> "#003DA5";
            case "caixa.svg" -> "#0B5C8A";
            case "santander.svg" -> "#EC0000";
            case "nubank.svg" -> "#820AD1";
            case "inter.svg" -> "#FF7A00";
            case "c6.svg" -> "#242424";
            case "sicoob.svg" -> "#00A859";
            case "sicredi.svg" -> "#3FAE2A";
            case "picpay.svg" -> "#21C25E";
            case "original.svg" -> "#00A19A";
            default -> "#2F4F42";
        };
    }

    public static String corArgb(String banco) {
        return "FF" + cor(banco).substring(1).toUpperCase(Locale.ROOT);
    }

    public static String dataUri(String banco) {
        String arq = arquivo(banco);
        byte[] raw = ler("/static/img/bancos/" + arq);
        if (raw.length == 0) {
            raw = ler("/static/img/bancos/generico.svg");
        }
        return "data:image/svg+xml;base64," + Base64.getEncoder().encodeToString(raw);
    }

    public static String resolver(String urlExterna, String banco) {
        return dataUri(banco);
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

    private static boolean contem(String n, String... trechos) {
        for (String t : trechos) {
            if (n.contains(t)) {
                return true;
            }
        }
        return false;
    }
}
