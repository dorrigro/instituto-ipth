package br.com.harmonia.openfinance;

public final class BancoMarca {

    private BancoMarca() {
    }

    public static String local(String banco) {
        String n = banco == null ? "" : banco.toLowerCase();
        if (contem(n, "itaú", "itau")) {
            return "/img/bancos/itau.svg";
        }
        if (contem(n, "bradesco")) {
            return "/img/bancos/bradesco.svg";
        }
        if (contem(n, "brasil", "bb ")) {
            return "/img/bancos/bb.svg";
        }
        if (contem(n, "caixa")) {
            return "/img/bancos/caixa.svg";
        }
        if (contem(n, "santander")) {
            return "/img/bancos/santander.svg";
        }
        if (contem(n, "nubank", "nu pag")) {
            return "/img/bancos/nubank.svg";
        }
        if (contem(n, "inter")) {
            return "/img/bancos/inter.svg";
        }
        if (contem(n, "c6")) {
            return "/img/bancos/c6.svg";
        }
        if (contem(n, "sicoob")) {
            return "/img/bancos/sicoob.svg";
        }
        if (contem(n, "sicredi")) {
            return "/img/bancos/sicredi.svg";
        }
        if (contem(n, "picpay")) {
            return "/img/bancos/picpay.svg";
        }
        if (contem(n, "original")) {
            return "/img/bancos/original.svg";
        }
        return "/img/bancos/generico.svg";
    }

    public static String resolver(String urlExterna, String banco) {
        if (urlExterna != null && !urlExterna.isBlank()) {
            return urlExterna.strip();
        }
        return local(banco);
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
