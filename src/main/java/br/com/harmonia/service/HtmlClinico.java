package br.com.harmonia.service;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class HtmlClinico {

    private static final Pattern TAG = Pattern.compile("(?is)</?([a-z0-9]+)([^>]*)>");
    private static final Pattern ATTR = Pattern.compile("(?is)([a-z-]+)\\s*=\\s*(\"[^\"]*\"|'[^']*'|[^\\s>]+)");
    private static final Pattern PERMITIDAS = Pattern.compile(
            "^(p|br|div|span|strong|b|em|i|u|s|strike|sub|sup|ul|ol|li|h2|h3|h4|img|blockquote|a|hr|font)$",
            Pattern.CASE_INSENSITIVE);

    private HtmlClinico() {
    }

    public static String limpar(String html, String imgPrefixo) {
        if (html == null || html.isBlank()) {
            return "";
        }
        String s = html.replaceAll("(?is)<script[^>]*>.*?</script>", "")
                .replaceAll("(?is)<style[^>]*>.*?</style>", "")
                .replaceAll("(?is)<!--.*?-->", "");
        StringBuffer out = new StringBuffer();
        var m = TAG.matcher(s);
        while (m.find()) {
            String nome = m.group(1).toLowerCase(Locale.ROOT);
            boolean fecha = m.group(0).startsWith("</");
            if (!PERMITIDAS.matcher(nome).matches()) {
                m.appendReplacement(out, "");
                continue;
            }
            if (fecha || nome.equals("br") || nome.equals("hr")) {
                String t = fecha ? "</" + nome + ">" : (nome.equals("hr") ? "<hr>" : "<br>");
                m.appendReplacement(out, Matcher.quoteReplacement(t));
                continue;
            }
            String attrs = filtrarAtributos(nome, m.group(2), imgPrefixo);
            m.appendReplacement(out, Matcher.quoteReplacement("<" + nome + attrs + ">"));
        }
        m.appendTail(out);
        String limpo = out.toString().replace('\0', ' ').replaceAll("(?is)<img[^>]*data-omit[^>]*>", "");
        if (limpo.length() > 200_000) {
            throw new NegocioException("O texto da ficha está grande demais.");
        }
        return limpo;
    }

    public static String textoPlano(String html, int max) {
        if (html == null || html.isBlank()) {
            return "";
        }
        String t = html.replaceAll("(?is)<[^>]+>", " ").replace("&nbsp;", " ").replace("&amp;", "&")
                .replace("&lt;", "<").replace("&gt;", ">").replace('\u0000', ' ').replaceAll("\\s+", " ").strip();
        if (t.length() <= max) {
            return t;
        }
        return t.substring(0, max).strip() + "…";
    }

    private static String filtrarAtributos(String tag, String bruto, String imgPrefixo) {
        if (bruto == null || bruto.isBlank()) {
            return "";
        }
        StringBuilder ok = new StringBuilder();
        var m = ATTR.matcher(bruto);
        while (m.find()) {
            String nome = m.group(1).toLowerCase(Locale.ROOT);
            String val = destipar(m.group(2));
            if (nome.startsWith("on") || nome.equals("srcset")) {
                continue;
            }
            if (tag.equals("img") && nome.equals("src") && srcOk(val, imgPrefixo)) {
                ok.append(" src=\"").append(esc(val)).append('"');
            } else if (tag.equals("img") && (nome.equals("alt") || nome.equals("width") || nome.equals("height"))) {
                ok.append(' ').append(nome).append("=\"").append(esc(val)).append('"');
            } else if (tag.equals("a") && nome.equals("href") && hrefOk(val)) {
                ok.append(" href=\"").append(esc(val)).append("\" target=\"_blank\" rel=\"noopener noreferrer\"");
            } else if (tag.equals("font") && (nome.equals("color") || nome.equals("size") || nome.equals("face"))) {
                ok.append(' ').append(nome).append("=\"").append(esc(val)).append('"');
            } else if (nome.equals("style") && styleOk(val)) {
                ok.append(" style=\"").append(esc(val)).append('"');
            }
        }
        if (tag.equals("img") && !ok.toString().contains("src=")) {
            return " data-omit=\"1\"";
        }
        return ok.toString();
    }

    private static boolean srcOk(String v, String prefixo) {
        if (v == null || v.chars().anyMatch(ch -> ch <= 32 || ch == '\\')) {
            return false;
        }
        if (v.startsWith("data:image/png;base64,") || v.startsWith("data:image/jpeg;base64,")
                || v.startsWith("data:image/webp;base64,") || v.startsWith("data:image/gif;base64,")) {
            return v.length() < 400_000;
        }
        return prefixo != null && v.startsWith(prefixo) && !v.contains("..");
    }

    private static boolean hrefOk(String v) {
        if (v == null) {
            return false;
        }
        String t = v.strip();
        if (t.length() > 500 || t.chars().anyMatch(ch -> ch <= 32 || ch == '\\')) {
            return false;
        }
        String n = t.toLowerCase(Locale.ROOT);
        return n.startsWith("https://") || n.startsWith("http://") || n.startsWith("mailto:");
    }

    private static boolean styleOk(String v) {
        String[] partes = v.split(";");
        boolean algum = false;
        for (String parte : partes) {
            String t = parte.strip();
            if (t.isEmpty()) {
                continue;
            }
            String n = t.toLowerCase(Locale.ROOT);
            if (n.contains("url") || n.contains("expression") || n.contains("javascript") || n.contains("@")
                    || n.contains("\\") || n.contains("/*")) {
                return false;
            }
            if (!n.matches("(color|background-color|font-size|font-weight|font-style|text-align|text-decoration)\\s*:\\s*[a-z0-9#.%\\- ]{1,40}")) {
                return false;
            }
            algum = true;
        }
        return algum;
    }

    private static String destipar(String v) {
        if (v.length() >= 2 && ((v.startsWith("\"") && v.endsWith("\"")) || (v.startsWith("'") && v.endsWith("'")))) {
            return v.substring(1, v.length() - 1);
        }
        return v;
    }

    private static String esc(String v) {
        return v.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;");
    }
}
