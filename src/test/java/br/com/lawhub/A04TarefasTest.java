package br.com.lawhub;

import br.com.lawhub.config.AppConfig;
import br.com.lawhub.config.GeradorPdfDemonstracao;
import br.com.lawhub.dto.ArquivoUploadDTO;
import br.com.lawhub.dto.ResultadoLoginDTO;
import br.com.lawhub.model.Processo;
import br.com.lawhub.model.Tarefa;
import br.com.lawhub.model.Usuario;
import br.com.lawhub.model.enums.ModoDataJud;
import br.com.lawhub.model.enums.StatusTarefa;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class A04TarefasTest {

    @TempDir
    Path tempDir;

    private AppConfig criarConfigCompartilhada(byte[] key) {
        return new AppConfig(
                tempDir.resolve("test-a04.db"),
                tempDir.resolve("storage-a04"),
                key,
                ModoDataJud.SIMULADO
        );
    }

    @Test
    @DisplayName("A.04 - Deve criar, editar, mudar status e restringir campos obrigatórios e responsáveis não autorizados")
    void deveGerenciarCicloCompletoDeTarefasERestricoes() {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        LawhubApp app = new LawhubApp(criarConfigCompartilhada(key), true);
        try {
            Usuario mariana = app.getUsuarioDAO().buscarPorEmailOuUsername("mariana.almeida");
            Usuario lucas = app.getUsuarioDAO().buscarPorEmailOuUsername("lucas.ferreira");
            Usuario beatriz = app.getUsuarioDAO().buscarPorEmailOuUsername("beatriz.santos");
            Usuario clienteCarlos = app.getUsuarioDAO().buscarPorEmailOuUsername("carlos.mendes");

            Processo procP1 = app.getProcessoController().listarProcessosAdvogado(mariana.getId()).stream()
                    .filter(p -> p.getNumeroCNJ().startsWith("1004521"))
                    .findFirst().orElseThrow();

            // 1. Criação válida inicia sempre como ATRIBUIDA
            Tarefa criada = app.getTarefaController().criarTarefa(
                    "Redigir quesitos suplementares",
                    "Elaborar quesitos técnicos sobre infiltração no pavimento superior.",
                    LocalDate.now().plusDays(5),
                    procP1.getId(),
                    mariana.getId(),
                    lucas.getId()
            );
            assertNotNull(criada.getId());
            assertEquals(StatusTarefa.ATRIBUIDA, criada.getStatus());

            // 2. Validação de campos obrigatórios
            assertThrows(IllegalArgumentException.class, () ->
                    app.getTarefaController().criarTarefa(" ", "Desc", LocalDate.now(), procP1.getId(), mariana.getId(), lucas.getId()));
            assertThrows(IllegalArgumentException.class, () ->
                    app.getTarefaController().criarTarefa("Título", "", LocalDate.now(), procP1.getId(), mariana.getId(), lucas.getId()));
            assertThrows(IllegalArgumentException.class, () ->
                    app.getTarefaController().criarTarefa("Título", "Desc", null, procP1.getId(), mariana.getId(), lucas.getId()));

            // 3. Proibição de atribuir tarefa a Cliente ou a Estagiário sem vínculo com o processo P1
            assertThrows(SecurityException.class, () ->
                    app.getTarefaController().criarTarefa("Tarefa ilegal", "Desc", LocalDate.now().plusDays(2),
                            procP1.getId(), mariana.getId(), clienteCarlos.getId()));
            assertThrows(SecurityException.class, () ->
                    app.getTarefaController().criarTarefa("Estagiária de outra equipe", "Desc", LocalDate.now().plusDays(2),
                            procP1.getId(), mariana.getId(), beatriz.getId()));

            // 4. Estagiário responsável consegue alterar status, mas estagiária de outra equipe não
            Tarefa emAndamento = app.getTarefaController()
                    .alterarStatusTarefa(criada.getId(), StatusTarefa.EM_ANDAMENTO, lucas.getId());
            assertEquals(StatusTarefa.EM_ANDAMENTO, emAndamento.getStatus());

            assertThrows(SecurityException.class, () ->
                    app.getTarefaController().alterarStatusTarefa(criada.getId(), StatusTarefa.CONCLUIDA, beatriz.getId()));

            // 5. Edição completa pelo advogado
            Tarefa editada = app.getTarefaController().editarTarefa(
                    criada.getId(),
                    "Redigir quesitos suplementares revisados",
                    "Incluir análise das normas ABNT NBR 15575.",
                    LocalDate.now().plusDays(8),
                    procP1.getId(),
                    mariana.getId(),
                    mariana.getId()
            );
            assertEquals("Redigir quesitos suplementares revisados", editada.getTitulo());
            assertEquals(mariana.getId(), editada.getResponsavel().getId());
        } finally {
            app.stop();
        }
    }

    @Test
    @DisplayName("A.04 & Geral - Deve persistir tarefas, mudanças de status e documentos enviados após reinicialização do servidor")
    void devePersistirDadosAposReinicializacaoDoServidor() {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);

        Long idTarefaCriada;
        Long idDocumentoEnviado;

        // Primeira execução da aplicação
        LawhubApp instancia1 = new LawhubApp(criarConfigCompartilhada(key), true);
        try {
            Usuario mariana = instancia1.getUsuarioDAO().buscarPorEmailOuUsername("mariana.almeida");
            Usuario lucas = instancia1.getUsuarioDAO().buscarPorEmailOuUsername("lucas.ferreira");
            Usuario carlos = instancia1.getUsuarioDAO().buscarPorEmailOuUsername("carlos.mendes");
            Processo procP1 = instancia1.getProcessoController().listarProcessosAdvogado(mariana.getId()).get(0);

            Tarefa nova = instancia1.getTarefaController().criarTarefa(
                    "Tarefa Persistente Pós-Restart",
                    "Deve continuar no SQLite após reiniciar o servidor.",
                    LocalDate.now().plusDays(4),
                    procP1.getId(),
                    mariana.getId(),
                    lucas.getId()
            );
            instancia1.getTarefaController().alterarStatusTarefa(nova.getId(), StatusTarefa.CONCLUIDA, lucas.getId());
            idTarefaCriada = nova.getId();

            Processo procCliente = instancia1.getDocumentoController().listarProcessosAtivosCliente(carlos.getId()).get(0);
            byte[] pdf = GeradorPdfDemonstracao.gerarPdfValido("PDF PERSISTENTE", "SUB", "L1", "L2");
            var envio = instancia1.getDocumentoController().processarEnvio(
                    carlos.getId(), procCliente.getId(), null,
                    List.of(new ArquivoUploadDTO("persistente.pdf", "application/pdf", pdf))
            );
            idDocumentoEnviado = envio.getDocumentosSalvos().get(0).getIdDocumento();
        } finally {
            instancia1.stop();
        }

        // Segunda execução da aplicação sobre o mesmo banco SQLite e chave AES
        LawhubApp instancia2 = new LawhubApp(criarConfigCompartilhada(key), true);
        try {
            Tarefa recarregada = instancia2.getTarefaDAO().buscarPorId(idTarefaCriada);
            assertNotNull(recarregada);
            assertEquals("Tarefa Persistente Pós-Restart", recarregada.getTitulo());
            assertEquals(StatusTarefa.CONCLUIDA, recarregada.getStatus());

            Usuario carlos = instancia2.getUsuarioDAO().buscarPorEmailOuUsername("carlos.mendes");
            byte[] pdfRecuperado = instancia2.getDocumentoController()
                    .descriptografarConteudoAutorizado(idDocumentoEnviado, carlos.getId());
            assertTrue(pdfRecuperado.length > 100);
        } finally {
            instancia2.stop();
        }
    }

    @Test
    @DisplayName("A.04 - Deve propagar atualização em tempo real via SSE apenas para sessões autorizadas da equipe")
    void devePropagarEventoSseEmTempoRealParaSessaoAutorizada() throws Exception {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        LawhubApp app = new LawhubApp(criarConfigCompartilhada(key), true).start(0);
        try {
            String baseUrl = "http://localhost:" + app.port();
            ResultadoLoginDTO loginMariana = app.getAutenticacaoController().autenticarUsuario("mariana.almeida", "Adv@2026");
            ResultadoLoginDTO loginLucas = app.getAutenticacaoController().autenticarUsuario("lucas.ferreira", "Estag@2026");

            HttpClient client = HttpClient.newHttpClient();

            // Estagiário Lucas abre stream SSE autenticado
            HttpRequest sseRequest = HttpRequest.newBuilder(URI.create(baseUrl + "/interno/tarefas/eventos"))
                    .header("Cookie", "LAWHUB_SESSION=" + loginLucas.getTokenSessao())
                    .header("Accept", "text/event-stream")
                    .timeout(Duration.ofSeconds(8))
                    .GET()
                    .build();

            CompletableFuture<String> eventoRecebido = new CompletableFuture<>();
            client.sendAsync(sseRequest, HttpResponse.BodyHandlers.ofLines())
                    .thenAccept(resp -> resp.body().forEach(linha -> {
                        if (linha.contains("Tarefa Tempo Real SSE")) {
                            eventoRecebido.complete(linha);
                        }
                    }));

            Thread.sleep(250);

            Usuario mariana = app.getUsuarioDAO().buscarPorEmailOuUsername("mariana.almeida");
            Usuario lucas = app.getUsuarioDAO().buscarPorEmailOuUsername("lucas.ferreira");
            Processo p1 = app.getProcessoController().listarProcessosAdvogado(mariana.getId()).stream()
                    .filter(p -> p.getNumeroCNJ().startsWith("1004521"))
                    .findFirst().orElseThrow();

            String formCriar = "titulo=" + URLEncoder.encode("Tarefa Tempo Real SSE", StandardCharsets.UTF_8)
                    + "&descricao=" + URLEncoder.encode("Criada por Mariana e recebida por Lucas", StandardCharsets.UTF_8)
                    + "&dataLimite=" + LocalDate.now().plusDays(3)
                    + "&idProcesso=" + p1.getId()
                    + "&idResponsavel=" + lucas.getId();

            HttpResponse<String> respPost = client.send(
                    HttpRequest.newBuilder(URI.create(baseUrl + "/interno/tarefas/api/criar"))
                            .header("Cookie", "LAWHUB_SESSION=" + loginMariana.getTokenSessao())
                            .header("X-CSRF-Token", loginMariana.getCsrfToken())
                            .header("Content-Type", "application/x-www-form-urlencoded")
                            .header("Accept", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString(formCriar))
                            .build(),
                    HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(201, respPost.statusCode());

            String linhaSse = eventoRecebido.get(5, TimeUnit.SECONDS);
            assertTrue(linhaSse.contains("Tarefa Tempo Real SSE"));
        } finally {
            app.stop();
        }
    }
}