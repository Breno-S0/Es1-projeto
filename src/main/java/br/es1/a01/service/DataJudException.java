package br.es1.a01.service;

/**
 * Exceção lançada quando ocorre falha de comunicação, timeout, erro HTTP
 * ou resposta inválida na consulta ao DataJud.
 */
public class DataJudException extends RuntimeException {
    public DataJudException(String message) {
        super(message);
    }

    public DataJudException(String message, Throwable cause) {
        super(message, cause);
    }
}
