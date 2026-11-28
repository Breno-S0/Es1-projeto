package br.es1.a01.view;

import br.es1.a01.controller.AcessoNaoAutorizadoException;
import br.es1.a01.controller.ProcessoController;
import br.es1.a01.model.MovimentacaoProcessual;
import br.es1.a01.model.Processo;
import br.es1.a01.model.ResultadoSincronizacao;
import br.es1.a01.model.Usuario;
import br.es1.a01.service.DataJudMode;
import br.es1.a01.service.DataJudServiceRouter;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializer;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * Camada View (Boundary) da User Story A.01.
 * Recebe requisições da interface web, aciona {@link ProcessoController}
 * e formata as respostas (lista de processos, avisos, lista vazia e detalhes/movimentações).
 * Não realiza acesso direto ao banco de dados nem à API do DataJud.
 */
public class PainelProcessosView {
    private final ProcessoController processoController;
    private final DataJudServiceRouter dataJudRouter;
    private final Gson gson;
    private HttpServer server;

    public PainelProcessosView(ProcessoController processoController, DataJudServiceRouter dataJudRouter) {
        this.processoController = processoController;
        this.dataJudRouter = dataJudRouter;
        this.gson = new GsonBuilder()
                .registerTypeAdapter(LocalDateTime.class,
                        (JsonSerializer<LocalDateTime>) (src, typeOfSrc, ctx) -> new JsonPrimitive(src.toString()))
                .registerTypeAdapter(LocalDate.class,
                        (JsonSerializer<LocalDate>) (src, typeOfSrc, ctx) -> new JsonPrimitive(src.toString()))
                .serializeNulls()
                .create();
    }

    /**
     * Fluxo principal de acesso à área de processos do advogado.
     * Trata lista vazia (Fluxo Alternativo 1) e falha de sincronização/fallback (Fluxo Alternativo 2).
     */
    public Map<String, Object> acessarAreaProcessos(Long idAdvogado, boolean tentarSincronizar) {
        List<Processo> processos = processoController.listarProcessosAdvogado(idAdvogado);

        Map<String, Object> resposta = new LinkedHashMap<>();
        resposta.put("modoDataJud", dataJudRouter.getModoAtual().name());
        resposta.put("modoDataJudDescricao", dataJudRouter.getModoAtual().getDescricao());

        if (processos.isEmpty()) {
            resposta.put("processos", List.of());
            resposta.put("sincronizado", true);
            resposta.put("mensagem", ProcessoController.MSG_LISTA_VAZIA);
            resposta.put("aviso", null);
            resposta.put("origemDados", dataJudRouter.getOrigemDados());
            resposta.put("novasMovimentacoesSalvas", 0);
            return resposta;
        }

        if (tentarSincronizar) {
            ResultadoSincronizacao resultado = processoController.sincronizarMovimentacoes(processos);
            // Recarrega via Controller/DAO para refletir exatamente os dados persistidos (ou último estado salvo no fallback)
            List<Processo> processosAtualizados = processoController.listarProcessosAdvogado(idAdvogado);
            resposta.put("processos", processosAtualizados);
            resposta.put("sincronizado", resultado.isSincronizado());
            resposta.put("aviso", resultado.getMensagemAviso());
            resposta.put("mensagem", null);
            resposta.put("origemDados", resultado.getOrigemDados());
            resposta.put("novasMovimentacoesSalvas", resultado.getNovasMovimentacoesSalvas());
        } else {
            resposta.put("processos", processos);
            resposta.put("sincronizado", true);
            resposta.put("aviso", null);
            resposta.put("mensagem", null);
            resposta.put("origemDados", "Dados persistidos localmente (SQLite)");
            resposta.put("novasMovimentacoesSalvas", 0);
        }
        return resposta;
    }

    /**
     * Fluxo de seleção de processo com verificação de autorização, consulta de detalhes e histórico.
     */
    public Map<String, Object> selecionarProcesso(Long idAdvogado, Long idProcesso) {
        Processo processo = processoController.obterDetalhesProcesso(idAdvogado, idProcesso);
        List<MovimentacaoProcessual> movimentacoes =
                processoController.obterMovimentacoesProcesso(idAdvogado, idProcesso);

        Map<String, Object> resposta = new LinkedHashMap<>();
        resposta.put("processo", processo);
        resposta.put("movimentacoes", movimentacoes);
        return resposta;
    }

    public void iniciarServidor(int porta) throws IOException {
        server = HttpServer.create(new InetSocketAddress(porta), 0);

        server.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            if ("/".equals(path) || "/index.html".equals(path)) {
                enviarRecursoEstatico(exchange, "static/index.html", "text/html; charset=UTF-8");
            } else if ("/styles.css".equals(path)) {
                enviarRecursoEstatico(exchange, "static/styles.css", "text/css; charset=UTF-8");
            } else if ("/app.js".equals(path)) {
                enviarRecursoEstatico(exchange, "static/app.js", "application/javascript; charset=UTF-8");
            } else {
                enviarJson(exchange, 404, Map.of("erro", "Recurso não encontrado."));
            }
        });

        server.createContext("/api/advogados", this::handleAdvogados);
        server.createContext("/api/processos", this::handleProcessos);

        server.setExecutor(null);
        server.start();
    }

    public void pararServidor() {
        if (server != null) {
            server.stop(0);
        }
    }

    public int getPorta() {
        return server != null ? server.getAddress().getPort() : -1;
    }

    private void handleAdvogados(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            enviarJson(exchange, 405, Map.of("erro", "Método não permitido."));
            return;
        }
        List<Usuario> advogados = processoController.listarAdvogados();
        enviarJson(exchange, 200, Map.of(
                "advogados", advogados,
                "modoDataJud", dataJudRouter.getModoAtual().name()
        ));
    }

    private void handleProcessos(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            enviarJson(exchange, 405, Map.of("erro", "Método não permitido."));
            return;
        }

        String path = exchange.getRequestURI().getPath();
        Map<String, String> query = parseQuery(exchange.getRequestURI().getRawQuery());

        try {
            Long idAdvogado = parseLongParam(query.get("idAdvogado"));
            if (query.containsKey("modoDataJud")) {
                dataJudRouter.setModoAtual(DataJudMode.valueOf(query.get("modoDataJud")));
            }

            if ("/api/processos".equals(path) || "/api/processos/".equals(path)) {
                boolean sincronizar = !"false".equalsIgnoreCase(query.get("sincronizar"));
                Map<String, Object> resposta = acessarAreaProcessos(idAdvogado, sincronizar);
                enviarJson(exchange, 200, resposta);
                return;
            }

            String resto = path.substring("/api/processos/".length());
            Long idProcesso = parseLongParam(resto);
            Map<String, Object> detalhes = selecionarProcesso(idAdvogado, idProcesso);
            enviarJson(exchange, 200, detalhes);

        } catch (AcessoNaoAutorizadoException e) {
            enviarJson(exchange, 403, Map.of("erro", e.getMessage()));
        } catch (NoSuchElementException e) {
            enviarJson(exchange, 404, Map.of("erro", e.getMessage()));
        } catch (IllegalArgumentException e) {
            enviarJson(exchange, 400, Map.of("erro", "Parâmetro inválido: " + e.getMessage()));
        } catch (Exception e) {
            enviarJson(exchange, 500, Map.of("erro", "Erro interno ao processar requisição: " + e.getMessage()));
        }
    }

    private void enviarRecursoEstatico(HttpExchange exchange, String resourcePath, String contentType) throws IOException {
        try (InputStream is = getClass().getClassLoader().getResourceAsStream(resourcePath)) {
            if (is == null) {
                enviarJson(exchange, 404, Map.of("erro", "Arquivo estático não encontrado: " + resourcePath));
                return;
            }
            byte[] bytes = is.readAllBytes();
            exchange.getResponseHeaders().set("Content-Type", contentType);
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        }
    }

    private void enviarJson(HttpExchange exchange, int status, Object payload) throws IOException {
        byte[] bytes = gson.toJson(payload).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static Map<String, String> parseQuery(String rawQuery) {
        Map<String, String> params = new HashMap<>();
        if (rawQuery == null || rawQuery.isBlank()) {
            return params;
        }
        for (String pair : rawQuery.split("&")) {
            int idx = pair.indexOf('=');
            if (idx > 0) {
                String key = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8);
                String value = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8);
                params.put(key, value);
            }
        }
        return params;
    }

    private static Long parseLongParam(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return Long.parseLong(raw.trim());
    }
}
