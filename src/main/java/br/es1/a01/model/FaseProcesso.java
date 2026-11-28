package br.es1.a01.model;

/**
 * Fases processuais definidas no diagrama de classes da User Story A.01.
 */
public enum FaseProcesso {
    POSTULATORIA("Postulatória"),
    INSTRUTORIA("Instrutória"),
    DECISORIA("Decisória"),
    RECURSAL("Recursal"),
    EXECUCAO("Execução"),
    ARQUIVADO("Arquivado");

    private final String descricaoExibicao;

    FaseProcesso(String descricaoExibicao) {
        this.descricaoExibicao = descricaoExibicao;
    }

    public String getDescricaoExibicao() {
        return descricaoExibicao;
    }

    public boolean isEmAndamento() {
        return this != ARQUIVADO;
    }
}
