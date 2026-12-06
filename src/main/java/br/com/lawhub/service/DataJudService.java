package br.com.lawhub.service;

import br.com.lawhub.config.AppConfig;
import br.com.lawhub.model.MovimentacaoProcessual;
import br.com.lawhub.model.enums.FaseProcesso;
import br.com.lawhub.model.enums.ModoDataJud;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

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
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Serviço de integração com a API Pública do DataJud (CNJ).
 * Utiliza java.net.http.HttpClient no modo REAL e processa exatamente o mesmo formato
 * JSON Elasticsearch do CNJ no modo de demonstração SIMULADO.
 */
public class DataJudService {
    private final AppConfig appConfig;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public DataJudService(AppConfig appConfig) {
        this.appConfig = appConfig;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(appConfig.getDataJudTimeoutSeconds()))
                .build();
        this.objectMapper = new ObjectMapper();
    }

    public List<MovimentacaoProcessual> buscarAtualizacoesExternas(String numeroCNJ) {
        return buscarAtualizacoesExternas(numeroCNJ, appConfig.getDataJudTribunalPadrao());
    }

    public List<MovimentacaoProcessual> buscarAtualizacoesExternas(String numeroCNJ, String tribunal) {
        ModoDataJud modo = appConfig.getModoDataJud();
        if (modo == ModoDataJud.INDISPONIVEL) {
            throw new DataJudIndisponivelException("API do DataJud indisponível (simulação de falha ativa).");
        }
        if (modo == ModoDataJud.SIMULADO) {
            String jsonSimulado = construirPayloadSimuladoDataJud(numeroCNJ);
            return extrairMovimentacoesDeJsonDataJud(jsonSimulado, "DATAJUD_SIMULADO");
        }
        return consultarApiPublicaReal(numeroCNJ, tribunal);
    }

    private List<MovimentacaoProcessual> consultarApiPublicaReal(String numeroCNJ, String tribunal) {
        String apiKey = appConfig.getDataJudApiKey();
        if (apiKey == null || apiKey.isBlank()) {
            throw new DataJudIndisponivelException("Credencial DATAJUD_API_KEY não configurada para consulta real.");
        }
        String apenasDigitos = numeroCNJ != null ? numeroCNJ.replaceAll("\\D", "") : "";
        String siglaTribunal = (tribunal != null && !tribunal.isBlank()
                ? tribunal : appConfig.getDataJudTribunalPadrao()).toLowerCase(Locale.ROOT);

        String url = String.format("%s/api_publica_%s/_search",
                appConfig.getDataJudBaseUrl().replaceAll("/+$", ""), siglaTribunal);
        String corpoJson = String.format("{\"query\":{\"match\":{\"numeroProcesso\":\"%s\"}}}", apenasDigitos);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(appConfig.getDataJudTimeoutSeconds()))
                .header("Content-Type", "application/json")
                .header("Authorization", "APIKey " + apiKey.trim())
                .POST(HttpRequest.BodyPublishers.ofString(corpoJson))
                .build();

        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new DataJudIndisponivelException("DataJud retornou HTTP " + response.statusCode());
            }
            return extrairMovimentacoesDeJsonDataJud(response.body(), "DATAJUD_REAL");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new DataJudIndisponivelException("Consulta ao DataJud interrompida.", e);
        } catch (IOException | IllegalArgumentException e) {
            throw new DataJudIndisponivelException("Falha de comunicação com o endpoint DataJud: " + e.getMessage(), e);
        }
    }

    public List<MovimentacaoProcessual> extrairMovimentacoesDeJsonDataJud(String jsonResposta, String origem) {
        try {
            JsonNode root = objectMapper.readTree(jsonResposta);
            JsonNode hits = root.path("hits").path("hits");
            if (!hits.isArray() || hits.isEmpty()) {
                return List.of();
            }
            JsonNode movimentos = hits.get(0).path("_source").path("movimentos");
            if (!movimentos.isArray()) {
                return List.of();
            }

            List<MovimentacaoProcessual> resultado = new ArrayList<>();
            for (JsonNode movNode : movimentos) {
                int codigo = movNode.path("codigo").asInt(0);
                String nome = movNode.path("nome").asText("").trim();
                String complemento = extrairComplemento(movNode);
                String descricaoFinal = complemento.isEmpty() ? nome : nome + " — " + complemento;
                LocalDateTime dataHora = converterDataHoraDataJud(movNode.path("dataHora").asText(""));

                if (!descricaoFinal.isBlank() && dataHora != null) {
                    FaseProcesso fase = classificarFasePorMovimento(codigo, descricaoFinal);
                    resultado.add(new MovimentacaoProcessual(
                            null, codigo > 0 ? codigo : null, dataHora, descricaoFinal, fase, origem));
                }
            }
            resultado.sort(Comparator.comparing(MovimentacaoProcessual::getDataHora));
            return resultado;
        } catch (IOException e) {
            throw new DataJudIndisponivelException("Resposta JSON inválida recebida do DataJud.", e);
        }
    }

    private String extrairComplemento(JsonNode movNode) {
        JsonNode compl = movNode.path("complementosTabelados");
        if (compl.isArray() && !compl.isEmpty()) {
            String desc = compl.get(0).path("nome").asText("").trim();
            if (!desc.isEmpty()) {
                return desc;
            }
        }
        return movNode.path("complemento").asText("").trim();
    }

    private LocalDateTime converterDataHoraDataJud(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        try {
            return OffsetDateTime.parse(texto).toLocalDateTime();
        } catch (DateTimeParseException ignored) {
            try {
                return LocalDateTime.parse(texto);
            } catch (DateTimeParseException e) {
                return null;
            }
        }
    }

    public FaseProcesso classificarFasePorMovimento(int codigo, String descricao) {
        String descLower = descricao != null ? descricao.toLowerCase(Locale.ROOT) : "";
        if (codigo == 246 || codigo == 22 || descLower.contains("arquivamento definitivo") || descLower.contains("baixa definitiva")) {
            return FaseProcesso.ARQUIVADO;
        }
        if (codigo == 11385 || codigo == 132 || descLower.contains("cumprimento de sentença")
                || descLower.contains("execução") || descLower.contains("penhora") || descLower.contains("bloqueio sisbajud")) {
            return FaseProcesso.EXECUCAO;
        }
        if (codigo == 1051 || codigo == 196 || codigo == 237 || descLower.contains("recurso")
                || descLower.contains("apelação") || descLower.contains("acórdão") || descLower.contains("segunda instância")) {
            return FaseProcesso.RECURSAL;
        }
        if (codigo == 219 || codigo == 220 || codigo == 198 || descLower.contains("sentença")
                || descLower.contains("julgado procedente") || descLower.contains("conclusos para julgamento")) {
            return FaseProcesso.DECISORIA;
        }
        if (codigo == 970 || codigo == 193 || codigo == 450 || descLower.contains("instrução")
                || descLower.contains("perícia") || descLower.contains("laudo pericial") || descLower.contains("saneamento")) {
            return FaseProcesso.INSTRUTORIA;
        }
        return FaseProcesso.POSTULATORIA;
    }

    /**
     * Gera payload no padrão oficial Elasticsearch do DataJud para demonstração acadêmica offline,
     * claramente identificado como origem DATAJUD_SIMULADO.
     */
    private String construirPayloadSimuladoDataJud(String numeroCNJ) {
        if (numeroCNJ == null) {
            return "{\"hits\":{\"hits\":[]}}";
        }
        if (numeroCNJ.startsWith("1004521")) {
            return """
                    {
                      "hits": {
                        "hits": [{
                          "_source": {
                            "numeroProcesso": "10045218820258260566",
                            "movimentos": [
                              {
                                "codigo": 970,
                                "nome": "Decisão de Saneamento e Organização do Processo",
                                "dataHora": "2026-11-18T14:20:00-03:00",
                                "complementosTabelados": [{"nome": "Deferida produção de prova documental suplementar"}]
                              },
                              {
                                "codigo": 450,
                                "nome": "Juntada de Laudo Pericial Contábil",
                                "dataHora": "2026-12-02T16:05:00-03:00",
                                "complementosTabelados": [{"nome": "Intimação das partes para manifestação em 15 dias"}]
                              }
                            ]
                          }
                        }]
                      }
                    }
                    """;
        }
        if (numeroCNJ.startsWith("1012890")) {
            return """
                    {
                      "hits": {
                        "hits": [{
                          "_source": {
                            "numeroProcesso": "10128904220258260100",
                            "movimentos": [
                              {
                                "codigo": 122,
                                "nome": "Juntada de Contestação Tempestiva",
                                "dataHora": "2026-12-01T11:30:00-03:00",
                                "complementosTabelados": [{"nome": "Aberto prazo para réplica da parte autora"}]
                              }
                            ]
                          }
                        }]
                      }
                    }
                    """;
        }
        if (numeroCNJ.startsWith("1008734")) {
            return """
                    {
                      "hits": {
                        "hits": [{
                          "_source": {
                            "numeroProcesso": "10087341920248260566",
                            "movimentos": [
                              {
                                "codigo": 11385,
                                "nome": "Intimação para Cumprimento Voluntário de Sentença",
                                "dataHora": "2026-11-28T15:40:00-03:00",
                                "complementosTabelados": [{"nome": "Prazo de 15 dias úteis conforme art. 523 do CPC"}]
                              }
                            ]
                          }
                        }]
                      }
                    }
                    """;
        }
        if (numeroCNJ.startsWith("0010452")) {
            return """
                    {
                      "hits": {
                        "hits": [{
                          "_source": {
                            "numeroProcesso": "00104527720255150006",
                            "movimentos": [
                              {
                                "codigo": 198,
                                "nome": "Autos Conclusos para Prolação de Sentença",
                                "dataHora": "2026-12-03T09:15:00-03:00",
                                "complementosTabelados": [{"nome": "Encerrada a instrução processual trabalhista"}]
                              }
                            ]
                          }
                        }]
                      }
                    }
                    """;
        }
        if (numeroCNJ.startsWith("0011920")) {
            return """
                    {
                      "hits": {
                        "hits": [{
                          "_source": {
                            "numeroProcesso": "00119203120245150106",
                            "movimentos": [
                              {
                                "codigo": 237,
                                "nome": "Inclusão em Pauta de Julgamento na Turma Recursal",
                                "dataHora": "2026-12-04T10:00:00-03:00",
                                "complementosTabelados": [{"nome": "Sessão telepresencial designada no TRT-15"}]
                              }
                            ]
                          }
                        }]
                      }
                    }
                    """;
        }
        return "{\"hits\":{\"hits\":[]}}";
    }

    public ModoDataJud getModoAtual() {
        return appConfig.getModoDataJud();
    }

    public static class DataJudIndisponivelException extends RuntimeException {
        public DataJudIndisponivelException(String message) {
            super(message);
        }

        public DataJudIndisponivelException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
