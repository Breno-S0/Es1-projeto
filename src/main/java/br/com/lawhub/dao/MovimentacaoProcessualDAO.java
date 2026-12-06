package br.com.lawhub.dao;

import br.com.lawhub.config.DatabaseManager;
import br.com.lawhub.model.MovimentacaoProcessual;
import br.com.lawhub.model.enums.FaseProcesso;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class MovimentacaoProcessualDAO {
    private final DatabaseManager databaseManager;

    public MovimentacaoProcessualDAO(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    /**
     * Persiste uma lista de movimentações em transação única, prevenindo duplicatas
     * por meio da restrição UNIQUE(processo_id, data_hora, descricao).
     */
    public int salvarMovimentacoes(Long idProcesso, List<MovimentacaoProcessual> lista) {
        if (idProcesso == null || lista == null || lista.isEmpty()) {
            return 0;
        }
        String sql = """
                INSERT OR IGNORE INTO movimentacoes_processuais
                (processo_id, codigo_movimento, data_hora, descricao, fase_associada, origem)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        int inseridas = 0;
        try (Connection conn = databaseManager.getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                for (MovimentacaoProcessual mov : lista) {
                    stmt.setLong(1, idProcesso);
                    if (mov.getCodigoMovimento() != null) {
                        stmt.setInt(2, mov.getCodigoMovimento());
                    } else {
                        stmt.setNull(2, Types.INTEGER);
                    }
                    stmt.setString(3, mov.getDataHora().toString());
                    stmt.setString(4, mov.getDescricao());
                    stmt.setString(5, mov.getFaseAssociada().name());
                    stmt.setString(6, mov.getOrigem() != null ? mov.getOrigem() : "DATAJUD");
                    inseridas += stmt.executeUpdate();
                }
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
            return inseridas;
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao salvar movimentações processuais: " + e.getMessage(), e);
        }
    }

    public List<MovimentacaoProcessual> buscarPorProcesso(Long idProcesso) {
        if (idProcesso == null) {
            return List.of();
        }
        String sql = """
                SELECT * FROM movimentacoes_processuais
                WHERE processo_id = ?
                ORDER BY data_hora DESC, id DESC
                """;
        List<MovimentacaoProcessual> lista = new ArrayList<>();
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, idProcesso);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    MovimentacaoProcessual mov = new MovimentacaoProcessual();
                    mov.setId(rs.getLong("id"));
                    mov.setProcessoId(rs.getLong("processo_id"));
                    int cod = rs.getInt("codigo_movimento");
                    if (!rs.wasNull()) {
                        mov.setCodigoMovimento(cod);
                    }
                    mov.setDataHora(LocalDateTime.parse(rs.getString("data_hora")));
                    mov.setDescricao(rs.getString("descricao"));
                    mov.setFaseAssociada(FaseProcesso.valueOf(rs.getString("fase_associada")));
                    mov.setOrigem(rs.getString("origem"));
                    lista.add(mov);
                }
            }
            return lista;
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao buscar movimentações do processo: " + e.getMessage(), e);
        }
    }
}
