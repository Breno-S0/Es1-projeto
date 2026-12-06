package br.com.lawhub.dao;

import br.com.lawhub.config.DatabaseConnection;
import br.com.lawhub.model.TipoPerfil;
import br.com.lawhub.model.Usuario;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class UsuarioDAO {

    public Optional<Usuario> buscarPorId(Long idUsuario) {
        String sql = "SELECT id, nome, email, tipo_perfil, ativo FROM usuarios WHERE id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, idUsuario);

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapear(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao buscar usuario por ID: " + e.getMessage(), e);
        }
    }

    public boolean possuiAcessoProcesso(Long idUsuario, Long idProcesso) {
        String sql = """
            SELECT 1
            FROM processo_equipe
            WHERE usuario_id = ? AND processo_id = ?
            LIMIT 1
            """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, idUsuario);
            stmt.setLong(2, idProcesso);

            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao verificar acesso ao processo: " + e.getMessage(), e);
        }
    }

    public List<Usuario> buscarEquipePorProcesso(Long idProcesso) {
        String sql = """
            SELECT u.id, u.nome, u.email, u.tipo_perfil, u.ativo
            FROM usuarios u
            INNER JOIN processo_equipe pe ON pe.usuario_id = u.id
            WHERE pe.processo_id = ? AND u.ativo = 1
            ORDER BY u.nome
            """;

        List<Usuario> equipe = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, idProcesso);

            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    equipe.add(mapear(rs));
                }
            }
            return equipe;
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao buscar equipe do processo: " + e.getMessage(), e);
        }
    }

    private Usuario mapear(ResultSet rs) throws SQLException {
        return new Usuario(
            rs.getLong("id"),
            rs.getString("nome"),
            rs.getString("email"),
            TipoPerfil.valueOf(rs.getString("tipo_perfil")),
            rs.getInt("ativo") == 1
        );
    }
}