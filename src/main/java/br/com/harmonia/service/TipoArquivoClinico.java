package br.com.harmonia.service;

public final class TipoArquivoClinico {

    public record Detectado(String mime, String extensao) {
    }

    private TipoArquivoClinico() {
    }

    public static Detectado documento(byte[] b, String nome) {
        String ext = ext(nome);
        if (comeca(b, 0x25, 0x50, 0x44, 0x46) && (ext.isEmpty() || ext.equals("pdf"))) {
            return new Detectado("application/pdf", "pdf");
        }
        if (comeca(b, 0x50, 0x4B, 0x03, 0x04) && (ext.equals("docx") || zipDocx(b))) {
            return new Detectado("application/vnd.openxmlformats-officedocument.wordprocessingml.document", "docx");
        }
        if (comeca(b, 0xD0, 0xCF, 0x11, 0xE0) && (ext.isEmpty() || ext.equals("doc"))) {
            return new Detectado("application/msword", "doc");
        }
        if ((ext.equals("txt") || ext.isEmpty()) && texto(b)) {
            return new Detectado("text/plain; charset=UTF-8", "txt");
        }
        throw new NegocioException("Envie apenas PDF, TXT, DOC ou DOCX.");
    }

    public static Detectado imagem(byte[] b) {
        if (comeca(b, 0xFF, 0xD8, 0xFF)) {
            return new Detectado("image/jpeg", "jpg");
        }
        if (comeca(b, 0x89, 0x50, 0x4E, 0x47)) {
            return new Detectado("image/png", "png");
        }
        if (b.length > 12 && comeca(b, 0x52, 0x49, 0x46, 0x46) && b[8] == 'W' && b[9] == 'E') {
            return new Detectado("image/webp", "webp");
        }
        throw new NegocioException("A imagem precisa ser JPG, PNG ou WEBP.");
    }

    private static boolean zipDocx(byte[] b) {
        String s = new String(b, 0, Math.min(b.length, 800));
        return s.contains("word/") || s.contains("[Content_Types].xml");
    }

    private static boolean texto(byte[] b) {
        int n = Math.min(b.length, 4096);
        int nulo = 0;
        for (int i = 0; i < n; i++) {
            if (b[i] == 0) {
                nulo++;
            }
        }
        return nulo == 0;
    }

    private static boolean comeca(byte[] b, int... mag) {
        if (b.length < mag.length) {
            return false;
        }
        for (int i = 0; i < mag.length; i++) {
            if ((b[i] & 0xFF) != mag[i]) {
                return false;
            }
        }
        return true;
    }

    private static String ext(String nome) {
        if (nome == null) {
            return "";
        }
        int i = nome.lastIndexOf('.');
        return i < 0 ? "" : nome.substring(i + 1).toLowerCase();
    }
}
