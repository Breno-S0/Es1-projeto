package br.es1.a01.dao;

import br.es1.a01.model.FaseProcesso;
import br.es1.a01.model.MovimentacaoProcessual;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Implementação JDBC (SQLite) de {@link MovimentacaoProcessualDAO}.
 */
public class MovimentacaoProcessualDAOImpl implements MovimentacaoProcessualDAO {
    private final DatabaseConnection databaseConnection;

    public MovimentacaoProcessualDAOImpl(DatabaseConnection databaseConnection) {
        this.databaseConnection = databaseConnection;
    }

    @Override
    public int salvarMovimentacoes(Long idProcesso, List<MovimentacaoProcessual> lista) {
        if (lista == null || lista.isEmpty()) {
            return 0;
        }
        String sql = """
                INSERT OR IGNORE INTO movimentacoes_processuais (processo_id, data_hora, descricao, fase_associada)
                VALUES (?, ?, ?, ?)
                """;
        int inseridas = 0;
        try (Connection conn = databaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            conn.setAutoCommit(false);
            for (MovimentacaoProcessual mov : lista) {
                ps.setLong(1, idProcesso);
                ps.setString(2, mov.getDataHora().toString());
                ps.setString(3, mov.getDescricao());
                ps.setString(4, mov.getFaseAssociada().name());
                inseridas += ps.executeUpdate();
            }
            conn.commit();
            return inseridas;
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao salvar movimentações do processo id=" + idProcesso, e);
        }
    }

    @Override
    public List<MovimentacaoProcessual> buscarPorProcesso(Long idProcesso) {
        String sql = """
                SELECT id, processo_id, data_hora, descricao, fase_associada
                FROM movimentacoes_processuais
                WHERE processo_id = ?
                ORDER BY data_hora DESC, id DESC
                """;
        List<MovimentacaoProcessual> movimentacoes = new ArrayList<>();
        try (Connection conn = databaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, idProcesso);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    movimentacoes.add(new MovimentacaoProcessual(
                            rs.getLong("id"),
                            rs.getLong("processo_id"),
                            LocalDateTime.parse(rs.getString("data_hora")),
                            rs.getString("descricao"),
                            FaseProcesso.valueOf(rs.getString("fase_associada"))
                    ));
                }
            }
            return movimentacoes;
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao buscar movimentações do processo id=" + idProcesso, e);
        }
    }
}
