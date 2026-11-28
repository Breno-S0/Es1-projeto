package br.es1.a01.controller;

/**
 * Exceção lançada quando um usuário não autenticado, sem perfil de advogado
 * ou sem vínculo ao processo tenta acessar dados protegidos pela User Story A.01.
 */
public class AcessoNaoAutorizadoException extends RuntimeException {
    public AcessoNaoAutorizadoException(String message) {
        super(message);
    }
}
