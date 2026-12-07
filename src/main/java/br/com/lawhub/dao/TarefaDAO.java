package br.com.lawhub.dao;

import br.com.lawhub.config.DatabaseManager;
import br.com.lawhub.model.Processo;
import br.com.lawhub.model.Tarefa;
import br.com.lawhub.model.Usuario;
import br.com.lawhub.model.enums.FaseProcesso;
import br.com.lawhub.model.enums.StatusConta;
import br.com.lawhub.model.enums.StatusTarefa;
import br.com.lawhub.model.enums.TipoPerfil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class TarefaDAO {
    private static final String SELECT_COMPLETO = """
            SELECT t.*,
                   p.numero_cnj AS proc_cnj,
                   p.titulo AS proc_titulo,
                   p.fase_atual AS proc_fase,
                   p.status_ativo AS proc_ativo,
                   c.nome AS criador_nome,
                   c.email AS criador_email,
                   c.username AS criador_username,
                   c.tipo_perfil AS criador_perfil,
                   c.status_conta AS criador_status,
                   r.nome AS resp_nome,
                   r.email AS resp_email,
                   r.username AS resp_username,
                   r.tipo_perfil AS resp_perfil,
                   r.status_conta AS resp_status
            FROM tarefas t
            JOIN processos p ON p.id = t.processo_id
            JOIN usuarios c ON c.id = t.criador_id
            JOIN usuarios r ON r.id = t.responsavel_id
            """;

    private final DatabaseManager databaseManager;

    public TarefaDAO(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    public Tarefa buscarPorId(Long idTarefa) {
        if (idTarefa == null) {
            return null;
        }
        String sql = SELECT_COMPLETO + " WHERE t.id = ?";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, idTarefa);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapearTarefa(rs);
                }
            }
            return null;
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao buscar tarefa por ID: " + e.getMessage(), e);
        }
    }

    /**
     * Lista todas as tarefas vinculadas aos processos da equipe jurídica do advogado.
     */
    public List<Tarefa> buscarPorEquipeAdvogado(Long idAdvogado) {
        if (idAdvogado == null) {
            return List.of();
        }
        String sql = SELECT_COMPLETO + """
                WHERE (p.advogado_responsavel_id = ?
                       OR EXISTS (
                           SELECT 1 FROM processo_usuarios pu
                           WHERE pu.processo_id = p.id
                             AND pu.usuario_id = ?
                             AND pu.papel_no_processo IN ('ADVOGADO_RESPONSAVEL', 'ADVOGADO_EQUIPE')
                       ))
                ORDER BY t.data_limite ASC, t.id ASC
                """;
        List<Tarefa> tarefas = new ArrayList<>();
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, idAdvogado);
            stmt.setLong(2, idAdvogado);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    tarefas.add(mapearTarefa(rs));
                }
            }
            return tarefas;
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao listar tarefas da equipe do advogado: " + e.getMessage(), e);
        }
    }

    /**
     * Lista apenas as tarefas atribuídas ao estagiário autenticado (E.01 RN-1).
     */
    public List<Tarefa> buscarPorResponsavel(Long idResponsavel) {
        if (idResponsavel == null) {
            return List.of();
        }
        String sql = SELECT_COMPLETO + """
                WHERE t.responsavel_id = ?
                ORDER BY t.data_limite ASC, t.id ASC
                """;
        List<Tarefa> tarefas = new ArrayList<>();
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, idResponsavel);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    tarefas.add(mapearTarefa(rs));
                }
            }
            return tarefas;
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao listar tarefas do responsável: " + e.getMessage(), e);
        }
    }

    public Tarefa salvar(Tarefa tarefa) {
        String sql = """
                INSERT INTO tarefas (titulo, descricao, processo_id, status, data_limite,
                                     criador_id, responsavel_id, criado_em, atualizado_em)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        LocalDateTime agora = LocalDateTime.now();
        LocalDateTime criadoEm = tarefa.getCriadoEm() != null ? tarefa.getCriadoEm() : agora;
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setString(1, tarefa.getTitulo());
            stmt.setString(2, tarefa.getDescricao());
            stmt.setLong(3, tarefa.getProcesso().getId());
            stmt.setString(4, tarefa.getStatus().name());
            stmt.setString(5, tarefa.getDataLimite().toString());
            stmt.setLong(6, tarefa.getCriador().getId());
            stmt.setLong(7, tarefa.getResponsavel().getId());
            stmt.setString(8, criadoEm.toString());
            stmt.setString(9, agora.toString());
            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    tarefa.setId(keys.getLong(1));
                }
            }
            tarefa.setCriadoEm(criadoEm);
            tarefa.setAtualizadoEm(agora);
            return buscarPorId(tarefa.getId());
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao criar tarefa: " + e.getMessage(), e);
        }
    }

    public Tarefa atualizar(Tarefa tarefa) {
        String sql = """
                UPDATE tarefas
                SET titulo = ?, descricao = ?, processo_id = ?, responsavel_id = ?,
                    data_limite = ?, status = ?, atualizado_em = ?
                WHERE id = ?
                """;
        LocalDateTime agora = LocalDateTime.now();
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, tarefa.getTitulo());
            stmt.setString(2, tarefa.getDescricao());
            stmt.setLong(3, tarefa.getProcesso().getId());
            stmt.setLong(4, tarefa.getResponsavel().getId());
            stmt.setString(5, tarefa.getDataLimite().toString());
            stmt.setString(6, tarefa.getStatus().name());
            stmt.setString(7, agora.toString());
            stmt.setLong(8, tarefa.getId());
            stmt.executeUpdate();
            return buscarPorId(tarefa.getId());
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao atualizar tarefa: " + e.getMessage(), e);
        }
    }

    public Tarefa atualizarStatus(Long idTarefa, StatusTarefa novoStatus) {
        String sql = "UPDATE tarefas SET status = ?, atualizado_em = ? WHERE id = ?";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, novoStatus.name());
            stmt.setString(2, LocalDateTime.now().toString());
            stmt.setLong(3, idTarefa);
            stmt.executeUpdate();
            return buscarPorId(idTarefa);
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao atualizar status da tarefa: " + e.getMessage(), e);
        }
    }

    private Tarefa mapearTarefa(ResultSet rs) throws SQLException {
        Tarefa t = new Tarefa();
        t.setId(rs.getLong("id"));
        t.setTitulo(rs.getString("titulo"));
        t.setDescricao(rs.getString("descricao"));
        t.setStatus(StatusTarefa.valueOf(rs.getString("status")));
        t.setDataLimite(LocalDate.parse(rs.getString("data_limite")));
        t.setCriadoEm(LocalDateTime.parse(rs.getString("criado_em")));
        t.setAtualizadoEm(LocalDateTime.parse(rs.getString("atualizado_em")));

        Processo p = new Processo();
        p.setId(rs.getLong("processo_id"));
        p.setNumeroCNJ(rs.getString("proc_cnj"));
        p.setTitulo(rs.getString("proc_titulo"));
        p.setFaseAtual(FaseProcesso.valueOf(rs.getString("proc_fase")));
        p.setStatusAtivo(rs.getInt("proc_ativo") == 1);
        t.setProcesso(p);

        Usuario criador = new Usuario();
        criador.setId(rs.getLong("criador_id"));
        criador.setNome(rs.getString("criador_nome"));
        criador.setEmail(rs.getString("criador_email"));
        criador.setUsername(rs.getString("criador_username"));
        criador.setTipoPerfil(TipoPerfil.valueOf(rs.getString("criador_perfil")));
        criador.setStatusConta(StatusConta.valueOf(rs.getString("criador_status")));
        t.setCriador(criador);

        Usuario resp = new Usuario();
        resp.setId(rs.getLong("responsavel_id"));
        resp.setNome(rs.getString("resp_nome"));
        resp.setEmail(rs.getString("resp_email"));
        resp.setUsername(rs.getString("resp_username"));
        resp.setTipoPerfil(TipoPerfil.valueOf(rs.getString("resp_perfil")));
        resp.setStatusConta(StatusConta.valueOf(rs.getString("resp_status")));
        t.setResponsavel(resp);

        return t;
    }
}