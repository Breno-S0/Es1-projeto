package br.es1.a01.dao;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Gerencia a conexão JDBC com SQLite, criação do esquema relacional
 * e carga idempotente de dados de demonstração.
 */
public class DatabaseConnection {
    private final String jdbcUrl;

    public DatabaseConnection(String jdbcUrl) {
        this.jdbcUrl = jdbcUrl;
        garantirDiretorioBanco(jdbcUrl);
    }

    public static DatabaseConnection padrao() {
        return new DatabaseConnection("jdbc:sqlite:data/es1_processos.db");
    }

    public String getJdbcUrl() {
        return jdbcUrl;
    }

    public Connection getConnection() throws SQLException {
        Connection conn = DriverManager.getConnection(jdbcUrl);
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA foreign_keys = ON;");
        }
        return conn;
    }

    public void inicializarSchema() {
        try (Connection conn = getConnection(); Statement stmt = conn.createStatement()) {
            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS usuarios (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        nome TEXT NOT NULL,
                        email TEXT NOT NULL UNIQUE,
                        tipo_perfil TEXT NOT NULL,
                        ativo INTEGER NOT NULL DEFAULT 1
                    );
                    """);

            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS processos (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        numero_cnj TEXT NOT NULL UNIQUE,
                        titulo TEXT NOT NULL,
                        fase_atual TEXT NOT NULL,
                        status_ativo INTEGER NOT NULL DEFAULT 1,
                        data_abertura TEXT NOT NULL,
                        ultima_atualizacao_datajud TEXT
                    );
                    """);

            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS processo_advogados (
                        processo_id INTEGER NOT NULL,
                        usuario_id INTEGER NOT NULL,
                        PRIMARY KEY (processo_id, usuario_id),
                        FOREIGN KEY (processo_id) REFERENCES processos(id) ON DELETE CASCADE,
                        FOREIGN KEY (usuario_id) REFERENCES usuarios(id) ON DELETE CASCADE
                    );
                    """);

            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS movimentacoes_processuais (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        processo_id INTEGER NOT NULL,
                        data_hora TEXT NOT NULL,
                        descricao TEXT NOT NULL,
                        fase_associada TEXT NOT NULL,
                        UNIQUE (processo_id, data_hora, descricao),
                        FOREIGN KEY (processo_id) REFERENCES processos(id) ON DELETE CASCADE
                    );
                    """);
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao inicializar o schema do banco de dados SQLite", e);
        }
    }

    /**
     * Insere dados de demonstração apenas quando o banco ainda estiver vazio.
     * Permite demonstrar todos os cenários da User Story A.01 (lista normal,
     * lista vazia, isolamento entre advogados, processo arquivado e fallback).
     */
    public void popularDadosDemonstracaoSeVazio() {
        try (Connection conn = getConnection();
             Statement checkStmt = conn.createStatement();
             ResultSet rs = checkStmt.executeQuery("SELECT COUNT(*) FROM usuarios")) {
            if (rs.next() && rs.getInt(1) > 0) {
                return;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao verificar dados iniciais do banco", e);
        }

        try (Connection conn = getConnection(); Statement stmt = conn.createStatement()) {
            conn.setAutoCommit(false);

            // Usuários de demonstração
            stmt.execute("""
                    INSERT INTO usuarios (id, nome, email, tipo_perfil, ativo) VALUES
                    (1, 'Dra. Ana Silva', 'ana.silva@escritorio.adv.br', 'ADVOGADO', 1),
                    (2, 'Dr. Carlos Souza', 'carlos.souza@escritorio.adv.br', 'ADVOGADO', 1),
                    (3, 'Dra. Marina Costa', 'marina.costa@escritorio.adv.br', 'ADVOGADO', 1),
                    (4, 'João Pereira (Cliente)', 'joao.cliente@email.com', 'CLIENTE', 1);
                    """);

            // Processos de demonstração (inclui 1 arquivado para comprovar filtro "em andamento")
            stmt.execute("""
                    INSERT INTO processos (id, numero_cnj, titulo, fase_atual, status_ativo, data_abertura, ultima_atualizacao_datajud) VALUES
                    (1, '0001234-56.2024.8.26.0100', 'Ação de Indenização por Danos Morais — Silva vs. Empresa X', 'INSTRUTORIA', 1, '2024-03-15', '2026-10-10T09:30:00'),
                    (2, '0009876-12.2023.8.26.0002', 'Ação Trabalhista — Reclamação de Verbas Rescisórias', 'DECISORIA', 1, '2023-08-22', '2026-10-12T14:15:00'),
                    (3, '0015432-89.2025.8.26.0100', 'Execução de Título Extrajudicial — Contrato Comercial', 'POSTULATORIA', 1, '2025-01-20', '2026-10-08T11:00:00'),
                    (4, '0007777-44.2022.8.26.0100', 'Ação de Cobrança Encerrada (Arquivado)', 'ARQUIVADO', 0, '2022-05-10', '2025-06-01T16:00:00'),
                    (5, '0022222-33.2024.8.26.0053', 'Mandado de Segurança Tributário — Indústria Beta', 'RECURSAL', 1, '2024-07-04', '2026-10-11T17:45:00');
                    """);

            // Vínculos advogado <-> processo
            // Dra. Ana (1) tem processos 1, 2, 3 (em andamento) e 4 (arquivado)
            // Dr. Carlos (2) tem processo 5 (em andamento)
            // Dra. Marina (3) não tem processos vinculados (cenário de lista vazia)
            stmt.execute("""
                    INSERT INTO processo_advogados (processo_id, usuario_id) VALUES
                    (1, 1),
                    (2, 1),
                    (3, 1),
                    (4, 1),
                    (5, 2);
                    """);

            // Movimentações iniciais persistidas localmente
            stmt.execute("""
                    INSERT INTO movimentacoes_processuais (processo_id, data_hora, descricao, fase_associada) VALUES
                    (1, '2024-03-15T10:00:00', 'Distribuição por sorteio da petição inicial.', 'POSTULATORIA'),
                    (1, '2024-06-18T14:20:00', 'Contestação apresentada pela parte ré.', 'POSTULATORIA'),
                    (1, '2026-10-10T09:30:00', 'Despacho determinando especificação de provas e audiência de instrução.', 'INSTRUTORIA'),
                    (2, '2023-08-22T09:10:00', 'Protocolo da reclamação trabalhista.', 'POSTULATORIA'),
                    (2, '2024-11-05T15:00:00', 'Encerrada a instrução processual com oitiva de testemunhas.', 'INSTRUTORIA'),
                    (2, '2026-10-12T14:15:00', 'Autos conclusos para prolação de sentença.', 'DECISORIA'),
                    (3, '2025-01-20T11:30:00', 'Distribuição da execução de título extrajudicial.', 'POSTULATORIA'),
                    (3, '2026-10-08T11:00:00', 'Expedição de mandado de citação do executado.', 'POSTULATORIA'),
                    (5, '2024-07-04T13:00:00', 'Impetração de mandado de segurança com pedido liminar.', 'POSTULATORIA'),
                    (5, '2026-10-11T17:45:00', 'Recurso de apelação remetido ao Tribunal de Justiça.', 'RECURSAL');
                    """);

            conn.commit();
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao popular dados de demonstração no SQLite", e);
        }
    }

    private static void garantirDiretorioBanco(String jdbcUrl) {
        if (jdbcUrl == null || !jdbcUrl.startsWith("jdbc:sqlite:")) {
            return;
        }
        String filePart = jdbcUrl.substring("jdbc:sqlite:".length());
        if (filePart.isBlank() || filePart.startsWith(":memory:") || filePart.startsWith("file:")) {
            return;
        }
        Path dbPath = Path.of(filePart);
        Path parent = dbPath.getParent();
        if (parent != null) {
            try {
                Files.createDirectories(parent);
            } catch (Exception e) {
                throw new IllegalStateException("Não foi possível criar o diretório do banco: " + parent, e);
            }
        }
    }
}
