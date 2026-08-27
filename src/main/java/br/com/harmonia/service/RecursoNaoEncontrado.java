package br.com.harmonia.service;

public class RecursoNaoEncontrado extends RuntimeException {
    public RecursoNaoEncontrado() {
        super("não encontrado");
    }
}
