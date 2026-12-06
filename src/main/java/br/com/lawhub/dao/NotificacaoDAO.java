package br.com.lawhub.dao;

import br.com.lawhub.config.DatabaseManager;
import br.com.lawhub.model.Notificacao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class NotificacaoDAO {
    private final DatabaseManager databaseManager;

    public NotificacaoDAO(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    public Notificacao salvar(Notificacao notificacao) {
        String sql = """
                INSERT INTO notificacoes (usuario_destino_id, titulo, mensagem, tipo, referencia_id, data_hora_envio, lida)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
        LocalDateTime envio = notificacao.getDataHoraEnvio() != null ? notificacao.getDataHoraEnvio() : LocalDateTime.now();
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setLong(1, notificacao.getUsuarioDestinoId());
            stmt.setString(2, notificacao.getTitulo());
            stmt.setString(3, notificacao.getMensagem());
            stmt.setString(4, notificacao.getTipo());
            if (notificacao.getReferenciaId() != null) {
                stmt.setLong(5, notificacao.getReferenciaId());
            } else {
                stmt.setNull(5, Types.INTEGER);
            }
            stmt.setString(6, envio.toString());
            stmt.setInt(7, notificacao.isLida() ? 1 : 0);
            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    notificacao.setId(keys.getLong(1));
                }
            }
            notificacao.setDataHoraEnvio(envio);
            return notificacao;
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao salvar notificação: " + e.getMessage(), e);
        }
    }

    public List<Notificacao> listarPorUsuario(Long idUsuario, int limite) {
        if (idUsuario == null) {
            return List.of();
        }
        String sql = """
                SELECT * FROM notificacoes
                WHERE usuario_destino_id = ?
                ORDER BY data_hora_envio DESC, id DESC
                LIMIT ?
                """;
        List<Notificacao> lista = new ArrayList<>();
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, idUsuario);
            stmt.setInt(2, limite);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Notificacao n = new Notificacao();
                    n.setId(rs.getLong("id"));
                    n.setUsuarioDestinoId(rs.getLong("usuario_destino_id"));
                    n.setTitulo(rs.getString("titulo"));
                    n.setMensagem(rs.getString("mensagem"));
                    n.setTipo(rs.getString("tipo"));
                    long ref = rs.getLong("referencia_id");
                    if (!rs.wasNull()) {
                        n.setReferenciaId(ref);
                    }
                    n.setDataHoraEnvio(LocalDateTime.parse(rs.getString("data_hora_envio")));
                    n.setLida(rs.getInt("lida") == 1);
                    lista.add(n);
                }
            }
            return lista;
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao listar notificações: " + e.getMessage(), e);
        }
    }

    public int contarNaoLidas(Long idUsuario) {
        if (idUsuario == null) {
            return 0;
        }
        String sql = "SELECT COUNT(*) FROM notificacoes WHERE usuario_destino_id = ? AND lida = 0";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, idUsuario);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao contar notificações não lidas: " + e.getMessage(), e);
        }
    }

    public void marcarTodasComoLidas(Long idUsuario) {
        if (idUsuario == null) {
            return;
        }
        String sql = "UPDATE notificacoes SET lida = 1 WHERE usuario_destino_id = ? AND lida = 0";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, idUsuario);
            stmt.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao marcar notificações como lidas: " + e.getMessage(), e);
        }
    }
}
