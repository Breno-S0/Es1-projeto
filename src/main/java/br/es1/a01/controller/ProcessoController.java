package br.es1.a01.controller;

import br.es1.a01.dao.MovimentacaoProcessualDAO;
import br.es1.a01.dao.ProcessoDAO;
import br.es1.a01.dao.UsuarioDAO;
import br.es1.a01.model.FaseProcesso;
import br.es1.a01.model.MovimentacaoProcessual;
import br.es1.a01.model.Processo;
import br.es1.a01.model.ResultadoSincronizacao;
import br.es1.a01.model.TipoPerfil;
import br.es1.a01.model.Usuario;
import br.es1.a01.service.DataJudException;
import br.es1.a01.service.DataJudService;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * Controller MVC da User Story A.01.
 * Orquestra o fluxo entre a View, a camada DAO (persistência) e o serviço externo DataJud.
 */
public class ProcessoController {
    public static final String MSG_LISTA_VAZIA = "Não há processos em andamento para exibir.";
    public static final String MSG_FALHA_SINCRONIZACAO = "Não foi possível sincronizar. Exibindo últimos dados salvos.";

    private final UsuarioDAO usuarioDAO;
    private final ProcessoDAO processoDAO;
    private final MovimentacaoProcessualDAO movimentacaoDAO;
    private final DataJudService dataJudService;

    public ProcessoController(
            UsuarioDAO usuarioDAO,
            ProcessoDAO processoDAO,
            MovimentacaoProcessualDAO movimentacaoDAO,
            DataJudService dataJudService
    ) {
        this.usuarioDAO = usuarioDAO;
        this.processoDAO = processoDAO;
        this.movimentacaoDAO = movimentacaoDAO;
        this.dataJudService = dataJudService;
    }

    /**
     * Lista os advogados ativos cadastrados (apoio à seleção de contexto na demonstração).
     */
    public List<Usuario> listarAdvogados() {
        return usuarioDAO.listarPorPerfil(TipoPerfil.ADVOGADO);
    }

    /**
     * Valida se o usuário existe e possui perfil ADVOGADO ativo e retorna seus processos em andamento.
     */
    public List<Processo> listarProcessosAdvogado(Long idAdvogado) {
        if (idAdvogado == null) {
            throw new AcessoNaoAutorizadoException("Identificador do advogado não informado.");
        }
        Usuario usuario = usuarioDAO.buscarPorId(idAdvogado)
                .orElseThrow(() -> new AcessoNaoAutorizadoException("Usuário não encontrado."));

        if (!usuario.isAtivo() || !usuario.isAdvogado()) {
            throw new AcessoNaoAutorizadoException(
                    "Acesso negado: apenas advogados ativos podem acessar a área de processos.");
        }
        return processoDAO.buscarPorAdvogado(idAdvogado);
    }

    /**
     * Tenta sincronizar movimentações com o DataJud para cada processo em andamento.
     * Em caso de sucesso, persiste as novas movimentações e atualiza a fase/data via DAO.
     * Em caso de falha, aciona fallback preservando os últimos dados salvos localmente.
     */
    public ResultadoSincronizacao sincronizarMovimentacoes(List<Processo> processos) {
        if (processos == null || processos.isEmpty()) {
            return ResultadoSincronizacao.sucesso(dataJudService.getOrigemDados(), 0);
        }

        int totalNovasMovimentacoes = 0;
        LocalDateTime agora = LocalDateTime.now().withNano(0);

        try {
            for (Processo processo : processos) {
                List<MovimentacaoProcessual> novasMovs =
                        dataJudService.buscarAtualizacoesExternas(processo.getNumeroCNJ());

                if (novasMovs != null && !novasMovs.isEmpty()) {
                    totalNovasMovimentacoes += movimentacaoDAO.salvarMovimentacoes(processo.getId(), novasMovs);

                    FaseProcesso novaFase = novasMovs.stream()
                            .max(Comparator.comparing(MovimentacaoProcessual::getDataHora))
                            .map(MovimentacaoProcessual::getFaseAssociada)
                            .orElse(processo.getFaseAtual());

                    processoDAO.atualizarFaseEDataSincronizacao(processo.getId(), novaFase, agora);
                    processo.setFaseAtual(novaFase);
                    processo.setUltimaAtualizacaoDataJud(agora);
                } else {
                    processoDAO.atualizarFaseEDataSincronizacao(processo.getId(), processo.getFaseAtual(), agora);
                    processo.setUltimaAtualizacaoDataJud(agora);
                }
            }
            return ResultadoSincronizacao.sucesso(dataJudService.getOrigemDados(), totalNovasMovimentacoes);
        } catch (DataJudException e) {
            return ResultadoSincronizacao.falhaFallback(MSG_FALHA_SINCRONIZACAO, dataJudService.getOrigemDados());
        }
    }

    /**
     * Valida autorização do advogado e retorna os detalhes persistidos do processo selecionado.
     */
    public Processo obterDetalhesProcesso(Long idAdvogado, Long idProcesso) {
        validarAutorizacaoProcesso(idAdvogado, idProcesso);
        return processoDAO.buscarPorId(idProcesso)
                .orElseThrow(() -> new NoSuchElementException("Processo não encontrado: id=" + idProcesso));
    }

    /**
     * Valida autorização do advogado e retorna o histórico de movimentações do processo.
     */
    public List<MovimentacaoProcessual> obterMovimentacoesProcesso(Long idAdvogado, Long idProcesso) {
        validarAutorizacaoProcesso(idAdvogado, idProcesso);
        return movimentacaoDAO.buscarPorProcesso(idProcesso);
    }

    private void validarAutorizacaoProcesso(Long idAdvogado, Long idProcesso) {
        if (idAdvogado == null || idProcesso == null) {
            throw new AcessoNaoAutorizadoException("Advogado e processo devem ser informados.");
        }
        if (!usuarioDAO.possuiAcessoProcesso(idAdvogado, idProcesso)) {
            throw new AcessoNaoAutorizadoException(
                    "Acesso não autorizado: o advogado não possui vínculo com o processo selecionado.");
        }
    }
}
