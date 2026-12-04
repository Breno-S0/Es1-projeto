package br.com.lawhub;

import br.com.lawhub.config.DatabaseConnection;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

public class Main {
    public static void main(String[] args) {
        DatabaseConnection.inicializarBanco();
        popularDadosIniciais();
        System.out.println("Fase 1 concluida: banco lawhub.db inicializado e populado.");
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