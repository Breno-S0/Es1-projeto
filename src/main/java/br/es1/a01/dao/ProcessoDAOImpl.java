package br.es1.a01.dao;

import br.es1.a01.model.FaseProcesso;
import br.es1.a01.model.Processo;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Implementação JDBC (SQLite) de {@link ProcessoDAO}.
 */
public class ProcessoDAOImpl implements ProcessoDAO {
    private final DatabaseConnection databaseConnection;

    public ProcessoDAOImpl(DatabaseConnection databaseConnection) {
        this.databaseConnection = databaseConnection;
    }

    @Override
    public List<Processo> buscarPorAdvogado(Long idAdvogado) {
        String sql = """
                SELECT p.id, p.numero_cnj, p.titulo, p.fase_atual, p.status_ativo,
                       p.data_abertura, p.ultima_atualizacao_datajud
                FROM processos p
                INNER JOIN processo_advogados pa ON pa.processo_id = p.id
                WHERE pa.usuario_id = ?
                  AND p.status_ativo = 1
                  AND p.fase_atual <> 'ARQUIVADO'
                ORDER BY p.id ASC
                """;
        List<Processo> processos = new ArrayList<>();
        try (Connection conn = databaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, idAdvogado);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    processos.add(mapRow(rs));
                }
            }
            return processos;
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao buscar processos do advogado id=" + idAdvogado, e);
        }
    }

    @Override
    public Optional<Processo> buscarPorId(Long idProcesso) {
        String sql = """
                SELECT id, numero_cnj, titulo, fase_atual, status_ativo,
                       data_abertura, ultima_atualizacao_datajud
                FROM processos
                WHERE id = ?
                """;
        try (Connection conn = databaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, idProcesso);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
            return Optional.empty();
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao buscar processo por id=" + idProcesso, e);
        }
    }

    @Override
    public void atualizarFaseEDataSincronizacao(
            Long idProcesso,
            FaseProcesso novaFase,
            LocalDateTime dataSincronizacao
    ) {
        String sql = """
                UPDATE processos
                SET fase_atual = ?,
                    ultima_atualizacao_datajud = ?
                WHERE id = ?
                """;
        try (Connection conn = databaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, novaFase.name());
            ps.setString(2, dataSincronizacao != null ? dataSincronizacao.toString() : null);
            ps.setLong(3, idProcesso);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao atualizar fase e data de sincronização do processo id=" + idProcesso, e);
        }
    }

    @Override
    public Long inserir(Processo processo) {
        String sql = """
                INSERT INTO processos (numero_cnj, titulo, fase_atual, status_ativo, data_abertura, ultima_atualizacao_datajud)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        try (Connection conn = databaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, processo.getNumeroCNJ());
            ps.setString(2, processo.getTitulo());
            ps.setString(3, processo.getFaseAtual().name());
            ps.setInt(4, processo.isStatusAtivo() ? 1 : 0);
            ps.setString(5, processo.getDataAbertura().toString());
            ps.setString(6, processo.getUltimaAtualizacaoDataJud() != null
                    ? processo.getUltimaAtualizacaoDataJud().toString()
                    : null);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    long id = keys.getLong(1);
                    processo.setId(id);
                    return id;
                }
            }
            throw new IllegalStateException("Falha ao obter ID gerado ao inserir processo.");
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao inserir processo CNJ=" + processo.getNumeroCNJ(), e);
        }
    }

    @Override
    public void vincularAdvogado(Long idProcesso, Long idAdvogado) {
        String sql = "INSERT OR IGNORE INTO processo_advogados (processo_id, usuario_id) VALUES (?, ?)";
        try (Connection conn = databaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, idProcesso);
            ps.setLong(2, idAdvogado);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Erro ao vincular advogado " + idAdvogado + " ao processo " + idProcesso, e);
        }
    }

    private Processo mapRow(ResultSet rs) throws SQLException {
        String ultimaAtualizacaoStr = rs.getString("ultima_atualizacao_datajud");
        LocalDateTime ultimaAtualizacao = (ultimaAtualizacaoStr != null && !ultimaAtualizacaoStr.isBlank())
                ? LocalDateTime.parse(ultimaAtualizacaoStr)
                : null;

        return new Processo(
                rs.getLong("id"),
                rs.getString("numero_cnj"),
                rs.getString("titulo"),
                FaseProcesso.valueOf(rs.getString("fase_atual")),
                rs.getInt("status_ativo") == 1,
                LocalDate.parse(rs.getString("data_abertura")),
                ultimaAtualizacao
        );
    }
}
