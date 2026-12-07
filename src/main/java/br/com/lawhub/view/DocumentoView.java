package br.com.lawhub.view;

import br.com.lawhub.controller.DocumentoController;
import br.com.lawhub.dto.ArquivoUploadDTO;
import br.com.lawhub.dto.ResultadoEnvioDocumentoDTO;
import br.com.lawhub.model.Documento;
import br.com.lawhub.model.Processo;
import br.com.lawhub.model.SessaoAcesso;
import br.com.lawhub.model.Usuario;
import br.com.lawhub.model.enums.StatusDocumento;
import br.com.lawhub.security.FiltroAutenticacao;
import br.com.lawhub.service.NotificacaoService;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.ForbiddenResponse;
import io.javalin.http.HttpStatus;
import io.javalin.http.NotFoundResponse;
import io.javalin.http.UploadedFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DocumentoView {
    private final DocumentoController documentoController;
    private final NotificacaoService notificacaoService;

    public DocumentoView(DocumentoController documentoController, NotificacaoService notificacaoService) {
        this.documentoController = documentoController;
        this.notificacaoService = notificacaoService;
    }

    public void registrarRotas(Javalin app) {
        app.get("/cliente/documentos", this::acessarAbaDocumentos);
        app.post("/cliente/documentos/enviar", this::enviarDocumentos);
        app.get("/cliente/documentos/{id}/download", this::baixarDocumentoCliente);
    }

    public void acessarAbaDocumentos(Context ctx) {
        Usuario cliente = FiltroAutenticacao.obterUsuario(ctx);
        SessaoAcesso sessao = FiltroAutenticacao.obterSessao(ctx);
        String msgSucesso = "1".equals(ctx.queryParam("enviado")) ? "Envio concluído" : null;
        renderizarPortalDocumentos(ctx, cliente, sessao, msgSucesso, null, null);
    }

    public void enviarDocumentos(Context ctx) {
        Usuario cliente = FiltroAutenticacao.obterUsuario(ctx);
        SessaoAcesso sessao = FiltroAutenticacao.obterSessao(ctx);

        Long idProcesso = lerLongOpcional(ctx.formParam("idProcesso"));
        Long idSolicitacao = lerLongOpcional(ctx.formParam("idSolicitacao"));

        List<UploadedFile> arquivosRecebidos = ctx.uploadedFiles("arquivos");
        List<ArquivoUploadDTO> dtos = new ArrayList<>();
        try {
            for (UploadedFile uf : arquivosRecebidos) {
                if (uf.filename() != null && !uf.filename().isBlank()) {
                    byte[] bytes = uf.content().readAllBytes();
                    dtos.add(new ArquivoUploadDTO(uf.filename(), uf.contentType(), bytes));
                }
            }
        } catch (IOException e) {
            ctx.status(HttpStatus.BAD_REQUEST);
            renderizarPortalDocumentos(ctx, cliente, sessao, null,
                    "Erro na leitura do arquivo enviado. Tente novamente.", idProcesso);
            return;
        }

        ResultadoEnvioDocumentoDTO resultado = documentoController.processarEnvio(
                cliente.getId(), idProcesso, idSolicitacao, dtos);

        if (resultado.isSucesso()) {
            ctx.redirect("/cliente/documentos?enviado=1", HttpStatus.SEE_OTHER);
            return;
        }

        if (resultado.getCodigoResultado() == ResultadoEnvioDocumentoDTO.CODIGO_ACESSO_NEGADO) {
            ctx.status(HttpStatus.FORBIDDEN);
        } else {
            ctx.status(HttpStatus.BAD_REQUEST);
        }
        renderizarPortalDocumentos(ctx, cliente, sessao, null, resultado.getMensagem(), idProcesso);
    }

    public void baixarDocumentoCliente(Context ctx) {
        Usuario cliente = FiltroAutenticacao.obterUsuario(ctx);
        Long idDoc = lerLongOpcional(ctx.pathParam("id"));
        if (idDoc == null) {
            throw new NotFoundResponse("Documento não encontrado.");
        }
        try {
            Documento doc = documentoController.obterDocumentoAutorizadoParaDownload(idDoc, cliente.getId());
            byte[] pdfClaro = documentoController.descriptografarConteudoAutorizado(idDoc, cliente.getId());
            ctx.contentType("application/pdf");
            ctx.header("Content-Disposition", "inline; filename=\"" + doc.getNomeArquivo() + "\"");
            ctx.result(pdfClaro);
        } catch (SecurityException se) {
            throw new ForbiddenResponse(se.getMessage());
        } catch (IllegalArgumentException iae) {
            throw new NotFoundResponse(iae.getMessage());
        }
    }

    private void renderizarPortalDocumentos(Context ctx, Usuario cliente, SessaoAcesso sessao,
                                            String mensagemSucesso, String mensagemErro,
                                            Long processoPreSelecionado) {
        List<Processo> processosAtivos = documentoController.listarProcessosAtivosCliente(cliente.getId());
        List<Documento> todosDocumentos = documentoController.listarDocumentos(cliente.getId());

        List<Documento> solicitacoesPendentes = todosDocumentos.stream()
                .filter(d -> d.getStatus() == StatusDocumento.SOLICITADO)
                .toList();
        List<Documento> historicoEnviados = todosDocumentos.stream()
                .filter(d -> d.getStatus() != StatusDocumento.SOLICITADO)
                .toList();

        Map<String, Object> model = new HashMap<>();
        model.put("usuario", cliente);
        model.put("csrfToken", sessao.getCsrfToken());
        model.put("processosAtivos", processosAtivos);
        model.put("solicitacoesPendentes", solicitacoesPendentes);
        model.put("historicoDocumentos", historicoEnviados);
        model.put("totalAguardando", historicoEnviados.stream()
                .filter(d -> d.getStatus() == StatusDocumento.AGUARDANDO_APROVACAO).count());
        model.put("totalAprovados", historicoEnviados.stream()
                .filter(d -> d.getStatus() == StatusDocumento.APROVADO).count());
        model.put("totalReprovados", historicoEnviados.stream()
                .filter(d -> d.getStatus() == StatusDocumento.REPROVADO).count());
        model.put("processoPreSelecionado", processoPreSelecionado);
        model.put("mensagemSucesso", mensagemSucesso);
        model.put("mensagemErro", mensagemErro);
        model.put("avisoRestricaoFormato", "Atenção: somente arquivos no formato PDF íntegro (até 10 MB) são aceitos para envio.");
        model.put("notificacoes", notificacaoService.listarPorUsuario(cliente.getId(), 8));
        model.put("notificacoesNaoLidas", notificacaoService.contarNaoLidas(cliente.getId()));

        ctx.render("templates/documentos-cliente.html", model);
    }

    private Long lerLongOpcional(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(valor.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
