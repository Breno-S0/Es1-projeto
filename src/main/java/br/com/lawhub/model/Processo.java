package br.com.lawhub.model;

import br.com.lawhub.model.enums.FaseProcesso;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class Processo {
    private static final DateTimeFormatter FMT_DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FMT_DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private Long id;
    private String numeroCNJ;
    private String titulo;
    private String descricao;
    private String tribunal;
    private String classeProcessual;
    private FaseProcesso faseAtual;
    private boolean statusAtivo;
    private LocalDate dataAbertura;
    private LocalDateTime ultimaAtualizacaoDataJud;
    private Long clienteId;
    private Long advogadoResponsavelId;
    private String clienteNome;
    private String advogadoResponsavelNome;

    public Processo() {
    }

    public void atualizarFaseEDataSincronizacao(FaseProcesso novaFase, LocalDateTime dataSincronizacao) {
        if (novaFase != null) {
            this.faseAtual = novaFase;
            this.statusAtivo = novaFase.isEmAndamento();
        }
        this.ultimaAtualizacaoDataJud = dataSincronizacao != null ? dataSincronizacao : LocalDateTime.now();
    }

    public boolean isEmAndamento() {
        return statusAtivo && faseAtual != null && faseAtual.isEmAndamento();
    }

    public boolean isSincronizacaoDesatualizada() {
        if (ultimaAtualizacaoDataJud == null) {
            return true;
        }
        return Duration.between(ultimaAtualizacaoDataJud, LocalDateTime.now()).toHours() >= 24;
    }

    public String getDataAberturaFormatada() {
        return dataAbertura != null ? dataAbertura.format(FMT_DATA) : "-";
    }

    public String getUltimaSincronizacaoFormatada() {
        return ultimaAtualizacaoDataJud != null ? ultimaAtualizacaoDataJud.format(FMT_DATA_HORA) : "Nunca sincronizado";
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getNumeroCNJ() { return numeroCNJ; }
    public void setNumeroCNJ(String numeroCNJ) { this.numeroCNJ = numeroCNJ; }

    public String getTitulo() { return titulo; }
    public void setTitulo(String titulo) { this.titulo = titulo; }

    public String getDescricao() { return descricao; }
    public void setDescricao(String descricao) { this.descricao = descricao; }

    public String getTribunal() { return tribunal; }
    public void setTribunal(String tribunal) { this.tribunal = tribunal; }

    public String getClasseProcessual() { return classeProcessual; }
    public void setClasseProcessual(String classeProcessual) { this.classeProcessual = classeProcessual; }

    public FaseProcesso getFaseAtual() { return faseAtual; }
    public void setFaseAtual(FaseProcesso faseAtual) { this.faseAtual = faseAtual; }

    public boolean isStatusAtivo() { return statusAtivo; }
    public void setStatusAtivo(boolean statusAtivo) { this.statusAtivo = statusAtivo; }

    public LocalDate getDataAbertura() { return dataAbertura; }
    public void setDataAbertura(LocalDate dataAbertura) { this.dataAbertura = dataAbertura; }

    public LocalDateTime getUltimaAtualizacaoDataJud() { return ultimaAtualizacaoDataJud; }
    public void setUltimaAtualizacaoDataJud(LocalDateTime ultimaAtualizacaoDataJud) {
        this.ultimaAtualizacaoDataJud = ultimaAtualizacaoDataJud;
    }

    public Long getClienteId() { return clienteId; }
    public void setClienteId(Long clienteId) { this.clienteId = clienteId; }

    public Long getAdvogadoResponsavelId() { return advogadoResponsavelId; }
    public void setAdvogadoResponsavelId(Long advogadoResponsavelId) {
        this.advogadoResponsavelId = advogadoResponsavelId;
    }

    public String getClienteNome() { return clienteNome; }
    public void setClienteNome(String clienteNome) { this.clienteNome = clienteNome; }

    public String getAdvogadoResponsavelNome() { return advogadoResponsavelNome; }
    public void setAdvogadoResponsavelNome(String advogadoResponsavelNome) {
        this.advogadoResponsavelNome = advogadoResponsavelNome;
    }
}
