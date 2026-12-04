package br.com.lawhub.model;

import java.time.LocalDate;

public class Tarefa {
    private Long id;
    private String titulo;
    private String descricao;
    private StatusTarefa status;
    private LocalDate dataLimite;
    private Long processoId;
    private Long criadorId;
    private Long responsavelId;

    public Tarefa(Long id, String titulo, String descricao, StatusTarefa status,
                  LocalDate dataLimite, Long processoId, Long criadorId, Long responsavelId) {
        this.id = id;
        this.titulo = titulo;
        this.descricao = descricao;
        this.status = status;
        this.dataLimite = dataLimite;
        this.processoId = processoId;
        this.criadorId = criadorId;
        this.responsavelId = responsavelId;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTitulo() { return titulo; }
    public void setTitulo(String titulo) { this.titulo = titulo; }

    public String getDescricao() { return descricao; }
    public void setDescricao(String descricao) { this.descricao = descricao; }

    public StatusTarefa getStatus() { return status; }
    public void setStatus(StatusTarefa status) { this.status = status; }

    public LocalDate getDataLimite() { return dataLimite; }
    public void setDataLimite(LocalDate dataLimite) { this.dataLimite = dataLimite; }

    public Long getProcessoId() { return processoId; }
    public void setProcessoId(Long processoId) { this.processoId = processoId; }

    public Long getCriadorId() { return criadorId; }
    public Long getResponsavelId() { return responsavelId; }

    @Override
    public String toString() {
        return "Tarefa{id=%d, titulo='%s', status=%s, limite=%s, procId=%d, respId=%d}"
                .formatted(id, titulo, status, dataLimite, processoId, responsavelId);
    }
}