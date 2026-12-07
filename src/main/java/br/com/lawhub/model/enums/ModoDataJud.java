package br.com.lawhub.model.enums;

public enum ModoDataJud {
    SIMULADO("Modo de Demonstração (Simulado)"),
    REAL("API Pública DataJud (Real)"),
    INDISPONIVEL("Falha de Conexão Simulada");

    private final String descricao;

    ModoDataJud(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }
}
