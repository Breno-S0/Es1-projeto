package br.es1.a01.dao;

import br.es1.a01.model.TipoPerfil;
import br.es1.a01.model.Usuario;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Implementação JDBC (SQLite) de {@link UsuarioDAO}.
 */
public class UsuarioDAOImpl implements UsuarioDAO {
    private final DatabaseConnection databaseConnection;

    public UsuarioDAOImpl(DatabaseConnection databaseConnection) {
        this.databaseConnection = databaseConnection;
    }

    @Override
    public Optional<Usuario> buscarPorId(Long idUsuario) {
        String sql = "SELECT id, nome, email, tipo_perfil, ativo FROM usuarios WHERE id = ?";
        try (Connection conn = databaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, idUsuario);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
            return Optional.empty();
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao buscar usuário por id=" + idUsuario, e);
        }
    }

    @Override
    public boolean possuiAcessoProcesso(Long idUsuario, Long idProcesso) {
        String sql = """
                SELECT 1
                FROM processo_advogados pa
                INNER JOIN usuarios u ON u.id = pa.usuario_id
                WHERE pa.usuario_id = ?
                  AND pa.processo_id = ?
                  AND u.ativo = 1
                  AND u.tipo_perfil = 'ADVOGADO'
                LIMIT 1
                """;
        try (Connection conn = databaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, idUsuario);
            ps.setLong(2, idProcesso);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Erro ao verificar acesso do usuário " + idUsuario + " ao processo " + idProcesso, e);
        }
    }

    @Override
    public List<Usuario> listarPorPerfil(TipoPerfil perfil) {
        String sql = "SELECT id, nome, email, tipo_perfil, ativo FROM usuarios WHERE tipo_perfil = ? AND ativo = 1 ORDER BY id ASC";
        List<Usuario> usuarios = new ArrayList<>();
        try (Connection conn = databaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, perfil.name());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    usuarios.add(mapRow(rs));
                }
            }
            return usuarios;
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao listar usuários do perfil " + perfil, e);
        }
    }

    @Override
    public Long inserir(Usuario usuario) {
        String sql = "INSERT INTO usuarios (nome, email, tipo_perfil, ativo) VALUES (?, ?, ?, ?)";
        try (Connection conn = databaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, usuario.getNome());
            ps.setString(2, usuario.getEmail());
            ps.setString(3, usuario.getTipoPerfil().name());
            ps.setInt(4, usuario.isAtivo() ? 1 : 0);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    long id = keys.getLong(1);
                    usuario.setId(id);
                    return id;
                }
            }
            throw new IllegalStateException("Falha ao obter ID gerado ao inserir usuário.");
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao inserir usuário: " + usuario.getEmail(), e);
        }
    }

    private Usuario mapRow(ResultSet rs) throws SQLException {
        return new Usuario(
                rs.getLong("id"),
                rs.getString("nome"),
                rs.getString("email"),
                TipoPerfil.valueOf(rs.getString("tipo_perfil")),
                rs.getInt("ativo") == 1
        );
    }
}
