package br.com.lawhub.dao;

import br.com.lawhub.config.DatabaseConnection;
import br.com.lawhub.model.Processo;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ProcessoDAO {

    public Optional<Processo> buscarPorId(Long idProcesso) {
        String sql = "SELECT id, numero_cnj, fase_atual, status_ativo FROM processos WHERE id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, idProcesso);

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapear(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao buscar processo por ID: " + e.getMessage(), e);
        }
    }

    public List<Processo> buscarPorAdvogado(Long idAdvogado) {
        String sql = """
            SELECT p.id, p.numero_cnj, p.fase_atual, p.status_ativo
            FROM processos p
            INNER JOIN processo_equipe pe ON pe.processo_id = p.id
            WHERE pe.usuario_id = ? AND p.status_ativo = 1
            ORDER BY p.id
            """;

        List<Processo> processos = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, idAdvogado);

            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    processos.add(mapear(rs));
                }
            }
            return processos;
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao buscar processos do advogado: " + e.getMessage(), e);
        }
    }

    private Processo mapear(ResultSet rs) throws SQLException {
        return new Processo(
            rs.getLong("id"),
            rs.getString("numero_cnj"),
            rs.getString("fase_atual"),
            rs.getInt("status_ativo") == 1
        );
    }
}