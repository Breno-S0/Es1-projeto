package br.com.lawhub.dao;

import br.com.lawhub.config.DatabaseManager;
import br.com.lawhub.model.Processo;
import br.com.lawhub.model.Usuario;
import br.com.lawhub.model.enums.FaseProcesso;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class ProcessoDAO {
    private static final String SELECT_BASE = """
            SELECT p.*,
                   cli.nome AS cliente_nome,
                   adv.nome AS advogado_responsavel_nome
            FROM processos p
            LEFT JOIN usuarios cli ON cli.id = p.cliente_id
            LEFT JOIN usuarios adv ON adv.id = p.advogado_responsavel_id
            """;

    private final DatabaseManager databaseManager;

    public ProcessoDAO(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    public Processo buscarPorId(Long idProcesso) {
        if (idProcesso == null) {
            return null;
        }
        String sql = SELECT_BASE + " WHERE p.id = ?";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, idProcesso);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapearProcesso(rs);
                }
            }
            return null;
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao buscar processo por ID: " + e.getMessage(), e);
        }
    }

    /**
     * Busca os processos em andamento vinculados ao advogado (responsável ou membro da equipe jurídica).
     */
    public List<Processo> buscarPorAdvogado(Long idAdvogado) {
        String sql = SELECT_BASE + """
                WHERE (p.advogado_responsavel_id = ?
                       OR EXISTS (
                           SELECT 1 FROM processo_usuarios pu
                           WHERE pu.processo_id = p.id
                             AND pu.usuario_id = ?
                             AND pu.papel_no_processo IN ('ADVOGADO_RESPONSAVEL', 'ADVOGADO_EQUIPE')
                       ))
                  AND p.status_ativo = 1
                  AND p.fase_atual <> 'ARQUIVADO'
                ORDER BY p.data_abertura DESC, p.id ASC
                """;
        return consultarPorUsuario(sql, idAdvogado);
    }

    /**
     * Busca todos os processos vinculados ao advogado, incluindo arquivados (para filtro opcional de fase).
     */
    public List<Processo> buscarTodosPorAdvogadoIncluindoArquivados(Long idAdvogado) {
        String sql = SELECT_BASE + """
                WHERE (p.advogado_responsavel_id = ?
                       OR EXISTS (
                           SELECT 1 FROM processo_usuarios pu
                           WHERE pu.processo_id = p.id
                             AND pu.usuario_id = ?
                             AND pu.papel_no_processo IN ('ADVOGADO_RESPONSAVEL', 'ADVOGADO_EQUIPE')
                       ))
                ORDER BY p.status_ativo DESC, p.data_abertura DESC, p.id ASC
                """;
        return consultarPorUsuario(sql, idAdvogado);
    }

    public List<Processo> buscarAtivosPorCliente(Long idCliente) {
        String sql = SELECT_BASE + """
                WHERE (p.cliente_id = ?
                       OR EXISTS (
                           SELECT 1 FROM processo_usuarios pu
                           WHERE pu.processo_id = p.id
                             AND pu.usuario_id = ?
                             AND pu.papel_no_processo = 'CLIENTE_PARTE'
                       ))
                  AND p.status_ativo = 1
                  AND p.fase_atual <> 'ARQUIVADO'
                ORDER BY p.data_abertura DESC, p.id ASC
                """;
        return consultarPorUsuario(sql, idCliente);
    }

    public List<Processo> listarTodosEmAndamento() {
        String sql = SELECT_BASE + """
                WHERE p.status_ativo = 1 AND p.fase_atual <> 'ARQUIVADO'
                ORDER BY p.data_abertura DESC
                """;
        List<Processo> lista = new ArrayList<>();
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                lista.add(mapearProcesso(rs));
            }
            return lista;
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao listar processos em andamento: " + e.getMessage(), e);
        }
    }

    public boolean possuiAcessoAdvogado(Long idProcesso, Long idAdvogado) {
        if (idProcesso == null || idAdvogado == null) {
            return false;
        }
        String sql = """
                SELECT 1 FROM processos p
                WHERE p.id = ?
                  AND (p.advogado_responsavel_id = ?
                       OR EXISTS (
                           SELECT 1 FROM processo_usuarios pu
                           WHERE pu.processo_id = p.id
                             AND pu.usuario_id = ?
                             AND pu.papel_no_processo IN ('ADVOGADO_RESPONSAVEL', 'ADVOGADO_EQUIPE')
                       ))
                """;
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, idProcesso);
            stmt.setLong(2, idAdvogado);
            stmt.setLong(3, idAdvogado);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao validar acesso do advogado ao processo: " + e.getMessage(), e);
        }
    }

    public boolean possuiAcessoEquipeJuridica(Long idProcesso, Long idUsuario) {
        if (idProcesso == null || idUsuario == null) {
            return false;
        }
        String sql = """
                SELECT 1 FROM processos p
                WHERE p.id = ?
                  AND (p.advogado_responsavel_id = ?
                       OR EXISTS (
                           SELECT 1 FROM processo_usuarios pu
                           JOIN usuarios u ON u.id = pu.usuario_id
                           WHERE pu.processo_id = p.id
                             AND pu.usuario_id = ?
                             AND u.status_conta = 'ATIVO'
                             AND u.tipo_perfil IN ('ADVOGADO', 'ESTAGIARIO')
                             AND pu.papel_no_processo IN ('ADVOGADO_RESPONSAVEL', 'ADVOGADO_EQUIPE', 'ESTAGIARIO_EQUIPE')
                       ))
                """;
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, idProcesso);
            stmt.setLong(2, idUsuario);
            stmt.setLong(3, idUsuario);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao validar acesso da equipe jurídica ao processo: " + e.getMessage(), e);
        }
    }

    public boolean possuiAcessoClienteAtivo(Long idProcesso, Long idCliente) {
        if (idProcesso == null || idCliente == null) {
            return false;
        }
        String sql = """
                SELECT 1 FROM processos p
                WHERE p.id = ?
                  AND p.status_ativo = 1
                  AND p.fase_atual <> 'ARQUIVADO'
                  AND (p.cliente_id = ?
                       OR EXISTS (
                           SELECT 1 FROM processo_usuarios pu
                           WHERE pu.processo_id = p.id
                             AND pu.usuario_id = ?
                             AND pu.papel_no_processo = 'CLIENTE_PARTE'
                       ))
                """;
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, idProcesso);
            stmt.setLong(2, idCliente);
            stmt.setLong(3, idCliente);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao validar vínculo do cliente com processo ativo: " + e.getMessage(), e);
        }
    }

    /**
     * Retorna os membros ativos da equipe jurídica (Advogados e Estagiários) autorizados em um processo.
     */
    public List<Usuario> obterMembrosEquipe(Long idProcesso) {
        if (idProcesso == null) {
            return List.of();
        }
        String sql = """
                SELECT DISTINCT u.*
                FROM usuarios u
                WHERE u.status_conta = 'ATIVO'
                  AND u.tipo_perfil IN ('ADVOGADO', 'ESTAGIARIO')
                  AND (
                      EXISTS (
                          SELECT 1 FROM processos p
                          WHERE p.id = ? AND p.advogado_responsavel_id = u.id
                      )
                      OR EXISTS (
                          SELECT 1 FROM processo_usuarios pu
                          WHERE pu.processo_id = ?
                            AND pu.usuario_id = u.id
                            AND pu.papel_no_processo IN ('ADVOGADO_RESPONSAVEL', 'ADVOGADO_EQUIPE', 'ESTAGIARIO_EQUIPE')
                      )
                  )
                ORDER BY CASE u.tipo_perfil WHEN 'ADVOGADO' THEN 1 ELSE 2 END, u.nome ASC
                """;
        List<Usuario> membros = new ArrayList<>();
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, idProcesso);
            stmt.setLong(2, idProcesso);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    membros.add(UsuarioDAO.mapearUsuario(rs));
                }
            }
            return membros;
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao obter membros da equipe do processo: " + e.getMessage(), e);
        }
    }

    public void atualizarFaseESincronizacao(Processo processo) {
        String sql = """
                UPDATE processos
                SET fase_atual = ?, status_ativo = ?, ultima_atualizacao_datajud = ?
                WHERE id = ?
                """;
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, processo.getFaseAtual().name());
            stmt.setInt(2, processo.isStatusAtivo() ? 1 : 0);
            stmt.setString(3, processo.getUltimaAtualizacaoDataJud() != null
                    ? processo.getUltimaAtualizacaoDataJud().toString() : null);
            stmt.setLong(4, processo.getId());
            stmt.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao atualizar fase e sincronização do processo: " + e.getMessage(), e);
        }
    }

    public Processo salvar(Processo processo) {
        String sql = """
                INSERT INTO processos (numero_cnj, titulo, descricao, tribunal, classe_processual,
                                       fase_atual, status_ativo, data_abertura, ultima_atualizacao_datajud,
                                       cliente_id, advogado_responsavel_id)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setString(1, processo.getNumeroCNJ());
            stmt.setString(2, processo.getTitulo());
            stmt.setString(3, processo.getDescricao());
            stmt.setString(4, processo.getTribunal() != null ? processo.getTribunal() : "TJSP");
            stmt.setString(5, processo.getClasseProcessual());
            stmt.setString(6, processo.getFaseAtual().name());
            stmt.setInt(7, processo.isStatusAtivo() ? 1 : 0);
            stmt.setString(8, processo.getDataAbertura().toString());
            stmt.setString(9, processo.getUltimaAtualizacaoDataJud() != null
                    ? processo.getUltimaAtualizacaoDataJud().toString() : null);
            if (processo.getClienteId() != null) {
                stmt.setLong(10, processo.getClienteId());
            } else {
                stmt.setNull(10, Types.INTEGER);
            }
            if (processo.getAdvogadoResponsavelId() != null) {
                stmt.setLong(11, processo.getAdvogadoResponsavelId());
            } else {
                stmt.setNull(11, Types.INTEGER);
            }
            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    processo.setId(keys.getLong(1));
                }
            }
            return processo;
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao salvar processo: " + e.getMessage(), e);
        }
    }

    public void vincularUsuarioProcesso(Long idProcesso, Long idUsuario, String papelNoProcesso) {
        String sql = """
                INSERT OR REPLACE INTO processo_usuarios (processo_id, usuario_id, papel_no_processo)
                VALUES (?, ?, ?)
                """;
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, idProcesso);
            stmt.setLong(2, idUsuario);
            stmt.setString(3, papelNoProcesso);
            stmt.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao vincular usuário ao processo: " + e.getMessage(), e);
        }
    }

    private List<Processo> consultarPorUsuario(String sql, Long idUsuario) {
        if (idUsuario == null) {
            return List.of();
        }
        List<Processo> lista = new ArrayList<>();
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, idUsuario);
            stmt.setLong(2, idUsuario);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    lista.add(mapearProcesso(rs));
                }
            }
            return lista;
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao consultar processos do usuário: " + e.getMessage(), e);
        }
    }

    public static Processo mapearProcesso(ResultSet rs) throws SQLException {
        Processo p = new Processo();
        p.setId(rs.getLong("id"));
        p.setNumeroCNJ(rs.getString("numero_cnj"));
        p.setTitulo(rs.getString("titulo"));
        p.setDescricao(rs.getString("descricao"));
        p.setTribunal(rs.getString("tribunal"));
        p.setClasseProcessual(rs.getString("classe_processual"));
        p.setFaseAtual(FaseProcesso.valueOf(rs.getString("fase_atual")));
        p.setStatusAtivo(rs.getInt("status_ativo") == 1);
        String aberturaStr = rs.getString("data_abertura");
        if (aberturaStr != null && !aberturaStr.isBlank()) {
            p.setDataAbertura(LocalDate.parse(aberturaStr));
        }
        String syncStr = rs.getString("ultima_atualizacao_datajud");
        if (syncStr != null && !syncStr.isBlank()) {
            p.setUltimaAtualizacaoDataJud(LocalDateTime.parse(syncStr));
        }
        long cliId = rs.getLong("cliente_id");
        if (!rs.wasNull()) {
            p.setClienteId(cliId);
        }
        long advId = rs.getLong("advogado_responsavel_id");
        if (!rs.wasNull()) {
            p.setAdvogadoResponsavelId(advId);
        }
        try {
            p.setClienteNome(rs.getString("cliente_nome"));
            p.setAdvogadoResponsavelNome(rs.getString("advogado_responsavel_nome"));
        } catch (SQLException ignored) {
            // Colunas de join opcionais
        }
        return p;
    }
}
