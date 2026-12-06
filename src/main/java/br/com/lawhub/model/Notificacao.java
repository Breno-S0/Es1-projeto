package br.com.lawhub.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class Notificacao {
    private static final DateTimeFormatter FMT_DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private Long id;
    private Long usuarioDestinoId;
    private String titulo;
    private String mensagem;
    private String tipo;
    private Long referenciaId;
    private LocalDateTime dataHoraEnvio;
    private boolean lida;

    public Notificacao() {
    }

    public Notificacao(Long usuarioDestinoId, String titulo, String mensagem, String tipo, Long referenciaId) {
        this.usuarioDestinoId = usuarioDestinoId;
        this.titulo = titulo;
        this.mensagem = mensagem;
        this.tipo = tipo;
        this.referenciaId = referenciaId;
        this.dataHoraEnvio = LocalDateTime.now();
        this.lida = false;
    }

    public String getDataHoraFormatada() {
        return dataHoraEnvio != null ? dataHoraEnvio.format(FMT_DATA_HORA) : "-";
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getUsuarioDestinoId() { return usuarioDestinoId; }
    public void setUsuarioDestinoId(Long usuarioDestinoId) { this.usuarioDestinoId = usuarioDestinoId; }

    public String getTitulo() { return titulo; }
    public void setTitulo(String titulo) { this.titulo = titulo; }

    public String getMensagem() { return mensagem; }
    public void setMensagem(String mensagem) { this.mensagem = mensagem; }

    public String getTipo() { return tipo; }
    public void setTipo(String tipo) { this.tipo = tipo; }

    public Long getReferenciaId() { return referenciaId; }
    public void setReferenciaId(Long referenciaId) { this.referenciaId = referenciaId; }

    public LocalDateTime getDataHoraEnvio() { return dataHoraEnvio; }
    public void setDataHoraEnvio(LocalDateTime dataHoraEnvio) { this.dataHoraEnvio = dataHoraEnvio; }

    public boolean isLida() { return lida; }
    public void setLida(boolean lida) { this.lida = lida; }
}
