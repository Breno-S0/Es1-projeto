package br.com.lawhub.config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class DatabaseConnection {
    private static String url = "jdbc:sqlite:lawhub.db";

    public static void setUrl(String novaUrl) {
        url = novaUrl;
    }

    public static Connection getConnection() throws SQLException {
        Connection conn = DriverManager.getConnection(url);
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA foreign_keys = ON;");
        }
        return conn;
    }

    public static void inicializarBanco() {
        String sqlUsuarios = """
            CREATE TABLE IF NOT EXISTS usuarios (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                nome TEXT NOT NULL,
                email TEXT NOT NULL UNIQUE,
                tipo_perfil TEXT NOT NULL,
                ativo INTEGER NOT NULL DEFAULT 1
            );
            """;

        String sqlProcessos = """
            CREATE TABLE IF NOT EXISTS processos (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                numero_cnj TEXT NOT NULL UNIQUE,
                fase_atual TEXT NOT NULL,
                status_ativo INTEGER NOT NULL DEFAULT 1
            );
            """;

        String sqlProcessoEquipe = """
            CREATE TABLE IF NOT EXISTS processo_equipe (
                processo_id INTEGER NOT NULL,
                usuario_id INTEGER NOT NULL,
                PRIMARY KEY (processo_id, usuario_id),
                FOREIGN KEY (processo_id) REFERENCES processos(id),
                FOREIGN KEY (usuario_id) REFERENCES usuarios(id)
            );
            """;

        String sqlTarefas = """
            CREATE TABLE IF NOT EXISTS tarefas (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                titulo TEXT NOT NULL,
                descricao TEXT,
                status TEXT NOT NULL,
                data_limite TEXT NOT NULL,
                processo_id INTEGER NOT NULL,
                criador_id INTEGER NOT NULL,
                responsavel_id INTEGER NOT NULL,
                FOREIGN KEY (processo_id) REFERENCES processos(id),
                FOREIGN KEY (criador_id) REFERENCES usuarios(id),
                FOREIGN KEY (responsavel_id) REFERENCES usuarios(id)
            );
            """;

        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute(sqlUsuarios);
            stmt.execute(sqlProcessos);
            stmt.execute(sqlProcessoEquipe);
            stmt.execute(sqlTarefas);
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao inicializar o banco SQLite: " + e.getMessage(), e);
        }
    }
}