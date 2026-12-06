package br.com.lawhub;

import br.com.lawhub.config.AppConfig;
import br.com.lawhub.config.GeradorPdfDemonstracao;
import br.com.lawhub.dto.ArquivoUploadDTO;
import br.com.lawhub.dto.ResultadoEnvioDocumentoDTO;
import br.com.lawhub.model.Documento;
import br.com.lawhub.model.Processo;
import br.com.lawhub.model.Usuario;
import br.com.lawhub.model.enums.ModoDataJud;
import br.com.lawhub.model.enums.StatusDocumento;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class C02DocumentosTest {

    @TempDir
    Path tempDir;

    private LawhubApp app;

    @BeforeEach
    void setUp() {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        AppConfig config = new AppConfig(
                tempDir.resolve("test-c02.db"),
                tempDir.resolve("storage-c02"),
                key,
                ModoDataJud.SIMULADO
        );
        app = new LawhubApp(config, true);
    }

    @AfterEach
    void tearDown() {
        if (app != null) {
            app.stop();
        }
    }

    @Test
    @DisplayName("C.02 - Deve aceitar PDF válido, criptografar com AES-256-GCM, definir status Aguardando aprovação e notificar advogado")
    void deveEnviarPdfValidoCriptografarENotificar() throws Exception {
        Usuario carlos = app.getUsuarioDAO().buscarPorEmailOuUsername("carlos.mendes");
        Usuario mariana = app.getUsuarioDAO().buscarPorEmailOuUsername("mariana.almeida");
        Processo procAtivo = app.getDocumentoController().listarProcessosAtivosCliente(carlos.getId()).get(0);

        int notifsAntesAdv = app.getNotificacaoService().contarNaoLidas(mariana.getId());

        byte[] pdfOriginal = GeradorPdfDemonstracao.gerarPdfValido(
                "COMPROVANTE TESTE AUTOMATIZADO",
                "Cliente: Carlos Mendes",
                "Conteudo confidencial que deve permanecer criptografado em disco.",
                "Linha 2"
        );

        ResultadoEnvioDocumentoDTO res = app.getDocumentoController().processarEnvio(
                carlos.getId(),
                procAtivo.getId(),
                null,
                List.of(new ArquivoUploadDTO("comprovante-valido.pdf", "application/pdf", pdfOriginal))
        );

        assertTrue(res.isSucesso());
        assertEquals("Envio concluído", res.getMensagem());
        assertEquals(1, res.getDocumentosSalvos().size());

        Documento salvo = res.getDocumentosSalvos().get(0);
        assertEquals(StatusDocumento.AGUARDANDO_APROVACAO, salvo.getStatus());
        assertNotNull(salvo.getCaminhoCriptografado());
        assertNotNull(salvo.getIvBase64());
        assertNotNull(salvo.getHashSha256());

        // Verifica que os bytes em repouso no disco estão criptografados (não iniciam com %PDF-)
        Path caminhoNoDisco = app.getAppConfig().getStorageDir().resolve(salvo.getCaminhoCriptografado());
        assertTrue(Files.exists(caminhoNoDisco));
        byte[] bytesEmDisco = Files.readAllBytes(caminhoNoDisco);
        String inicioEmDisco = new String(bytesEmDisco, 0, 5, StandardCharsets.US_ASCII);
        assertNotEquals("%PDF-", inicioEmDisco);

        // Verifica descriptografia autorizada pelo próprio cliente e pela advogada responsável
        byte[] recuperadoCliente = app.getDocumentoController()
                .descriptografarConteudoAutorizado(salvo.getIdDocumento(), carlos.getId());
        assertArrayEquals(pdfOriginal, recuperadoCliente);

        byte[] recuperadoAdvogada = app.getDocumentoController()
                .descriptografarConteudoAutorizado(salvo.getIdDocumento(), mariana.getId());
        assertArrayEquals(pdfOriginal, recuperadoAdvogada);

        // Verifica geração de notificação para a advogada responsável
        int notifsDepoisAdv = app.getNotificacaoService().contarNaoLidas(mariana.getId());
        assertTrue(notifsDepoisAdv > notifsAntesAdv);

        // Verifica bloqueio de download por terceiro não autorizado (outro cliente)
        Usuario outroCliente = app.getUsuarioDAO().buscarPorEmailOuUsername("horizonte.ltda");
        assertThrows(SecurityException.class, () ->
                app.getDocumentoController().descriptografarConteudoAutorizado(salvo.getIdDocumento(), outroCliente.getId()));
    }

    @Test
    @DisplayName("C.02 - Deve rejeitar arquivo em formato diferente de PDF mesmo quando extensão for .pdf")
    void deveRejeitarFormatoInvalidoMesmoComExtensaoPdf() {
        Usuario carlos = app.getUsuarioDAO().buscarPorEmailOuUsername("carlos.mendes");
        Processo procAtivo = app.getDocumentoController().listarProcessosAtivosCliente(carlos.getId()).get(0);

        byte[] textoDisfarcado = "Conteudo texto simples sem assinatura binaria PDF".getBytes(StandardCharsets.UTF_8);
        ResultadoEnvioDocumentoDTO res = app.getDocumentoController().processarEnvio(
                carlos.getId(),
                procAtivo.getId(),
                null,
                List.of(new ArquivoUploadDTO("falso-arquivo.pdf", "application/pdf", textoDisfarcado))
        );

        assertFalse(res.isSucesso());
        assertEquals(ResultadoEnvioDocumentoDTO.CODIGO_FORMATO_INVALIDO, res.getCodigoResultado());
        assertEquals("Formato inválido: apenas arquivos PDF são suportados.", res.getMensagem());
    }

    @Test
    @DisplayName("C.02 - Deve rejeitar arquivo PDF corrompido via validação estrutural PDFBox")
    void deveRejeitarPdfCorrompido() {
        Usuario carlos = app.getUsuarioDAO().buscarPorEmailOuUsername("carlos.mendes");
        Processo procAtivo = app.getDocumentoController().listarProcessosAtivosCliente(carlos.getId()).get(0);

        byte[] corrompido = GeradorPdfDemonstracao.gerarPdfCorrompido();
        ResultadoEnvioDocumentoDTO res = app.getDocumentoController().processarEnvio(
                carlos.getId(),
                procAtivo.getId(),
                null,
                List.of(new ArquivoUploadDTO("truncado.pdf", "application/pdf", corrompido))
        );

        assertFalse(res.isSucesso());
        assertEquals(ResultadoEnvioDocumentoDTO.CODIGO_PDF_CORROMPIDO, res.getCodigoResultado());
        assertEquals("Arquivo PDF corrompido. Selecione um arquivo íntegro.", res.getMensagem());
    }

    @Test
    @DisplayName("C.02 - Deve impedir envio de documentos para processos de outros clientes ou processos arquivados")
    void deveBloquearEnvioParaProcessoDeTerceiroOuArquivado() {
        Usuario carlos = app.getUsuarioDAO().buscarPorEmailOuUsername("carlos.mendes");
        Usuario horizonte = app.getUsuarioDAO().buscarPorEmailOuUsername("horizonte.ltda");

        Processo procOutroCliente = app.getDocumentoController().listarProcessosAtivosCliente(horizonte.getId()).get(0);
        byte[] pdfValido = GeradorPdfDemonstracao.gerarPdfValido("TITULO", "SUB", "L1", "L2");

        ResultadoEnvioDocumentoDTO resTerceiro = app.getDocumentoController().processarEnvio(
                carlos.getId(),
                procOutroCliente.getId(),
                null,
                List.of(new ArquivoUploadDTO("doc.pdf", "application/pdf", pdfValido))
        );
        assertFalse(resTerceiro.isSucesso());
        assertEquals(ResultadoEnvioDocumentoDTO.CODIGO_ACESSO_NEGADO, resTerceiro.getCodigoResultado());

        // Processo arquivado de Carlos (1001120-05.2023.8.26.0566) também não deve aceitar novos envios ativos
        Usuario mariana = app.getUsuarioDAO().buscarPorEmailOuUsername("mariana.almeida");
        Processo procArquivado = app.getProcessoController()
                .listarProcessosFiltrados(mariana.getId(), "ARQUIVADO", null).get(0);

        ResultadoEnvioDocumentoDTO resArquivado = app.getDocumentoController().processarEnvio(
                carlos.getId(),
                procArquivado.getId(),
                null,
                List.of(new ArquivoUploadDTO("doc.pdf", "application/pdf", pdfValido))
        );
        assertFalse(resArquivado.isSucesso());
        assertEquals(ResultadoEnvioDocumentoDTO.CODIGO_ACESSO_NEGADO, resArquivado.getCodigoResultado());
    }
}
