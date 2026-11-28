package br.es1.a01;

import br.es1.a01.controller.AcessoNaoAutorizadoException;
import br.es1.a01.controller.ProcessoController;
import br.es1.a01.dao.DatabaseConnection;
import br.es1.a01.dao.MovimentacaoProcessualDAO;
import br.es1.a01.dao.MovimentacaoProcessualDAOImpl;
import br.es1.a01.dao.ProcessoDAO;
import br.es1.a01.dao.ProcessoDAOImpl;
import br.es1.a01.dao.UsuarioDAO;
import br.es1.a01.dao.UsuarioDAOImpl;
import br.es1.a01.model.FaseProcesso;
import br.es1.a01.model.MovimentacaoProcessual;
import br.es1.a01.model.Processo;
import br.es1.a01.model.ResultadoSincronizacao;
import br.es1.a01.service.DataJudMode;
import br.es1.a01.service.DataJudServiceRouter;
import br.es1.a01.view.PainelProcessosView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Suite de testes integrados da User Story A.01 cobrindo todos os 11 cenários obrigatórios
 * com banco SQLite real (camada DAO) e arquitetura MVC.
 */
class ProcessoA01Test {

    @TempDir
    Path tempDir;

    private String jdbcUrl;
    private DatabaseConnection db;
    private UsuarioDAO usuarioDAO;
    private ProcessoDAO processoDAO;
    private MovimentacaoProcessualDAO movimentacaoDAO;
    private DataJudServiceRouter dataJudRouter;
    private ProcessoController controller;
    private PainelProcessosView view;

    @BeforeEach
    void setUp() {
        jdbcUrl = "jdbc:sqlite:" + tempDir.resolve("test_a01.db");
        db = new DatabaseConnection(jdbcUrl);
        db.inicializarSchema();
        db.popularDadosDemonstracaoSeVazio();

        usuarioDAO = new UsuarioDAOImpl(db);
        processoDAO = new ProcessoDAOImpl(db);
        movimentacaoDAO = new MovimentacaoProcessualDAOImpl(db);
        dataJudRouter = new DataJudServiceRouter(DataJudMode.DEMO_SUCCESS);
        controller = new ProcessoController(usuarioDAO, processoDAO, movimentacaoDAO, dataJudRouter);
        view = new PainelProcessosView(controller, dataJudRouter);
    }

    @Test
    @DisplayName("1. Listagem de processos em andamento")
    void deveListarProcessosEmAndamento() {
        List<Processo> processos = controller.listarProcessosAdvogado(1L);

        assertEquals(3, processos.size(), "Dra. Ana possui 3 processos em andamento (o 4º está arquivado)");
        assertTrue(processos.stream().allMatch(Processo::isEmAndamento));
    }

    @Test
    @DisplayName("2. Processos vinculados exclusivamente ao advogado correto")
    void deveRetornarApenasProcessosDoAdvogadoCorreto() {
        List<Processo> processosAna = controller.listarProcessosAdvogado(1L);
        List<Processo> processosCarlos = controller.listarProcessosAdvogado(2L);

        assertEquals(List.of(1L, 2L, 3L), processosAna.stream().map(Processo::getId).toList());
        assertEquals(List.of(5L), processosCarlos.stream().map(Processo::getId).toList());
        assertFalse(processosAna.stream().anyMatch(p -> p.getId().equals(4L)), "Processo arquivado não deve ser listado");
        assertFalse(processosAna.stream().anyMatch(p -> p.getId().equals(5L)), "Processo de outro advogado não deve ser listado");
    }

    @Test
    @DisplayName("3. Sincronização bem-sucedida com DataJud (modo demonstração)")
    void deveSincronizarComSucesso() {
        dataJudRouter.setModoAtual(DataJudMode.DEMO_SUCCESS);
        List<Processo> processos = controller.listarProcessosAdvogado(1L);

        ResultadoSincronizacao resultado = controller.sincronizarMovimentacoes(processos);

        assertTrue(resultado.isSincronizado());
        assertNull(resultado.getMensagemAviso());
        assertEquals(3, resultado.getNovasMovimentacoesSalvas());
    }

    @Test
    @DisplayName("4. Atualização e persistência local dos dados após sincronização (sem duplicação)")
    void deveAtualizarEPersistirDadosLocaisSemDuplicar() {
        dataJudRouter.setModoAtual(DataJudMode.DEMO_SUCCESS);
        Processo antes = controller.obterDetalhesProcesso(1L, 1L);
        assertEquals(FaseProcesso.INSTRUTORIA, antes.getFaseAtual());
        LocalDateTime syncAnterior = antes.getUltimaAtualizacaoDataJud();

        List<Processo> processos = controller.listarProcessosAdvogado(1L);
        ResultadoSincronizacao primeiraSync = controller.sincronizarMovimentacoes(processos);
        assertTrue(primeiraSync.isSincronizado());
        assertEquals(3, primeiraSync.getNovasMovimentacoesSalvas());

        Processo depois = controller.obterDetalhesProcesso(1L, 1L);
        assertEquals(FaseProcesso.DECISORIA, depois.getFaseAtual(), "Fase deve ser atualizada com a movimentação mais recente");
        assertTrue(depois.getUltimaAtualizacaoDataJud().isAfter(syncAnterior));

        List<MovimentacaoProcessual> movs = controller.obterMovimentacoesProcesso(1L, 1L);
        assertEquals(4, movs.size(), "3 movimentações iniciais + 1 nova sincronizada");

        // Segunda sincronização com os mesmos dados deve ser idempotente
        ResultadoSincronizacao segundaSync = controller.sincronizarMovimentacoes(processos);
        assertTrue(segundaSync.isSincronizado());
        assertEquals(0, segundaSync.getNovasMovimentacoesSalvas(), "Não deve duplicar movimentações já salvas");
    }

    @Test
    @DisplayName("5 e 6. Falha do DataJud e fallback para últimos dados salvos com mensagem prevista")
    void deveAplicarFallbackQuandoDataJudFalhar() {
        dataJudRouter.setModoAtual(DataJudMode.DEMO_FAILURE);

        Map<String, Object> resposta = view.acessarAreaProcessos(1L, true);

        assertEquals(Boolean.FALSE, resposta.get("sincronizado"));
        assertEquals(
                "Não foi possível sincronizar. Exibindo últimos dados salvos.",
                resposta.get("aviso")
        );

        @SuppressWarnings("unchecked")
        List<Processo> processosExibidos = (List<Processo>) resposta.get("processos");
        assertEquals(3, processosExibidos.size(), "Deve exibir os últimos processos salvos localmente");
        assertEquals(FaseProcesso.INSTRUTORIA, processosExibidos.get(0).getFaseAtual());
    }

    @Test
    @DisplayName("7. Lista vazia exibe mensagem prevista")
    void deveExibirMensagemQuandoListaEstiverVazia() {
        Map<String, Object> resposta = view.acessarAreaProcessos(3L, true);

        @SuppressWarnings("unchecked")
        List<Processo> processos = (List<Processo>) resposta.get("processos");
        assertTrue(processos.isEmpty());
        assertEquals("Não há processos em andamento para exibir.", resposta.get("mensagem"));
    }

    @Test
    @DisplayName("8. Consulta de detalhes de processo autorizado")
    void deveConsultarDetalhesDoProcesso() {
        Processo detalhes = controller.obterDetalhesProcesso(1L, 2L);

        assertEquals(2L, detalhes.getId());
        assertEquals("0009876-12.2023.8.26.0002", detalhes.getNumeroCNJ());
        assertEquals(FaseProcesso.DECISORIA, detalhes.getFaseAtual());
        assertTrue(detalhes.isStatusAtivo());
    }

    @Test
    @DisplayName("9. Consulta de histórico de movimentações ordenado da mais recente para a mais antiga")
    void deveConsultarHistoricoMovimentacoesOrdenado() {
        List<MovimentacaoProcessual> movs = controller.obterMovimentacoesProcesso(1L, 1L);

        assertEquals(3, movs.size());
        assertTrue(movs.get(0).getDataHora().isAfter(movs.get(1).getDataHora()));
        assertTrue(movs.get(1).getDataHora().isAfter(movs.get(2).getDataHora()));
    }

    @Test
    @DisplayName("10. Bloqueio de acesso não autorizado (outro advogado e perfil cliente)")
    void deveBloquearAcessoNaoAutorizado() {
        // Dra. Ana (1) tentando acessar processo 5 (do Dr. Carlos)
        assertThrows(AcessoNaoAutorizadoException.class,
                () -> controller.obterDetalhesProcesso(1L, 5L));

        assertThrows(AcessoNaoAutorizadoException.class,
                () -> controller.obterMovimentacoesProcesso(1L, 5L));

        // Perfil CLIENTE (4) tentando acessar área de processos do advogado
        assertThrows(AcessoNaoAutorizadoException.class,
                () -> controller.listarProcessosAdvogado(4L));
    }

    @Test
    @DisplayName("11. Persistência mantida após reiniciar a aplicação (novas instâncias de DAO e Controller)")
    void deveManterDadosPersistidosAposReiniciarAplicacao() {
        // Sessão 1: sincroniza e persiste no SQLite em disco
        dataJudRouter.setModoAtual(DataJudMode.DEMO_SUCCESS);
        List<Processo> processosAntes = controller.listarProcessosAdvogado(1L);
        ResultadoSincronizacao sync = controller.sincronizarMovimentacoes(processosAntes);
        assertTrue(sync.isSincronizado());
        assertEquals(3, sync.getNovasMovimentacoesSalvas());

        // Sessão 2: simula reinicialização completa da aplicação apontando para o mesmo arquivo SQLite
        DatabaseConnection novaConexao = new DatabaseConnection(jdbcUrl);
        novaConexao.inicializarSchema();
        novaConexao.popularDadosDemonstracaoSeVazio();

        ProcessoController novoController = new ProcessoController(
                new UsuarioDAOImpl(novaConexao),
                new ProcessoDAOImpl(novaConexao),
                new MovimentacaoProcessualDAOImpl(novaConexao),
                new DataJudServiceRouter(DataJudMode.DEMO_FAILURE)
        );

        Processo processoPersistido = novoController.obterDetalhesProcesso(1L, 1L);
        List<MovimentacaoProcessual> movsPersistidas = novoController.obterMovimentacoesProcesso(1L, 1L);

        assertEquals(FaseProcesso.DECISORIA, processoPersistido.getFaseAtual());
        assertEquals(4, movsPersistidas.size());
        assertTrue(movsPersistidas.get(0).getDescricao().contains("[DEMO DataJud]"));
    }
}
