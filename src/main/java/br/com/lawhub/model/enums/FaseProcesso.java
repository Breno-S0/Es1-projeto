package br.com.lawhub.model.enums;

public enum FaseProcesso {
    POSTULATORIA("Postulatória", 1),
    INSTRUTORIA("Instrutória/Probatória", 2),
    DECISORIA("Decisória", 3),
    RECURSAL("Recursal", 4),
    EXECUCAO("Execução", 5),
    ARQUIVADO("Arquivado", 6);

    private final String descricao;
    private final int ordem;

    FaseProcesso(String descricao, int ordem) {
        this.descricao = descricao;
        this.ordem = ordem;
    }

    public String getDescricao() {
        return descricao;
    }

    public int getOrdem() {
        return ordem;
    }

    public boolean isEmAndamento() {
        return this != ARQUIVADO;
    }
}
