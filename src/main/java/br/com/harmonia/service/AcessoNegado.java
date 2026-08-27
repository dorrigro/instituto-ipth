package br.com.harmonia.service;

public class AcessoNegado extends RuntimeException {
    public AcessoNegado() {
        super("negado");
    }
}
