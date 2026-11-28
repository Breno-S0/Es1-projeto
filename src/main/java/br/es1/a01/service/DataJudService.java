package br.es1.a01.service;

import br.es1.a01.model.MovimentacaoProcessual;

import java.util.List;

/**
 * Contrato da camada de serviço responsável por consultar atualizações externas
 * de movimentações processuais no DataJud, sem acoplamento à camada de persistência.
 */
public interface DataJudService {
    List<MovimentacaoProcessual> buscarAtualizacoesExternas(String numeroCNJ);

    String getOrigemDados();
}
