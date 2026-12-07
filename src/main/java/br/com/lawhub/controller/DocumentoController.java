package br.com.lawhub.controller;

import br.com.lawhub.dao.DocumentoDAO;
import br.com.lawhub.dao.ProcessoDAO;
import br.com.lawhub.dao.UsuarioDAO;
import br.com.lawhub.dto.ArquivoUploadDTO;
import br.com.lawhub.dto.ResultadoEnvioDocumentoDTO;
import br.com.lawhub.model.Documento;
import br.com.lawhub.model.Processo;
import br.com.lawhub.model.Usuario;
import br.com.lawhub.model.enums.StatusDocumento;
import br.com.lawhub.model.enums.TipoPerfil;
import br.com.lawhub.service.ArquivoService;
import br.com.lawhub.service.NotificacaoService;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class DocumentoController {
    private final DocumentoDAO documentoDAO;
    private final ProcessoDAO processoDAO;
    private final UsuarioDAO usuarioDAO;
    private final ArquivoService arquivoService;
    private final NotificacaoService notificacaoService;

    public DocumentoController(DocumentoDAO documentoDAO,
                               ProcessoDAO processoDAO,
                               UsuarioDAO usuarioDAO,
                               ArquivoService arquivoService,
                               NotificacaoService notificacaoService) {
        this.documentoDAO = documentoDAO;
        this.processoDAO = processoDAO;
        this.usuarioDAO = usuarioDAO;
        this.arquivoService = arquivoService;
        this.notificacaoService = notificacaoService;
    }

    public List<Documento> listarDocumentos(Long idCliente) {
        validarClienteAtivo(idCliente);
        return documentoDAO.buscarDocumentosPorCliente(idCliente);
    }

    public List<Processo> listarProcessosAtivosCliente(Long idCliente) {
        validarClienteAtivo(idCliente);
        return processoDAO.buscarAtivosPorCliente(idCliente);
    }

    public ResultadoEnvioDocumentoDTO processarEnvio(Long idCliente, Long idProcesso,
                                                     Long idSolicitacaoOpcional,
                                                     List<ArquivoUploadDTO> arquivos) {
        validarClienteAtivo(idCliente);
        if (idProcesso == null) {
            return ResultadoEnvioDocumentoDTO.erro(
                    ResultadoEnvioDocumentoDTO.CODIGO_DADOS_INVALIDOS,
                    "Selecione um processo ativo antes de enviar documentos."
            );
        }
        if (!processoDAO.possuiAcessoClienteAtivo(idProcesso, idCliente)) {
            return ResultadoEnvioDocumentoDTO.erro(
                    ResultadoEnvioDocumentoDTO.CODIGO_ACESSO_NEGADO,
                    "Acesso negado: você não possui vínculo ativo com o processo selecionado."
            );
        }
        if (arquivos == null || arquivos.isEmpty()) {
            return ResultadoEnvioDocumentoDTO.erro(
                    ResultadoEnvioDocumentoDTO.CODIGO_DADOS_INVALIDOS,
                    "Selecione ao menos um arquivo PDF para envio."
            );
        }

        int statusValidacao = arquivoService.validarFormatoPDF(arquivos);
        if (statusValidacao == ResultadoEnvioDocumentoDTO.CODIGO_FORMATO_INVALIDO) {
            return ResultadoEnvioDocumentoDTO.erro(
                    statusValidacao,
                    "Formato inválido: apenas arquivos PDF são suportados."
            );
        }
        if (statusValidacao == ResultadoEnvioDocumentoDTO.CODIGO_PDF_CORROMPIDO) {
            return ResultadoEnvioDocumentoDTO.erro(
                    statusValidacao,
                    "Arquivo PDF corrompido. Selecione um arquivo íntegro."
            );
        }
        if (statusValidacao == ResultadoEnvioDocumentoDTO.CODIGO_TAMANHO_EXCEDIDO) {
            return ResultadoEnvioDocumentoDTO.erro(
                    statusValidacao,
                    "O arquivo excede o tamanho máximo permitido de 10 MB."
            );
        }

        List<String> arquivosNoDisco = new ArrayList<>();
        List<Documento> entidadesParaSalvar = new ArrayList<>();
        LocalDateTime agora = LocalDateTime.now();

        try {
            for (ArquivoUploadDTO upload : arquivos) {
                ArquivoService.ArquivoCriptografado cripto = arquivoService.criptografarArquivo(upload);
                arquivosNoDisco.add(cripto.nomeArquivoCriptografado());

                Documento doc = new Documento();
                doc.setProcessoId(idProcesso);
                doc.setClienteId(idCliente);
                doc.setNomeArquivo(cripto.nomeOriginalSanitizado());
                doc.setFormato("PDF");
                doc.setTamanhoBytes(cripto.tamanhoOriginalBytes());
                doc.setCaminhoCriptografado(cripto.nomeArquivoCriptografado());
                doc.setIvBase64(cripto.ivBase64());
                doc.setHashSha256(cripto.hashSha256());
                doc.setDataEnvio(agora);
                doc.setStatus(StatusDocumento.AGUARDANDO_APROVACAO);
                entidadesParaSalvar.add(doc);
            }

            List<Documento> salvos = documentoDAO.salvarDocumentosEnviados(
                    idProcesso, idCliente, idSolicitacaoOpcional, entidadesParaSalvar);
            notificacaoService.notificarNovoDocumento(idProcesso, salvos);
            return ResultadoEnvioDocumentoDTO.ok(salvos);
        } catch (RuntimeException e) {
            arquivoService.descartarArquivosCriptografados(arquivosNoDisco);
            throw e;
        }
    }

    public Documento obterDocumentoAutorizadoParaDownload(Long idDocumento, Long idUsuarioSolicitante) {
        Usuario solicitante = usuarioDAO.buscarPorId(idUsuarioSolicitante);
        if (solicitante == null || !solicitante.isAtivo()) {
            throw new SecurityException("Usuário não autenticado ou inativo.");
        }
        Documento doc = documentoDAO.buscarPorId(idDocumento);
        if (doc == null || doc.getStatus() == StatusDocumento.SOLICITADO || doc.getCaminhoCriptografado() == null) {
            throw new IllegalArgumentException("Documento indisponível para download.");
        }

        boolean autorizado = false;
        if (solicitante.getTipoPerfil() == TipoPerfil.CLIENTE) {
            autorizado = idUsuarioSolicitante.equals(doc.getClienteId());
        } else if (solicitante.getTipoPerfil() == TipoPerfil.ADVOGADO) {
            autorizado = processoDAO.possuiAcessoAdvogado(doc.getProcessoId(), idUsuarioSolicitante);
        }
        if (!autorizado) {
            throw new SecurityException("Acesso negado ao arquivo solicitado.");
        }
        return doc;
    }

    public byte[] descriptografarConteudoAutorizado(Long idDocumento, Long idUsuarioSolicitante) {
        Documento doc = obterDocumentoAutorizadoParaDownload(idDocumento, idUsuarioSolicitante);
        return arquivoService.descriptografarArquivo(doc);
    }

    private void validarClienteAtivo(Long idCliente) {
        Usuario u = usuarioDAO.buscarPorId(idCliente);
        if (u == null || !u.isAtivo() || u.getTipoPerfil() != TipoPerfil.CLIENTE) {
            throw new SecurityException("Operação permitida exclusivamente para clientes autenticados.");
        }
    }
}
