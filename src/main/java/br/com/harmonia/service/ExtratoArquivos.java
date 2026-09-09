package br.com.harmonia.service;

import br.com.harmonia.domain.Lancamento;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public final class ExtratoArquivos {

    private static final DateTimeFormatter QUANDO = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private ExtratoArquivos() {
    }

    public static byte[] csv(ExtratoBancario e) {
        StringBuilder b = new StringBuilder();
        b.append('\uFEFF');
        linha(b, "Instituto Centro Terapêutico IPTH");
        linha(b, "Extrato bancário");
        linha(b, "Conta", e.getConta().getNome());
        linha(b, "Banco", nz(e.getConta().getBanco()));
        linha(b, "Agência", e.getConta().getAgenciaExibicao());
        linha(b, "Conta (3 últimos dígitos)", e.getConta().getContaMascarada());
        linha(b, "Período", e.getPeriodoTxt());
        linha(b);
        linha(b, "Quando", "Movimento", "Origem", "Descrição", "Paciente", "Valor", "Método", "Status",
                "Agência", "Conta");
        for (Lancamento l : e.getItens()) {
            linha(b,
                    l.getCriadoLocal() == null ? "" : QUANDO.format(l.getCriadoLocal()),
                    l.getTipo().getRotulo(),
                    l.getOrigem() == null ? "" : l.getOrigem().getRotulo(),
                    nz(l.getDescricao()),
                    l.getPaciente() == null ? "" : l.getPaciente().getNomeCompleto(),
                    l.getValorFormatado(),
                    l.getMetodo() == null ? "" : l.getMetodo().name(),
                    l.getStatus() == null ? "" : l.getStatus().name(),
                    e.getConta().getAgenciaExibicao(),
                    e.getConta().getContaMascarada());
        }
        linha(b);
        linha(b, "Entrada", e.getEntraTxt());
        linha(b, "Retirada", e.getSaiTxt());
        linha(b, "Saldo do período", e.getSaldoTxt());
        return b.toString().getBytes(StandardCharsets.UTF_8);
    }

    public static byte[] xlsx(ExtratoBancario e) {
        String fill = br.com.harmonia.openfinance.BancoMarca.corArgb(e.getConta().getBanco());
        StringBuilder linhas = new StringBuilder();
        int r = 1;
        r = celulas(linhas, r, 1, "Instituto Centro Terapêutico IPTH");
        r = celulas(linhas, r, 1, "Extrato bancário · " + nz(e.getConta().getBanco()));
        r = celulas(linhas, r, 0, "Conta", e.getConta().getNome());
        r = celulas(linhas, r, 0, "Banco", nz(e.getConta().getBanco()));
        r = celulas(linhas, r, 0, "Agência", e.getConta().getAgenciaExibicao());
        r = celulas(linhas, r, 0, "Conta (3 últimos dígitos)", e.getConta().getContaMascarada());
        r = celulas(linhas, r, 0, "Período", e.getPeriodoTxt());
        r++;
        r = celulas(linhas, r, 1, "Quando", "Movimento", "Origem", "Descrição", "Paciente", "Valor",
                "Método", "Status", "Agência", "Conta");
        for (Lancamento l : e.getItens()) {
            r = celulas(linhas, r, 0,
                    l.getCriadoLocal() == null ? "" : QUANDO.format(l.getCriadoLocal()),
                    l.getTipo().getRotulo(),
                    l.getOrigem() == null ? "" : l.getOrigem().getRotulo(),
                    nz(l.getDescricao()),
                    l.getPaciente() == null ? "" : l.getPaciente().getNomeCompleto(),
                    l.getValorFormatado(),
                    l.getMetodo() == null ? "" : l.getMetodo().name(),
                    l.getStatus() == null ? "" : l.getStatus().name(),
                    e.getConta().getAgenciaExibicao(),
                    e.getConta().getContaMascarada());
        }
        r++;
        r = celulas(linhas, r, 1, "Entrada", e.getEntraTxt());
        r = celulas(linhas, r, 1, "Retirada", e.getSaiTxt());
        celulas(linhas, r, 1, "Saldo do período", e.getSaldoTxt());
        String sheet = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">"
                + "<sheetData>" + linhas + "</sheetData></worksheet>";
        String styles = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">"
                + "<fonts count=\"2\">"
                + "<font><sz val=\"11\"/><name val=\"Calibri\"/></font>"
                + "<font><b/><sz val=\"11\"/><color rgb=\"FFFFFFFF\"/><name val=\"Calibri\"/></font>"
                + "</fonts>"
                + "<fills count=\"3\">"
                + "<fill><patternFill patternType=\"none\"/></fill>"
                + "<fill><patternFill patternType=\"gray125\"/></fill>"
                + "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"" + fill + "\"/><bgColor indexed=\"64\"/></patternFill></fill>"
                + "</fills>"
                + "<borders count=\"1\"><border/></borders>"
                + "<cellStyleXfs count=\"1\"><xf fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>"
                + "<cellXfs count=\"2\">"
                + "<xf fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>"
                + "<xf fontId=\"1\" fillId=\"2\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\"/>"
                + "</cellXfs>"
                + "</styleSheet>";
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            try (ZipOutputStream zip = new ZipOutputStream(bos, StandardCharsets.UTF_8)) {
                put(zip, "[Content_Types].xml",
                        "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                                + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                                + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
                                + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
                                + "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>"
                                + "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>"
                                + "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>"
                                + "</Types>");
                put(zip, "_rels/.rels",
                        "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                                + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                                + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>"
                                + "</Relationships>");
                put(zip, "xl/workbook.xml",
                        "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                                + "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" "
                                + "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">"
                                + "<sheets><sheet name=\"Extrato\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>");
                put(zip, "xl/_rels/workbook.xml.rels",
                        "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                                + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                                + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/>"
                                + "<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>"
                                + "</Relationships>");
                put(zip, "xl/styles.xml", styles);
                put(zip, "xl/worksheets/sheet1.xml", sheet);
            }
            return bos.toByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private static void linha(StringBuilder b, String... cols) {
        for (int i = 0; i < cols.length; i++) {
            if (i > 0) {
                b.append(';');
            }
            b.append(csv(cols[i]));
        }
        b.append('\r').append('\n');
    }

    private static String csv(String v) {
        String s = v == null ? "" : v;
        if (s.indexOf(';') >= 0 || s.indexOf('"') >= 0 || s.indexOf('\n') >= 0) {
            return '"' + s.replace("\"", "\"\"") + '"';
        }
        return s;
    }

    private static int celulas(StringBuilder xml, int row, int estilo, String... vals) {
        xml.append("<row r=\"").append(row).append("\">");
        for (int i = 0; i < vals.length; i++) {
            xml.append("<c r=\"").append(col(i)).append(row).append("\"");
            if (estilo > 0) {
                xml.append(" s=\"").append(estilo).append("\"");
            }
            xml.append(" t=\"inlineStr\"><is><t xml:space=\"preserve\">")
                    .append(xmlEsc(vals[i])).append("</t></is></c>");
        }
        xml.append("</row>");
        return row + 1;
    }

    private static String col(int i) {
        return String.valueOf((char) ('A' + i));
    }

    private static String xmlEsc(String v) {
        if (v == null) {
            return "";
        }
        return v.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private static String nz(String v) {
        return v == null || v.isBlank() ? "—" : v;
    }

    private static void put(ZipOutputStream zip, String nome, String xml) throws IOException {
        zip.putNextEntry(new ZipEntry(nome));
        zip.write(xml.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }
}
