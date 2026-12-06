package br.com.lawhub.dao;

import br.com.lawhub.config.DatabaseConnection;
import br.com.lawhub.model.StatusTarefa;
import br.com.lawhub.model.Tarefa;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class TarefaDAO {

    public Tarefa criar(Tarefa tarefa) {
        String sql = """
            INSERT INTO tarefas (titulo, descricao, status, data_limite, processo_id, criador_id, responsavel_id)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setString(1, tarefa.getTitulo());
            stmt.setString(2, tarefa.getDescricao());
            stmt.setString(3, tarefa.getStatus().name());
            stmt.setString(4, tarefa.getDataLimite().toString());
            stmt.setLong(5, tarefa.getProcessoId());
            stmt.setLong(6, tarefa.getCriadorId());
            stmt.setLong(7, tarefa.getResponsavelId());

            stmt.executeUpdate();

            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    tarefa.setId(keys.getLong(1));
                }
            }
            return tarefa;
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao criar tarefa: " + e.getMessage(), e);
        }
    }

    public Optional<Tarefa> buscarPorId(Long idTarefa) {
        String sql = """
            SELECT id, titulo, descricao, status, data_limite, processo_id, criador_id, responsavel_id
            FROM tarefas
            WHERE id = ?
            """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, idTarefa);

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapear(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao buscar tarefa por ID: " + e.getMessage(), e);
        }
    }

    public List<Tarefa> buscarPorEquipeAdvogado(Long idAdvogado) {
        String sql = """
            SELECT t.id, t.titulo, t.descricao, t.status, t.data_limite,
                   t.processo_id, t.criador_id, t.responsavel_id
            FROM tarefas t
            INNER JOIN processo_equipe pe ON pe.processo_id = t.processo_id
            WHERE pe.usuario_id = ?
            ORDER BY t.data_limite ASC, t.id ASC
            """;

        List<Tarefa> tarefas = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, idAdvogado);

            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    tarefas.add(mapear(rs));
                }
            }
            return tarefas;
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao buscar tarefas da equipe: " + e.getMessage(), e);
        }
    }

    public void atualizarStatus(Long idTarefa, StatusTarefa novoStatus) {
        String sql = "UPDATE tarefas SET status = ? WHERE id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, novoStatus.name());
            stmt.setLong(2, idTarefa);
            stmt.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao atualizar status da tarefa: " + e.getMessage(), e);
        }
    }

    public void atualizarDados(Long idTarefa, String novaDescricao, LocalDate novaDataLimite, Long novoProcessoId) {
        String sql = """
            UPDATE tarefas
            SET descricao = ?, data_limite = ?, processo_id = ?
            WHERE id = ?
            """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, novaDescricao);
            stmt.setString(2, novaDataLimite.toString());
            stmt.setLong(3, novoProcessoId);
            stmt.setLong(4, idTarefa);
            stmt.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao atualizar dados da tarefa: " + e.getMessage(), e);
        }
    }

    private Tarefa mapear(ResultSet rs) throws SQLException {
        return new Tarefa(
            rs.getLong("id"),
            rs.getString("titulo"),
            rs.getString("descricao"),
            StatusTarefa.valueOf(rs.getString("status")),
            LocalDate.parse(rs.getString("data_limite")),
            rs.getLong("processo_id"),
            rs.getLong("criador_id"),
            rs.getLong("responsavel_id")
        );
    }
}