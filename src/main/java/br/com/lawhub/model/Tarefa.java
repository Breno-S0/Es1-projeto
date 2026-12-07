package br.com.lawhub.model;

import br.com.lawhub.model.enums.StatusTarefa;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

public class Tarefa {
    private static final DateTimeFormatter FMT_DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private Long id;
    private String titulo;
    private String descricao;
    private Processo processo;
    private StatusTarefa status;
    private LocalDate dataLimite;
    private Usuario criador;
    private Usuario responsavel;
    private LocalDateTime criadoEm;
    private LocalDateTime atualizadoEm;

    public Tarefa() {
    }

    public static Tarefa criar(String titulo, String descricao, LocalDate dataLimite,
                               Processo processo, Usuario criador, Usuario responsavel) {
        Tarefa tarefa = new Tarefa();
        tarefa.setTitulo(titulo != null ? titulo.trim() : null);
        tarefa.setDescricao(descricao != null ? descricao.trim() : null);
        tarefa.setDataLimite(dataLimite);
        tarefa.setProcesso(processo);
        tarefa.setCriador(criador);
        tarefa.setResponsavel(responsavel);
        tarefa.setStatus(StatusTarefa.ATRIBUIDA);
        LocalDateTime agora = LocalDateTime.now();
        tarefa.setCriadoEm(agora);
        tarefa.setAtualizadoEm(agora);
        return tarefa;
    }

    public boolean validarDadosObrigatorios() {
        return titulo != null && !titulo.isBlank()
                && descricao != null && !descricao.isBlank()
                && dataLimite != null
                && processo != null && processo.getId() != null
                && criador != null && criador.getId() != null
                && responsavel != null && responsavel.getId() != null
                && status != null;
    }

    public void atualizarStatus(StatusTarefa novoStatus) {
        if (novoStatus == null) {
            throw new IllegalArgumentException("O status da tarefa é obrigatório.");
        }
        this.status = novoStatus;
        this.atualizadoEm = LocalDateTime.now();
    }

    public void atualizarDados(String novoTitulo, String novaDescricao, LocalDate novaDataLimite,
                               Processo novoProcesso, Usuario novoResponsavel) {
        this.titulo = novoTitulo != null ? novoTitulo.trim() : null;
        this.descricao = novaDescricao != null ? novaDescricao.trim() : null;
        this.dataLimite = novaDataLimite;
        this.processo = novoProcesso;
        this.responsavel = novoResponsavel;
        this.atualizadoEm = LocalDateTime.now();
    }

    /**
     * Classificação de urgência conforme RNG-2:
     * VERDE (> 7 dias), AMARELO (4 a 7 dias), VERMELHO (<= 3 dias ou vencido), CONCLUIDA.
     */
    public String getNivelUrgenciaPrazo() {
        if (status == StatusTarefa.CONCLUIDA) {
            return "CONCLUIDA";
        }
        if (dataLimite == null) {
            return "VERDE";
        }
        long dias = ChronoUnit.DAYS.between(LocalDate.now(), dataLimite);
        if (dias <= 3) {
            return "VERMELHO";
        }
        if (dias <= 7) {
            return "AMARELO";
        }
        return "VERDE";
    }

    public boolean isPrazoVencido() {
        return status != StatusTarefa.CONCLUIDA
                && dataLimite != null
                && dataLimite.isBefore(LocalDate.now());
    }

    public String getDataLimiteFormatada() {
        return dataLimite != null ? dataLimite.format(FMT_DATA) : "-";
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTitulo() { return titulo; }
    public void setTitulo(String titulo) { this.titulo = titulo; }

    public String getDescricao() { return descricao; }
    public void setDescricao(String descricao) { this.descricao = descricao; }

    public Processo getProcesso() { return processo; }
    public void setProcesso(Processo processo) { this.processo = processo; }

    public StatusTarefa getStatus() { return status; }
    public void setStatus(StatusTarefa status) { this.status = status; }

    public LocalDate getDataLimite() { return dataLimite; }
    public void setDataLimite(LocalDate dataLimite) { this.dataLimite = dataLimite; }

    public Usuario getCriador() { return criador; }
    public void setCriador(Usuario criador) { this.criador = criador; }

    public Usuario getResponsavel() { return responsavel; }
    public void setResponsavel(Usuario responsavel) { this.responsavel = responsavel; }

    public LocalDateTime getCriadoEm() { return criadoEm; }
    public void setCriadoEm(LocalDateTime criadoEm) { this.criadoEm = criadoEm; }

    public LocalDateTime getAtualizadoEm() { return atualizadoEm; }
    public void setAtualizadoEm(LocalDateTime atualizadoEm) { this.atualizadoEm = atualizadoEm; }
}