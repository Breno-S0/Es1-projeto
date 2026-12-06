package br.com.lawhub.dto;

import br.com.lawhub.model.enums.ModoDataJud;

public class ResultadoSincronizacaoDTO {
    private final boolean sincronizado;
    private final int novasMovimentacoes;
    private final ModoDataJud modoUtilizado;
    private final String mensagemAviso;

    public ResultadoSincronizacaoDTO(boolean sincronizado, int novasMovimentacoes,
                                     ModoDataJud modoUtilizado, String mensagemAviso) {
        this.sincronizado = sincronizado;
        this.novasMovimentacoes = novasMovimentacoes;
        this.modoUtilizado = modoUtilizado;
        this.mensagemAviso = mensagemAviso;
    }

    public boolean isSincronizado() {
        return sincronizado;
    }

    public int getNovasMovimentacoes() {
        return novasMovimentacoes;
    }

    public ModoDataJud getModoUtilizado() {
        return modoUtilizado;
    }

    public String getMensagemAviso() {
        return mensagemAviso;
    }
}
