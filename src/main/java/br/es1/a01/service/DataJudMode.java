package br.es1.a01.service;

/**
 * Modos de operação do serviço de integração com o DataJud.
 * Mantém a integração real completamente separada do modo demonstrativo.
 */
public enum DataJudMode {
    DEMO_SUCCESS("Demonstração (Sucesso)"),
    DEMO_FAILURE("Demonstração (Falha / Fallback)"),
    REAL_API("API Real DataJud (CNJ)");

    private final String descricao;

    DataJudMode(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }
}
