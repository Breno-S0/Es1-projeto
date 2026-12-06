package br.com.lawhub.dto;

public class ArquivoUploadDTO {
    private final String nomeOriginal;
    private final String contentType;
    private final byte[] conteudo;

    public ArquivoUploadDTO(String nomeOriginal, String contentType, byte[] conteudo) {
        this.nomeOriginal = nomeOriginal;
        this.contentType = contentType;
        this.conteudo = conteudo;
    }

    public String getNomeOriginal() {
        return nomeOriginal;
    }

    public String getContentType() {
        return contentType;
    }

    public byte[] getConteudo() {
        return conteudo;
    }

    public long getTamanhoBytes() {
        return conteudo != null ? conteudo.length : 0L;
    }
}
