package br.es1.a01.service;

import br.es1.a01.model.FaseProcesso;
import br.es1.a01.model.MovimentacaoProcessual;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Cliente HTTP real para a API Pública do DataJud (CNJ).
 * Requer a variável de ambiente {@code DATAJUD_API_KEY} configurada.
 * Não possui dependência de DAOs ou banco de dados.
 */
public class DataJudClientService implements DataJudService {
    private static final String DEFAULT_BASE_URL = "https://api-publica.datajud.cnj.jus.br";
    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(5);

    private static final Map<String, String> TRIBUNAIS_ESTADUAIS = Map.ofEntries(
            Map.entry("26", "api_publica_tjsp"),
            Map.entry("19", "api_publica_tjrj"),
            Map.entry("13", "api_publica_tjmg"),
            Map.entry("21", "api_publica_tjrs"),
            Map.entry("16", "api_publica_tjpr"),
            Map.entry("07", "api_publica_tjdft")
    );

    private final HttpClient httpClient;
    private final String baseUrl;
    private final String apiKey;
    private final Duration timeout;

    public DataJudClientService() {
        this(
                HttpClient.newBuilder().connectTimeout(DEFAULT_TIMEOUT).build(),
                System.getenv().getOrDefault("DATAJUD_BASE_URL", DEFAULT_BASE_URL),
                System.getenv("DATAJUD_API_KEY"),
                DEFAULT_TIMEOUT
        );
    }

    public DataJudClientService(HttpClient httpClient, String baseUrl, String apiKey, Duration timeout) {
        this.httpClient = httpClient;
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
        this.timeout = timeout;
    }

    @Override
    public List<MovimentacaoProcessual> buscarAtualizacoesExternas(String numeroCNJ) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new DataJudException(
                    "Chave DATAJUD_API_KEY não configurada no ambiente para consulta à API real do DataJud.");
        }
        String cnjLimpo = limparCNJ(numeroCNJ);
        String endpoint = resolverEndpoint(cnjLimpo);

        String body = "{\"query\":{\"match\":{\"numeroProcesso\":\"" + cnjLimpo + "\"}}}";
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(endpoint))
                .timeout(timeout)
                .header("Authorization", "APIKey " + apiKey)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new DataJudException("API DataJud retornou status HTTP " + response.statusCode());
            }
            return converterPayloadDataJud(response.body());
        } catch (DataJudException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new DataJudException("Consulta ao DataJud interrompida.", e);
        } catch (IOException e) {
            throw new DataJudException("Falha de comunicação ou timeout com a API DataJud.", e);
        }
    }

    @Override
    public String getOrigemDados() {
        return "API Real DataJud (CNJ)";
    }

    /**
     * Converte o JSON retornado pelo Elasticsearch do DataJud para o modelo interno.
     */
    public List<MovimentacaoProcessual> converterPayloadDataJud(String json) {
        if (json == null || json.isBlank()) {
            throw new DataJudException("Resposta vazia da API DataJud.");
        }
        try {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            JsonObject hitsWrapper = root.getAsJsonObject("hits");
            if (hitsWrapper == null || !hitsWrapper.has("hits") || !hitsWrapper.get("hits").isJsonArray()) {
                throw new DataJudException("Formato de resposta inválido da API DataJud (campo hits ausente).");
            }

            List<MovimentacaoProcessual> resultado = new ArrayList<>();
            JsonArray hits = hitsWrapper.getAsJsonArray("hits");
            for (JsonElement hitEl : hits) {
                JsonObject source = hitEl.getAsJsonObject().getAsJsonObject("_source");
                if (source == null || !source.has("movimentos") || !source.get("movimentos").isJsonArray()) {
                    continue;
                }
                for (JsonElement movEl : source.getAsJsonArray("movimentos")) {
                    JsonObject movObj = movEl.getAsJsonObject();
                    String nome = movObj.has("nome") && !movObj.get("nome").isJsonNull()
                            ? movObj.get("nome").getAsString()
                            : "Movimentação registrada no DataJud";
                    String dataHoraStr = movObj.has("dataHora") && !movObj.get("dataHora").isJsonNull()
                            ? movObj.get("dataHora").getAsString()
                            : null;
                    if (dataHoraStr == null) {
                        continue;
                    }
                    LocalDateTime dataHora = parseDataHora(dataHoraStr);
                    FaseProcesso fase = inferirFase(nome);
                    resultado.add(new MovimentacaoProcessual(null, null, dataHora, nome, fase));
                }
            }
            return resultado;
        } catch (JsonParseException | IllegalStateException | ClassCastException e) {
            throw new DataJudException("Não foi possível interpretar o JSON retornado pelo DataJud.", e);
        }
    }

    static String limparCNJ(String numeroCNJ) {
        if (numeroCNJ == null) {
            throw new DataJudException("Número CNJ nulo.");
        }
        String digits = numeroCNJ.replaceAll("\\D", "");
        if (digits.length() != 20) {
            throw new DataJudException("Número CNJ inválido (esperados 20 dígitos): " + numeroCNJ);
        }
        return digits;
    }

    String resolverEndpoint(String cnjLimpo) {
        // Padrão CNJ: NNNNNNN DD AAAA J TR OOOO (posições 0-6, 7-8, 9-12, 13, 14-15, 16-19)
        String justica = cnjLimpo.substring(13, 14);
        String tribunal = cnjLimpo.substring(14, 16);
        String indice = "api_publica_tjsp";
        if ("8".equals(justica) && TRIBUNAIS_ESTADUAIS.containsKey(tribunal)) {
            indice = TRIBUNAIS_ESTADUAIS.get(tribunal);
        } else if ("5".equals(justica)) {
            indice = "api_publica_trt" + Integer.parseInt(tribunal);
        } else if ("4".equals(justica)) {
            indice = "api_publica_trf" + Integer.parseInt(tribunal);
        }
        return baseUrl + "/" + indice + "/_search";
    }

    static LocalDateTime parseDataHora(String raw) {
        try {
            return OffsetDateTime.parse(raw).toLocalDateTime();
        } catch (DateTimeParseException ignored) {
            try {
                return LocalDateTime.parse(raw);
            } catch (DateTimeParseException e) {
                throw new DataJudException("Data/hora inválida retornada pelo DataJud: " + raw, e);
            }
        }
    }

    static FaseProcesso inferirFase(String descricaoMovimento) {
        String texto = descricaoMovimento.toLowerCase(Locale.ROOT);
        if (texto.contains("arquiv") || texto.contains("baixa definitiva")) {
            return FaseProcesso.ARQUIVADO;
        }
        if (texto.contains("execu") || texto.contains("penhora") || texto.contains("cumprimento de senten")) {
            return FaseProcesso.EXECUCAO;
        }
        if (texto.contains("recurs") || texto.contains("apela") || texto.contains("agravo") || texto.contains("tribunal")) {
            return FaseProcesso.RECURSAL;
        }
        if (texto.contains("senten") || texto.contains("julgamento") || texto.contains("conclusos para decis")) {
            return FaseProcesso.DECISORIA;
        }
        if (texto.contains("audi") || texto.contains("instru") || texto.contains("prova") || texto.contains("períc")) {
            return FaseProcesso.INSTRUTORIA;
        }
        return FaseProcesso.POSTULATORIA;
    }
}
