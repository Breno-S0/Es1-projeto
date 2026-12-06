package br.com.lawhub;

import br.com.lawhub.config.DatabaseConnection;
import br.com.lawhub.dao.ProcessoDAO;
import br.com.lawhub.dao.TarefaDAO;
import br.com.lawhub.dao.UsuarioDAO;
import br.com.lawhub.model.StatusTarefa;
import br.com.lawhub.model.Tarefa;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;

public class Main {
    public static void main(String[] args) {
        DatabaseConnection.inicializarBanco();
        popularDadosIniciais();
        testarDAOs();
    }

    private static void testarDAOs() {
        UsuarioDAO usuarioDAO = new UsuarioDAO();
        ProcessoDAO processoDAO = new ProcessoDAO();
        TarefaDAO tarefaDAO = new TarefaDAO();

        System.out.println("Processos do Advogado 1: " + processoDAO.buscarPorAdvogado(1L));
        System.out.println("Equipe do Processo 1: " + usuarioDAO.buscarEquipePorProcesso(1L));
        System.out.println("Estagiaria 2 tem acesso ao Processo 1? " + usuarioDAO.possuiAcessoProcesso(2L, 1L));
        System.out.println("Estagiaria 2 tem acesso ao Processo 2? " + usuarioDAO.possuiAcessoProcesso(2L, 2L));

        Tarefa nova = new Tarefa(
            null,
            "Redigir contestacao",
            "Preparar minuta inicial",
            StatusTarefa.ATRIBUIDA,
            LocalDate.now().plusDays(5),
            1L,
            1L,
            2L
        );

        tarefaDAO.criar(nova);
        System.out.println("Tarefa criada: " + nova);

        tarefaDAO.atualizarStatus(nova.getId(), StatusTarefa.EM_ANDAMENTO);
        tarefaDAO.atualizarDados(nova.getId(), "Minuta revisada com provas", LocalDate.now().plusDays(7), 1L);

        System.out.println("Tarefa apos updates: " + tarefaDAO.buscarPorId(nova.getId()).orElseThrow());
        System.out.println("Quadro do Advogado 1: " + tarefaDAO.buscarPorEquipeAdvogado(1L));
    }

    private static void popularDadosIniciais() {
        String[] inserts = {
            "INSERT OR IGNORE INTO usuarios (id, nome, email, tipo_perfil, ativo) VALUES (1, 'Dr. Carlos Mendes', 'carlos@lawhub.com', 'ADVOGADO', 1);",
            "INSERT OR IGNORE INTO usuarios (id, nome, email, tipo_perfil, ativo) VALUES (2, 'Ana Estagiaria', 'ana@lawhub.com', 'ESTAGIARIO', 1);",
            "INSERT OR IGNORE INTO usuarios (id, nome, email, tipo_perfil, ativo) VALUES (3, 'Dra. Julia Externa', 'julia@lawhub.com', 'ADVOGADO', 1);",
            "INSERT OR IGNORE INTO processos (id, numero_cnj, fase_atual, status_ativo) VALUES (1, '0001234-56.2026.8.26.0566', 'INSTRUTORIA', 1);",
            "INSERT OR IGNORE INTO processos (id, numero_cnj, fase_atual, status_ativo) VALUES (2, '0009876-12.2026.8.26.0566', 'POSTULATORIA', 1);",
            "INSERT OR IGNORE INTO processo_equipe (processo_id, usuario_id) VALUES (1, 1);",
            "INSERT OR IGNORE INTO processo_equipe (processo_id, usuario_id) VALUES (1, 2);",
            "INSERT OR IGNORE INTO processo_equipe (processo_id, usuario_id) VALUES (2, 1);"
        };

        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement()) {
            for (String sql : inserts) {
                stmt.execute(sql);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao popular seed inicial: " + e.getMessage(), e);
        }
    }
}