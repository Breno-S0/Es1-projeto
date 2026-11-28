package br.es1.a01.model;

import java.time.LocalDateTime;

/**
 * Representa o resultado consolidado de uma tentativa de sincronização com o DataJud.
 */
public class ResultadoSincronizacao {
    private final boolean sincronizado;
    private final String mensagemAviso;
    private final String origemDados;
    private final int novasMovimentacoesSalvas;
    private final LocalDateTime executadoEm;

    public ResultadoSincronizacao(
            boolean sincronizado,
            String mensagemAviso,
            String origemDados,
            int novasMovimentacoesSalvas,
            LocalDateTime executadoEm
    ) {
        this.sincronizado = sincronizado;
        this.mensagemAviso = mensagemAviso;
        this.origemDados = origemDados;
        this.novasMovimentacoesSalvas = novasMovimentacoesSalvas;
        this.executadoEm = executadoEm;
    }

    public static ResultadoSincronizacao sucesso(String origemDados, int novasMovimentacoesSalvas) {
        return new ResultadoSincronizacao(true, null, origemDados, novasMovimentacoesSalvas, LocalDateTime.now());
    }

    public static ResultadoSincronizacao falhaFallback(String mensagemAviso, String origemDados) {
        return new ResultadoSincronizacao(false, mensagemAviso, origemDados, 0, LocalDateTime.now());
    }

    public boolean isSincronizado() {
        return sincronizado;
    }

    public String getMensagemAviso() {
        return mensagemAviso;
    }

    public String getOrigemDados() {
        return origemDados;
    }

    public int getNovasMovimentacoesSalvas() {
        return novasMovimentacoesSalvas;
    }

    public LocalDateTime getExecutadoEm() {
        return executadoEm;
    }
}
