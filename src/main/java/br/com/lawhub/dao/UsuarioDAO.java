package br.com.lawhub.dao;

import br.com.lawhub.config.DatabaseManager;
import br.com.lawhub.model.Usuario;
import br.com.lawhub.model.enums.StatusConta;
import br.com.lawhub.model.enums.TipoPerfil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class UsuarioDAO {
    private final DatabaseManager databaseManager;

    public UsuarioDAO(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    public Usuario buscarPorId(Long idUsuario) {
        if (idUsuario == null) {
            return null;
        }
        String sql = "SELECT * FROM usuarios WHERE id = ?";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, idUsuario);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapearUsuario(rs);
                }
            }
            return null;
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao buscar usuário por ID: " + e.getMessage(), e);
        }
    }

    public Usuario buscarPorEmailOuUsername(String identificador) {
        if (identificador == null || identificador.isBlank()) {
            return null;
        }
        String limpo = identificador.trim();
        String sql = "SELECT * FROM usuarios WHERE LOWER(username) = LOWER(?) OR LOWER(email) = LOWER(?)";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, limpo);
            stmt.setString(2, limpo);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapearUsuario(rs);
                }
            }
            return null;
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao buscar usuário por credencial: " + e.getMessage(), e);
        }
    }

    public List<Usuario> listarTodos() {
        String sql = "SELECT * FROM usuarios ORDER BY nome ASC";
        List<Usuario> lista = new ArrayList<>();
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                lista.add(mapearUsuario(rs));
            }
            return lista;
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao listar usuários: " + e.getMessage(), e);
        }
    }

    public int contarUsuarios() {
        String sql = "SELECT COUNT(*) FROM usuarios";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao contar usuários: " + e.getMessage(), e);
        }
    }

    public Usuario salvar(Usuario usuario) {
        String sql = """
                INSERT INTO usuarios (username, nome, email, senha_hash, tipo_perfil, status_conta,
                                      cpf_cnpj, telefone, numero_oab, area_atuacao, carga_horaria_semanal, criado_em)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        LocalDateTime criadoEm = usuario.getCriadoEm() != null ? usuario.getCriadoEm() : LocalDateTime.now();
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setString(1, usuario.getUsername());
            stmt.setString(2, usuario.getNome());
            stmt.setString(3, usuario.getEmail());
            stmt.setString(4, usuario.getSenhaHash());
            stmt.setString(5, usuario.getTipoPerfil().name());
            stmt.setString(6, usuario.getStatusConta().name());
            stmt.setString(7, usuario.getCpfCnpj());
            stmt.setString(8, usuario.getTelefone());
            stmt.setString(9, usuario.getNumeroOAB());
            stmt.setString(10, usuario.getAreaAtuacao());
            if (usuario.getCargaHorariaSemanal() != null) {
                stmt.setInt(11, usuario.getCargaHorariaSemanal());
            } else {
                stmt.setNull(11, Types.INTEGER);
            }
            stmt.setString(12, criadoEm.toString());
            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    usuario.setId(keys.getLong(1));
                }
            }
            usuario.setCriadoEm(criadoEm);
            return usuario;
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao salvar usuário: " + e.getMessage(), e);
        }
    }

    public static Usuario mapearUsuario(ResultSet rs) throws SQLException {
        Usuario u = new Usuario();
        u.setId(rs.getLong("id"));
        u.setUsername(rs.getString("username"));
        u.setNome(rs.getString("nome"));
        u.setEmail(rs.getString("email"));
        u.setSenhaHash(rs.getString("senha_hash"));
        u.setTipoPerfil(TipoPerfil.valueOf(rs.getString("tipo_perfil")));
        u.setStatusConta(StatusConta.valueOf(rs.getString("status_conta")));
        u.setCpfCnpj(rs.getString("cpf_cnpj"));
        u.setTelefone(rs.getString("telefone"));
        u.setNumeroOAB(rs.getString("numero_oab"));
        u.setAreaAtuacao(rs.getString("area_atuacao"));
        int carga = rs.getInt("carga_horaria_semanal");
        if (!rs.wasNull()) {
            u.setCargaHorariaSemanal(carga);
        }
        String criadoStr = rs.getString("criado_em");
        if (criadoStr != null && !criadoStr.isBlank()) {
            u.setCriadoEm(LocalDateTime.parse(criadoStr));
        }
        return u;
    }
}
