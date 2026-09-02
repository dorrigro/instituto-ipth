package br.com.harmonia.service;

import br.com.harmonia.domain.ContaBancaria;
import br.com.harmonia.domain.Lancamento;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

public class ExtratoBancario {

    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ContaBancaria conta;
    private final LocalDate de;
    private final LocalDate ate;
    private final List<Lancamento> itens;
    private final long entraCentavos;
    private final long saiCentavos;

    public ExtratoBancario(ContaBancaria conta, LocalDate de, LocalDate ate, List<Lancamento> itens,
                           long entraCentavos, long saiCentavos) {
        this.conta = conta;
        this.de = de;
        this.ate = ate;
        this.itens = itens;
        this.entraCentavos = entraCentavos;
        this.saiCentavos = saiCentavos;
    }

    public ContaBancaria getConta() {
        return conta;
    }

    public LocalDate getDe() {
        return de;
    }

    public LocalDate getAte() {
        return ate;
    }

    public List<Lancamento> getItens() {
        return itens;
    }

    public long getEntraCentavos() {
        return entraCentavos;
    }

    public long getSaiCentavos() {
        return saiCentavos;
    }

    public long getSaldoCentavos() {
        return entraCentavos - saiCentavos;
    }

    public String getEntraTxt() {
        return FinanceiroService.formatar(entraCentavos);
    }

    public String getSaiTxt() {
        return FinanceiroService.formatar(saiCentavos);
    }

    public String getSaldoTxt() {
        return FinanceiroService.formatar(getSaldoCentavos());
    }

    public String getPeriodoTxt() {
        return DIA.format(de) + " a " + DIA.format(ate);
    }

    public String getArquivoBase() {
        return "extrato-" + de + "-" + ate;
    }
}
