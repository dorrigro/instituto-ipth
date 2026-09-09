package br.com.harmonia.openfinance;

import br.com.harmonia.service.NegocioException;

import java.util.List;
import java.util.Locale;

public record OfBrasilInstituicao(String id, String nome, String compe, String cor, String agencia, String numero) {

    public String getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getCompe() {
        return compe;
    }

    public String getCor() {
        return cor;
    }

    public String getAgencia() {
        return agencia;
    }

    public String getNumero() {
        return numero;
    }

    public static List<OfBrasilInstituicao> todas() {
        return List.of(
                new OfBrasilInstituicao("itau", "Itaú", "341", "#EC7000", "2938", "0045123-8"),
                new OfBrasilInstituicao("bradesco", "Bradesco", "237", "#CC092F", "1482", "0019033-1"),
                new OfBrasilInstituicao("bb", "Banco do Brasil", "001", "#003DA5", "3517", "998210-6"),
                new OfBrasilInstituicao("caixa", "Caixa", "104", "#0B5C8A", "3202", "015447-0"),
                new OfBrasilInstituicao("santander", "Santander", "033", "#EC0000", "0921", "0108832-4"),
                new OfBrasilInstituicao("nubank", "Nubank", "260", "#820AD1", "0001", "8833445-2"),
                new OfBrasilInstituicao("inter", "Inter", "077", "#FF7A00", "0001", "221098-7"),
                new OfBrasilInstituicao("c6", "C6 Bank", "336", "#242424", "0001", "774120-9"),
                new OfBrasilInstituicao("sicoob", "Sicoob", "756", "#00A859", "3105", "445521-3"),
                new OfBrasilInstituicao("sicredi", "Sicredi", "748", "#3FAE2A", "0802", "119334-8"),
                new OfBrasilInstituicao("picpay", "PicPay", "380", "#21C25E", "0001", "556677-1"),
                new OfBrasilInstituicao("original", "Original", "212", "#00A19A", "0001", "332211-5")
        );
    }

    public static OfBrasilInstituicao da(String id) {
        if (id == null || id.isBlank()) {
            throw new NegocioException("Escolha o banco para autorizar o Open Finance.");
        }
        String chave = id.strip().toLowerCase(Locale.ROOT);
        return todas().stream()
                .filter(b -> b.id().equals(chave))
                .findFirst()
                .orElseThrow(() -> new NegocioException("Banco não reconhecido para o Open Finance."));
    }

    public static OfBrasilInstituicao porNome(String nome) {
        OfBrasilInstituicao achada = tentar(nome);
        return achada != null ? achada : da("itau");
    }

    public static OfBrasilInstituicao daConta(String banco, String nomeConta) {
        OfBrasilInstituicao a = tentar(banco);
        if (a != null) {
            return a;
        }
        OfBrasilInstituicao b = tentar(nomeConta);
        if (b != null) {
            return b;
        }
        throw new NegocioException("Informe o banco desta conta para abrir o Open Finance.");
    }

    public static String site(String id) {
        return switch (id == null ? "" : id) {
            case "itau" -> "https://www.itau.com.br";
            case "bradesco" -> "https://www.bradesco.com.br";
            case "bb" -> "https://www.bb.com.br";
            case "caixa" -> "https://www.caixa.gov.br";
            case "santander" -> "https://www.santander.com.br";
            case "nubank" -> "https://nubank.com.br";
            case "inter" -> "https://www.bancointer.com.br";
            case "c6" -> "https://www.c6bank.com.br";
            case "sicoob" -> "https://www.sicoob.com.br";
            case "sicredi" -> "https://www.sicredi.com.br";
            case "picpay" -> "https://www.picpay.com";
            case "original" -> "https://www.original.com.br";
            default -> "https://openfinancebrasil.org.br";
        };
    }

    private static OfBrasilInstituicao tentar(String nome) {
        if (nome == null || nome.isBlank()) {
            return null;
        }
        String n = nome.toLowerCase(Locale.ROOT);
        if (n.equals("nu") || n.contains("nubank") || n.contains("nu pagamentos")) {
            return da("nubank");
        }
        return todas().stream()
                .filter(b -> n.contains(b.nome().toLowerCase(Locale.ROOT)) || n.contains(b.id()))
                .findFirst()
                .orElse(null);
    }
}
