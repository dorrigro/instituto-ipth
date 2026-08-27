package br.com.harmonia.service;

public class NegocioException extends RuntimeException {
    public NegocioException(String message) {
        super(message);
    }
}
