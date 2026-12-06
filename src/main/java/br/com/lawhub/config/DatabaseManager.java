package br.com.lawhub.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class DatabaseManager {
    private final String jdbcUrl;

    public DatabaseManager(Path dbPath) {
        try {
            if (dbPath.getParent() != null) {
                Files.createDirectories(dbPath.getParent());
            }
        } catch (IOException e) {
            throw new IllegalStateException("Não foi possível criar diretório do banco SQLite: " + e.getMessage(), e);
        }
        this.jdbcUrl = "jdbc:sqlite:" + dbPath.toAbsolutePath();
    }

    public Connection getConnection() throws SQLException {
        Connection conn = DriverManager.getConnection(jdbcUrl);
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA foreign_keys = ON;");
            stmt.execute("PRAGMA busy_timeout = 5000;");
        }
        return conn;
    }

    public void inicializarEsquema() {
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA journal_mode = WAL;");
            String sql = carregarRecursoSql("/database/schema.sql");
            for (String comando : sql.split(";")) {
                String limpo = removerComentariosSql(comando).trim();
                if (!limpo.isEmpty()) {
                    stmt.execute(limpo + ";");
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Falha ao inicializar esquema SQLite: " + e.getMessage(), e);
        }
    }

    private String carregarRecursoSql(String resourcePath) {
        try (InputStream in = DatabaseManager.class.getResourceAsStream(resourcePath)) {
            if (in == null) {
                throw new IllegalStateException("Arquivo de esquema não encontrado: " + resourcePath);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Erro ao ler " + resourcePath + ": " + e.getMessage(), e);
        }
    }

    private String removerComentariosSql(String bloco) {
        StringBuilder sb = new StringBuilder();
        for (String linha : bloco.split("\\R")) {
            String trimmed = linha.trim();
            if (!trimmed.startsWith("--")) {
                sb.append(linha).append('\n');
            }
        }
        return sb.toString();
    }
}
