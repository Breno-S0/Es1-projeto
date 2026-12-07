package br.com.lawhub.model;

import br.com.lawhub.model.enums.FaseProcesso;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class MovimentacaoProcessual {
    private static final DateTimeFormatter FMT_DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private Long id;
    private Long processoId;
    private Integer codigoMovimento;
    private LocalDateTime dataHora;
    private String descricao;
    private FaseProcesso faseAssociada;
    private String origem;

    public MovimentacaoProcessual() {
    }

    public MovimentacaoProcessual(Long processoId, Integer codigoMovimento, LocalDateTime dataHora,
                                  String descricao, FaseProcesso faseAssociada, String origem) {
        this.processoId = processoId;
        this.codigoMovimento = codigoMovimento;
        this.dataHora = dataHora;
        this.descricao = descricao;
        this.faseAssociada = faseAssociada;
        this.origem = origem;
    }

    public String getDataHoraFormatada() {
        return dataHora != null ? dataHora.format(FMT_DATA_HORA) : "-";
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getProcessoId() { return processoId; }
    public void setProcessoId(Long processoId) { this.processoId = processoId; }

    public Integer getCodigoMovimento() { return codigoMovimento; }
    public void setCodigoMovimento(Integer codigoMovimento) { this.codigoMovimento = codigoMovimento; }

    public LocalDateTime getDataHora() { return dataHora; }
    public void setDataHora(LocalDateTime dataHora) { this.dataHora = dataHora; }

    public String getDescricao() { return descricao; }
    public void setDescricao(String descricao) { this.descricao = descricao; }

    public FaseProcesso getFaseAssociada() { return faseAssociada; }
    public void setFaseAssociada(FaseProcesso faseAssociada) { this.faseAssociada = faseAssociada; }

    public String getOrigem() { return origem; }
    public void setOrigem(String origem) { this.origem = origem; }
}
