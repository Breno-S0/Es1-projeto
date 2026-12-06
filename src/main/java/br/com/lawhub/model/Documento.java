package br.com.lawhub.model;

import br.com.lawhub.model.enums.StatusDocumento;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class Documento {
    private static final DateTimeFormatter FMT_DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private Long idDocumento;
    private Long processoId;
    private String processoNumeroCNJ;
    private String processoTitulo;
    private Long clienteId;
    private Long solicitadoPorId;
    private String solicitadoPorNome;
    private String tituloSolicitacao;
    private String nomeArquivo;
    private String formato;
    private long tamanhoBytes;
    private String caminhoCriptografado;
    private String ivBase64;
    private String hashSha256;
    private LocalDateTime dataEnvio;
    private StatusDocumento status;
    private String motivoReprovacao;

    public Documento() {
    }

    public String getTamanhoFormatado() {
        if (tamanhoBytes <= 0) {
            return "-";
        }
        if (tamanhoBytes < 1024) {
            return tamanhoBytes + " B";
        }
        double kb = tamanhoBytes / 1024.0;
        if (kb < 1024) {
            return String.format(Locale.forLanguageTag("pt-BR"), "%.1f KB", kb);
        }
        double mb = kb / 1024.0;
        return String.format(Locale.forLanguageTag("pt-BR"), "%.2f MB", mb);
    }

    public String getDataEnvioFormatada() {
        return dataEnvio != null ? dataEnvio.format(FMT_DATA_HORA) : "-";
    }

    public Long getIdDocumento() { return idDocumento; }
    public void setIdDocumento(Long idDocumento) { this.idDocumento = idDocumento; }

    public Long getProcessoId() { return processoId; }
    public void setProcessoId(Long processoId) { this.processoId = processoId; }

    public String getProcessoNumeroCNJ() { return processoNumeroCNJ; }
    public void setProcessoNumeroCNJ(String processoNumeroCNJ) { this.processoNumeroCNJ = processoNumeroCNJ; }

    public String getProcessoTitulo() { return processoTitulo; }
    public void setProcessoTitulo(String processoTitulo) { this.processoTitulo = processoTitulo; }

    public Long getClienteId() { return clienteId; }
    public void setClienteId(Long clienteId) { this.clienteId = clienteId; }

    public Long getSolicitadoPorId() { return solicitadoPorId; }
    public void setSolicitadoPorId(Long solicitadoPorId) { this.solicitadoPorId = solicitadoPorId; }

    public String getSolicitadoPorNome() { return solicitadoPorNome; }
    public void setSolicitadoPorNome(String solicitadoPorNome) { this.solicitadoPorNome = solicitadoPorNome; }

    public String getTituloSolicitacao() { return tituloSolicitacao; }
    public void setTituloSolicitacao(String tituloSolicitacao) { this.tituloSolicitacao = tituloSolicitacao; }

    public String getNomeArquivo() { return nomeArquivo; }
    public void setNomeArquivo(String nomeArquivo) { this.nomeArquivo = nomeArquivo; }

    public String getFormato() { return formato; }
    public void setFormato(String formato) { this.formato = formato; }

    public long getTamanhoBytes() { return tamanhoBytes; }
    public void setTamanhoBytes(long tamanhoBytes) { this.tamanhoBytes = tamanhoBytes; }

    public String getCaminhoCriptografado() { return caminhoCriptografado; }
    public void setCaminhoCriptografado(String caminhoCriptografado) { this.caminhoCriptografado = caminhoCriptografado; }

    public String getIvBase64() { return ivBase64; }
    public void setIvBase64(String ivBase64) { this.ivBase64 = ivBase64; }

    public String getHashSha256() { return hashSha256; }
    public void setHashSha256(String hashSha256) { this.hashSha256 = hashSha256; }

    public LocalDateTime getDataEnvio() { return dataEnvio; }
    public void setDataEnvio(LocalDateTime dataEnvio) { this.dataEnvio = dataEnvio; }

    public StatusDocumento getStatus() { return status; }
    public void setStatus(StatusDocumento status) { this.status = status; }

    public String getMotivoReprovacao() { return motivoReprovacao; }
    public void setMotivoReprovacao(String motivoReprovacao) { this.motivoReprovacao = motivoReprovacao; }
}
