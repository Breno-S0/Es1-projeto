package br.es1.a01.model;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Entidade de domínio MovimentacaoProcessual.
 * Operações de persistência e consulta por processo ficam isoladas em {@code MovimentacaoProcessualDAO}.
 */
public class MovimentacaoProcessual {
    private Long id;
    private Long processoId;
    private LocalDateTime dataHora;
    private String descricao;
    private FaseProcesso faseAssociada;

    public MovimentacaoProcessual() {
    }

    public MovimentacaoProcessual(
            Long id,
            Long processoId,
            LocalDateTime dataHora,
            String descricao,
            FaseProcesso faseAssociada
    ) {
        this.id = id;
        this.processoId = processoId;
        this.dataHora = dataHora;
        this.descricao = descricao;
        this.faseAssociada = faseAssociada;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getProcessoId() {
        return processoId;
    }

    public void setProcessoId(Long processoId) {
        this.processoId = processoId;
    }

    public LocalDateTime getDataHora() {
        return dataHora;
    }

    public void setDataHora(LocalDateTime dataHora) {
        this.dataHora = dataHora;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    public FaseProcesso getFaseAssociada() {
        return faseAssociada;
    }

    public void setFaseAssociada(FaseProcesso faseAssociada) {
        this.faseAssociada = faseAssociada;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof MovimentacaoProcessual that)) return false;
        return Objects.equals(processoId, that.processoId)
                && Objects.equals(dataHora, that.dataHora)
                && Objects.equals(descricao, that.descricao);
    }

    @Override
    public int hashCode() {
        return Objects.hash(processoId, dataHora, descricao);
    }
}
