package br.com.lawhub.dto;

import br.com.lawhub.model.Documento;

import java.util.Collections;
import java.util.List;

public class ResultadoEnvioDocumentoDTO {
    public static final int CODIGO_SUCESSO = 1;
    public static final int CODIGO_FORMATO_INVALIDO = 2;
    public static final int CODIGO_PDF_CORROMPIDO = 3;
    public static final int CODIGO_TAMANHO_EXCEDIDO = 4;
    public static final int CODIGO_ACESSO_NEGADO = 5;
    public static final int CODIGO_DADOS_INVALIDOS = 6;

    private final boolean sucesso;
    private final int codigoResultado;
    private final String mensagem;
    private final List<Documento> documentosSalvos;

    public ResultadoEnvioDocumentoDTO(boolean sucesso, int codigoResultado, String mensagem,
                                      List<Documento> documentosSalvos) {
        this.sucesso = sucesso;
        this.codigoResultado = codigoResultado;
        this.mensagem = mensagem;
        this.documentosSalvos = documentosSalvos != null ? documentosSalvos : Collections.emptyList();
    }

    public static ResultadoEnvioDocumentoDTO ok(List<Documento> documentos) {
        return new ResultadoEnvioDocumentoDTO(true, CODIGO_SUCESSO, "Envio concluído", documentos);
    }

    public static ResultadoEnvioDocumentoDTO erro(int codigo, String mensagem) {
        return new ResultadoEnvioDocumentoDTO(false, codigo, mensagem, Collections.emptyList());
    }

    public boolean isSucesso() { return sucesso; }
    public int getCodigoResultado() { return codigoResultado; }
    public String getMensagem() { return mensagem; }
    public List<Documento> getDocumentosSalvos() { return documentosSalvos; }
}
