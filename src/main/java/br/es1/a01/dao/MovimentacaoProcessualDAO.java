package br.es1.a01.dao;

import br.es1.a01.model.MovimentacaoProcessual;

import java.util.List;

/**
 * Interface DAO responsável pela persistência e consulta de {@link MovimentacaoProcessual}.
 */
public interface MovimentacaoProcessualDAO {
    int salvarMovimentacoes(Long idProcesso, List<MovimentacaoProcessual> lista);

    List<MovimentacaoProcessual> buscarPorProcesso(Long idProcesso);
}
