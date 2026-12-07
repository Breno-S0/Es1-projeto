package br.com.lawhub.model.enums;

public enum StatusTarefa {
    ATRIBUIDA("Atribuída"),
    EM_ANDAMENTO("Em andamento"),
    CONCLUIDA("Concluída");

    private final String descricao;

    StatusTarefa(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }
}