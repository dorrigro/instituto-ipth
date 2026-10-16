package br.com.harmonia.web;

import java.util.Locale;

final class CaminhoInterno {

    private CaminhoInterno() {
    }

    static String seguro(String caminho) {
        if (caminho == null) {
            return null;
        }
        String t = caminho.strip();
        if (t.isEmpty() || !t.startsWith("/") || t.startsWith("//") || t.contains("\\") || t.contains("://")) {
            return null;
        }
        if (t.indexOf('\n') >= 0 || t.indexOf('\r') >= 0 || t.indexOf('\0') >= 0) {
            return null;
        }
        String lower = t.toLowerCase(Locale.ROOT);
        if (lower.contains("%0d") || lower.contains("%0a") || lower.contains("%00") || lower.contains("%5c")
                || lower.contains("%2f%2f")) {
            return null;
        }
        int q = t.indexOf('?');
        String path = q < 0 ? t : t.substring(0, q);
        if (path.contains("//") || path.contains("@")) {
            return null;
        }
        return t;
    }
}
