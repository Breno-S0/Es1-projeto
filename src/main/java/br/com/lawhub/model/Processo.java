package br.com.lawhub.model;

public class Processo {
    private Long id;
    private String numeroCNJ;
    private String faseAtual;
    private boolean statusAtivo;

    public Processo(Long id, String numeroCNJ, String faseAtual, boolean statusAtivo) {
        this.id = id;
        this.numeroCNJ = numeroCNJ;
        this.faseAtual = faseAtual;
        this.statusAtivo = statusAtivo;
    }

    public Long getId() { return id; }
    public String getNumeroCNJ() { return numeroCNJ; }
    public String getFaseAtual() { return faseAtual; }
    public boolean isStatusAtivo() { return statusAtivo; }

    @Override
    public String toString() {
        return "Processo{id=%d, CNJ='%s', fase='%s'}".formatted(id, numeroCNJ, faseAtual);
    }
}