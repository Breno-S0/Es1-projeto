package br.com.lawhub.dao;

import br.com.lawhub.config.DatabaseManager;
import br.com.lawhub.model.SessaoAcesso;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;

public class SessaoAcessoDAO {
    private final DatabaseManager databaseManager;

    public SessaoAcessoDAO(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    public SessaoAcesso registrarSessao(Long idUsuario, String token, String csrfToken, LocalDateTime expiracao) {
        String sql = """
                INSERT INTO sessoes_acesso (usuario_id, token, csrf_token, data_hora_login, data_hora_expiracao, ativa)
                VALUES (?, ?, ?, ?, ?, 1)
                """;
        LocalDateTime agora = LocalDateTime.now();
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setLong(1, idUsuario);
            stmt.setString(2, token);
            stmt.setString(3, csrfToken);
            stmt.setString(4, agora.toString());
            stmt.setString(5, expiracao.toString());
            stmt.executeUpdate();
            Long idGerado = null;
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    idGerado = keys.getLong(1);
                }
            }
            return new SessaoAcesso(idGerado, idUsuario, token, csrfToken, agora, expiracao, true);
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao registrar sessão de acesso: " + e.getMessage(), e);
        }
    }

    public SessaoAcesso buscarPorTokenAtivo(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        String sql = "SELECT * FROM sessoes_acesso WHERE token = ? AND ativa = 1";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, token);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    SessaoAcesso sessao = new SessaoAcesso();
                    sessao.setId(rs.getLong("id"));
                    sessao.setUsuarioId(rs.getLong("usuario_id"));
                    sessao.setToken(rs.getString("token"));
                    sessao.setCsrfToken(rs.getString("csrf_token"));
                    sessao.setDataHoraLogin(LocalDateTime.parse(rs.getString("data_hora_login")));
                    sessao.setDataHoraExpiracao(LocalDateTime.parse(rs.getString("data_hora_expiracao")));
                    sessao.setAtiva(rs.getInt("ativa") == 1);
                    return sessao;
                }
            }
            return null;
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao consultar sessão ativa: " + e.getMessage(), e);
        }
    }

    public void encerrarSessao(String token) {
        if (token == null || token.isBlank()) {
            return;
        }
        String sql = "UPDATE sessoes_acesso SET ativa = 0 WHERE token = ?";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, token);
            stmt.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao encerrar sessão: " + e.getMessage(), e);
        }
    }
}
