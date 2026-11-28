package br.es1.a01.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Entidade de domínio Processo.
 * Operações de consulta e atualização no banco de dados ficam isoladas em {@code ProcessoDAO}.
 */
public class Processo {
    private Long id;
    private String numeroCNJ;
    private String titulo;
    private FaseProcesso faseAtual;
    private boolean statusAtivo;
    private LocalDate dataAbertura;
    private LocalDateTime ultimaAtualizacaoDataJud;

    public Processo() {
    }

    public Processo(
            Long id,
            String numeroCNJ,
            String titulo,
            FaseProcesso faseAtual,
            boolean statusAtivo,
            LocalDate dataAbertura,
            LocalDateTime ultimaAtualizacaoDataJud
    ) {
        this.id = id;
        this.numeroCNJ = numeroCNJ;
        this.titulo = titulo;
        this.faseAtual = faseAtual;
        this.statusAtivo = statusAtivo;
        this.dataAbertura = dataAbertura;
        this.ultimaAtualizacaoDataJud = ultimaAtualizacaoDataJud;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNumeroCNJ() {
        return numeroCNJ;
    }

    public void setNumeroCNJ(String numeroCNJ) {
        this.numeroCNJ = numeroCNJ;
    }

    public String getTitulo() {
        return titulo;
    }

    public void setTitulo(String titulo) {
        this.titulo = titulo;
    }

    public FaseProcesso getFaseAtual() {
        return faseAtual;
    }

    public void setFaseAtual(FaseProcesso faseAtual) {
        this.faseAtual = faseAtual;
    }

    public boolean isStatusAtivo() {
        return statusAtivo;
    }

    public void setStatusAtivo(boolean statusAtivo) {
        this.statusAtivo = statusAtivo;
    }

    public LocalDate getDataAbertura() {
        return dataAbertura;
    }

    public void setDataAbertura(LocalDate dataAbertura) {
        this.dataAbertura = dataAbertura;
    }

    public LocalDateTime getUltimaAtualizacaoDataJud() {
        return ultimaAtualizacaoDataJud;
    }

    public void setUltimaAtualizacaoDataJud(LocalDateTime ultimaAtualizacaoDataJud) {
        this.ultimaAtualizacaoDataJud = ultimaAtualizacaoDataJud;
    }

    public boolean isEmAndamento() {
        return statusAtivo && faseAtual != null && faseAtual.isEmAndamento();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Processo processo)) return false;
        return Objects.equals(id, processo.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
