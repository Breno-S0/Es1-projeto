package br.com.lawhub.model.enums;

public enum StatusDocumento {
    SOLICITADO("Solicitado"),
    AGUARDANDO_APROVACAO("Aguardando aprovação"),
    APROVADO("Aprovado"),
    REPROVADO("Reprovado");

    private final String descricao;

    StatusDocumento(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }

    public boolean isSolicitacaoPendente() {
        return this == SOLICITADO;
    }
}
