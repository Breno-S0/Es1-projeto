package br.com.lawhub.controller;

import br.com.lawhub.config.DatabaseConnection;
import br.com.lawhub.dao.ProcessoDAO;
import br.com.lawhub.dao.TarefaDAO;
import br.com.lawhub.dao.UsuarioDAO;
import br.com.lawhub.model.StatusTarefa;
import br.com.lawhub.model.Tarefa;
import br.com.lawhub.service.NotificacaoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TarefaControllerTest {

    @TempDir
    Path tempDir;

    private TarefaController controller;

    @BeforeEach
    void setUp() throws Exception {
        Path dbFile = tempDir.resolve("lawhub-test.db");
        DatabaseConnection.setUrl("jdbc:sqlite:" + dbFile.toAbsolutePath());
        DatabaseConnection.inicializarBanco();

        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute("INSERT INTO usuarios (id, nome, email, tipo_perfil, ativo) VALUES (1, 'Dr. Carlos', 'carlos@lawhub.com', 'ADVOGADO', 1);");
            stmt.execute("INSERT INTO usuarios (id, nome, email, tipo_perfil, ativo) VALUES (2, 'Ana Estagiaria', 'ana@lawhub.com', 'ESTAGIARIO', 1);");
            stmt.execute("INSERT INTO usuarios (id, nome, email, tipo_perfil, ativo) VALUES (3, 'Dra. Julia Externa', 'julia@lawhub.com', 'ADVOGADO', 1);");
            stmt.execute("INSERT INTO processos (id, numero_cnj, fase_atual, status_ativo) VALUES (1, '0001234-56.2026.8.26.0566', 'INSTRUTORIA', 1);");
            stmt.execute("INSERT INTO processos (id, numero_cnj, fase_atual, status_ativo) VALUES (2, '0009876-12.2026.8.26.0566', 'POSTULATORIA', 1);");
            stmt.execute("INSERT INTO processo_equipe (processo_id, usuario_id) VALUES (1, 1);");
            stmt.execute("INSERT INTO processo_equipe (processo_id, usuario_id) VALUES (1, 2);");
            stmt.execute("INSERT INTO processo_equipe (processo_id, usuario_id) VALUES (2, 1);");
        }

        controller = new TarefaController(
            new TarefaDAO(),
            new ProcessoDAO(),
            new UsuarioDAO(),
            new NotificacaoService()
        );
    }

    @Test
    void deveCriarTarefaComStatusInicialAtribuida() {
        LocalDate limite = LocalDate.now().plusDays(5);

        Tarefa criada = controller.criarTarefa(
            "Redigir contestacao", "Minuta inicial", limite, 1L, 1L, 2L
        );

        assertNotNull(criada.getId());
        assertEquals(StatusTarefa.ATRIBUIDA, criada.getStatus());
        assertEquals(1L, criada.getProcessoId());
        assertEquals(2L, criada.getResponsavelId());

        List<Tarefa> quadro = controller.carregarQuadroTarefas(1L);
        assertEquals(1, quadro.size());
    }

    @Test
    void deveBloquearAtribuicaoParaUsuarioForaDaEquipeDoProcesso() {
        LocalDate limite = LocalDate.now().plusDays(3);

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> controller.criarTarefa("Protocolar peticao", "Urgente", limite, 1L, 1L, 3L)
        );

        assertTrue(ex.getMessage().contains("RN-3"));
    }

    @Test
    void deveRejeitarTarefaSemTituloOuSemDataLimite() {
        assertThrows(IllegalArgumentException.class,
            () -> controller.criarTarefa("   ", "Desc", LocalDate.now().plusDays(1), 1L, 1L, 2L));

        assertThrows(IllegalArgumentException.class,
            () -> controller.criarTarefa("Titulo", "Desc", null, 1L, 1L, 2L));
    }

    @Test
    void deveAlterarStatusDaTarefaEPersistir() {
        Tarefa criada = controller.criarTarefa(
            "Revisar provas", "Anexos", LocalDate.now().plusDays(2), 1L, 1L, 2L
        );

        Tarefa atualizada = controller.alterarStatusTarefa(criada.getId(), StatusTarefa.EM_ANDAMENTO);

        assertEquals(StatusTarefa.EM_ANDAMENTO, atualizada.getStatus());
        assertEquals(StatusTarefa.EM_ANDAMENTO, controller.carregarQuadroTarefas(1L).getFirst().getStatus());
    }

    @Test
    void deveEditarDadosDaTarefaNoMesmoProcesso() {
        Tarefa criada = controller.criarTarefa(
            "Analisar autos", "Inicial", LocalDate.now().plusDays(2), 1L, 1L, 2L
        );
        LocalDate novaData = LocalDate.now().plusDays(10);

        Tarefa editada = controller.editarTarefa(criada.getId(), "Descricao atualizada", novaData, 1L);

        assertEquals("Descricao atualizada", editada.getDescricao());
        assertEquals(novaData, editada.getDataLimite());
        assertEquals(1L, editada.getProcessoId());
    }

    @Test
    void deveBloquearEdicaoParaProcessoSemAcessoDoResponsavelAtual() {
        // Tarefa atribuida a Ana (2), que so tem acesso ao Processo 1
        Tarefa criada = controller.criarTarefa(
            "Analisar autos", "Inicial", LocalDate.now().plusDays(2), 1L, 1L, 2L
        );

        // Tenta mover para Processo 2 (onde Ana nao participa)
        assertThrows(
            IllegalStateException.class,
            () -> controller.editarTarefa(criada.getId(), "Movida", LocalDate.now().plusDays(4), 2L)
        );
    }

    @Test
    void deveRejeitarDataLimiteNoPassado() {
        LocalDate passado = LocalDate.now().minusDays(1);

        assertThrows(
            IllegalArgumentException.class,
            () -> controller.criarTarefa("Prazo vencido", "Desc", passado, 1L, 1L, 2L)
        );
    }
}