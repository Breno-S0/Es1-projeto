package br.com.lawhub.model.enums;

public enum TipoPerfil {
    ADMINISTRADOR("Administrador"),
    ADVOGADO("Advogado(a)"),
    SECRETARIO("Secretário(a)"),
    ESTAGIARIO("Estagiário(a)"),
    CLIENTE("Cliente");

    private final String descricao;

    TipoPerfil(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }

    public boolean isEquipeInterna() {
        return this == ADVOGADO || this == SECRETARIO || this == ESTAGIARIO;
    }
}
