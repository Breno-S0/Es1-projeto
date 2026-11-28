package br.es1.a01.dao;

import br.es1.a01.model.FaseProcesso;
import br.es1.a01.model.Processo;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Interface DAO responsável pela persistência e consulta da entidade {@link Processo}.
 */
public interface ProcessoDAO {
    List<Processo> buscarPorAdvogado(Long idAdvogado);

    Optional<Processo> buscarPorId(Long idProcesso);

    void atualizarFaseEDataSincronizacao(Long idProcesso, FaseProcesso novaFase, LocalDateTime dataSincronizacao);

    Long inserir(Processo processo);

    void vincularAdvogado(Long idProcesso, Long idAdvogado);
}
