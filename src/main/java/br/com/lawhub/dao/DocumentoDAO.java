package br.com.lawhub.dao;

import br.com.lawhub.config.DatabaseManager;
import br.com.lawhub.model.Documento;
import br.com.lawhub.model.enums.StatusDocumento;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class DocumentoDAO {
    private static final String SELECT_COMPLETO = """
            SELECT d.*,
                   p.numero_cnj AS proc_cnj,
                   p.titulo AS proc_titulo,
                   sol.nome AS solicitado_por_nome
            FROM documentos d
            JOIN processos p ON p.id = d.processo_id
            LEFT JOIN usuarios sol ON sol.id = d.solicitado_por_id
            """;

    private final DatabaseManager databaseManager;

    public DocumentoDAO(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    public List<Documento> buscarDocumentosPorCliente(Long idCliente) {
        if (idCliente == null) {
            return List.of();
        }
        String sql = SELECT_COMPLETO + """
                WHERE d.cliente_id = ?
                ORDER BY CASE d.status WHEN 'SOLICITADO' THEN 0 ELSE 1 END,
                         COALESCE(d.data_envio, '9999-12-31') DESC,
                         d.id DESC
                """;
        List<Documento> lista = new ArrayList<>();
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, idCliente);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    lista.add(mapearDocumento(rs));
                }
            }
            return lista;
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao buscar documentos do cliente: " + e.getMessage(), e);
        }
    }

    public Documento buscarPorId(Long idDocumento) {
        if (idDocumento == null) {
            return null;
        }
        String sql = SELECT_COMPLETO + " WHERE d.id = ?";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, idDocumento);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapearDocumento(rs);
                }
            }
            return null;
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao buscar documento por ID: " + e.getMessage(), e);
        }
    }

    public List<Documento> salvarDocumentosEnviados(Long idProcesso, Long idCliente,
                                                    Long idSolicitacaoOpcional,
                                                    List<Documento> documentosParaSalvar) {
        List<Long> idsSalvos = new ArrayList<>();
        try (Connection conn = databaseManager.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int indiceInicialInsercao = 0;
                if (idSolicitacaoOpcional != null && !documentosParaSalvar.isEmpty()) {
                    Documento primeiro = documentosParaSalvar.get(0);
                    String sqlUpdateSol = """
                            UPDATE documentos
                            SET nome_arquivo = ?, formato = 'PDF', tamanho_bytes = ?,
                                caminho_criptografado = ?, iv_base64 = ?, hash_sha256 = ?,
                                data_envio = ?, status = ?, motivo_reprovacao = NULL
                            WHERE id = ? AND processo_id = ? AND cliente_id = ? AND status = 'SOLICITADO'
                            """;
                    try (PreparedStatement upStmt = conn.prepareStatement(sqlUpdateSol)) {
                        upStmt.setString(1, primeiro.getNomeArquivo());
                        upStmt.setLong(2, primeiro.getTamanhoBytes());
                        upStmt.setString(3, primeiro.getCaminhoCriptografado());
                        upStmt.setString(4, primeiro.getIvBase64());
                        upStmt.setString(5, primeiro.getHashSha256());
                        upStmt.setString(6, primeiro.getDataEnvio().toString());
                        upStmt.setString(7, StatusDocumento.AGUARDANDO_APROVACAO.name());
                        upStmt.setLong(8, idSolicitacaoOpcional);
                        upStmt.setLong(9, idProcesso);
                        upStmt.setLong(10, idCliente);
                        int afetados = upStmt.executeUpdate();
                        if (afetados == 1) {
                            idsSalvos.add(idSolicitacaoOpcional);
                            indiceInicialInsercao = 1;
                        }
                    }
                }

                String sqlInsert = """
                        INSERT INTO documentos
                        (processo_id, cliente_id, solicitado_por_id, titulo_solicitacao,
                         nome_arquivo, formato, tamanho_bytes, caminho_criptografado,
                         iv_base64, hash_sha256, data_envio, status, motivo_reprovacao)
                        VALUES (?, ?, ?, ?, ?, 'PDF', ?, ?, ?, ?, ?, ?, ?)
                        """;
                try (PreparedStatement inStmt = conn.prepareStatement(sqlInsert, Statement.RETURN_GENERATED_KEYS)) {
                    for (int i = indiceInicialInsercao; i < documentosParaSalvar.size(); i++) {
                        Documento doc = documentosParaSalvar.get(i);
                        inStmt.setLong(1, idProcesso);
                        inStmt.setLong(2, idCliente);
                        if (doc.getSolicitadoPorId() != null) {
                            inStmt.setLong(3, doc.getSolicitadoPorId());
                        } else {
                            inStmt.setNull(3, Types.INTEGER);
                        }
                        inStmt.setString(4, doc.getTituloSolicitacao());
                        inStmt.setString(5, doc.getNomeArquivo());
                        inStmt.setLong(6, doc.getTamanhoBytes());
                        inStmt.setString(7, doc.getCaminhoCriptografado());
                        inStmt.setString(8, doc.getIvBase64());
                        inStmt.setString(9, doc.getHashSha256());
                        inStmt.setString(10, doc.getDataEnvio() != null ? doc.getDataEnvio().toString() : null);
                        inStmt.setString(11, doc.getStatus().name());
                        inStmt.setString(12, doc.getMotivoReprovacao());
                        inStmt.executeUpdate();
                        try (ResultSet keys = inStmt.getGeneratedKeys()) {
                            if (keys.next()) {
                                idsSalvos.add(keys.getLong(1));
                            }
                        }
                    }
                }
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao persistir documentos enviados: " + e.getMessage(), e);
        }

        List<Documento> resultado = new ArrayList<>();
        for (Long id : idsSalvos) {
            Documento carregado = buscarPorId(id);
            if (carregado != null) {
                resultado.add(carregado);
            }
        }
        return resultado;
    }

    public Documento salvarRegistroDemonstracao(Documento doc) {
        String sql = """
                INSERT INTO documentos
                (processo_id, cliente_id, solicitado_por_id, titulo_solicitacao,
                 nome_arquivo, formato, tamanho_bytes, caminho_criptografado,
                 iv_base64, hash_sha256, data_envio, status, motivo_reprovacao)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setLong(1, doc.getProcessoId());
            stmt.setLong(2, doc.getClienteId());
            if (doc.getSolicitadoPorId() != null) {
                stmt.setLong(3, doc.getSolicitadoPorId());
            } else {
                stmt.setNull(3, Types.INTEGER);
            }
            stmt.setString(4, doc.getTituloSolicitacao());
            stmt.setString(5, doc.getNomeArquivo());
            stmt.setString(6, doc.getFormato() != null ? doc.getFormato() : "PDF");
            stmt.setLong(7, doc.getTamanhoBytes());
            stmt.setString(8, doc.getCaminhoCriptografado());
            stmt.setString(9, doc.getIvBase64());
            stmt.setString(10, doc.getHashSha256());
            stmt.setString(11, doc.getDataEnvio() != null ? doc.getDataEnvio().toString() : null);
            stmt.setString(12, doc.getStatus().name());
            stmt.setString(13, doc.getMotivoReprovacao());
            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    doc.setIdDocumento(keys.getLong(1));
                }
            }
            return doc;
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao salvar documento inicial: " + e.getMessage(), e);
        }
    }

    private Documento mapearDocumento(ResultSet rs) throws SQLException {
        Documento d = new Documento();
        d.setIdDocumento(rs.getLong("id"));
        d.setProcessoId(rs.getLong("processo_id"));
        d.setProcessoNumeroCNJ(rs.getString("proc_cnj"));
        d.setProcessoTitulo(rs.getString("proc_titulo"));
        d.setClienteId(rs.getLong("cliente_id"));
        long solId = rs.getLong("solicitado_por_id");
        if (!rs.wasNull()) {
            d.setSolicitadoPorId(solId);
        }
        d.setSolicitadoPorNome(rs.getString("solicitado_por_nome"));
        d.setTituloSolicitacao(rs.getString("titulo_solicitacao"));
        d.setNomeArquivo(rs.getString("nome_arquivo"));
        d.setFormato(rs.getString("formato"));
        d.setTamanhoBytes(rs.getLong("tamanho_bytes"));
        d.setCaminhoCriptografado(rs.getString("caminho_criptografado"));
        d.setIvBase64(rs.getString("iv_base64"));
        d.setHashSha256(rs.getString("hash_sha256"));
        String envioStr = rs.getString("data_envio");
        if (envioStr != null && !envioStr.isBlank()) {
            d.setDataEnvio(LocalDateTime.parse(envioStr));
        }
        d.setStatus(StatusDocumento.valueOf(rs.getString("status")));
        d.setMotivoReprovacao(rs.getString("motivo_reprovacao"));
        return d;
    }
}
