package br.es1.a01;

import br.es1.a01.model.FaseProcesso;
import br.es1.a01.model.MovimentacaoProcessual;
import br.es1.a01.service.DataJudClientService;
import br.es1.a01.service.DataJudException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Testes unitários da integração DataJud (conversão de payload externo e tratamento de falhas).
 */
class DataJudServiceTest {

    @Test
    @DisplayName("Converte payload JSON no formato DataJud para lista de MovimentacaoProcessual")
    void deveConverterPayloadDataJudParaModeloInterno() {
        DataJudClientService client = new DataJudClientService(
                HttpClient.newHttpClient(),
                "https://api-publica.datajud.cnj.jus.br",
                "chave-teste",
                Duration.ofSeconds(3)
        );

        String json = """
                {
                  "hits": {
                    "hits": [
                      {
                        "_source": {
                          "numeroProcesso": "00012345620248260100",
                          "movimentos": [
                            {
                              "nome": "Sentença proferida com resolução de mérito",
                              "dataHora": "2026-10-20T14:30:00.000Z"
                            },
                            {
                              "nome": "Recurso de apelação interposto",
                              "dataHora": "2026-10-25T09:15:00-03:00"
                            }
                          ]
                        }
                      }
                    ]
                  }
                }
                """;

        List<MovimentacaoProcessual> movs = client.converterPayloadDataJud(json);

        assertEquals(2, movs.size());
        assertEquals(FaseProcesso.DECISORIA, movs.get(0).getFaseAssociada());
        assertEquals(FaseProcesso.RECURSAL, movs.get(1).getFaseAssociada());
    }

    @Test
    @DisplayName("Lança DataJudException quando resposta JSON é inválida")
    void deveLancarExcecaoParaJsonInvalido() {
        DataJudClientService client = new DataJudClientService(
                HttpClient.newHttpClient(),
                "https://api-publica.datajud.cnj.jus.br",
                "chave-teste",
                Duration.ofSeconds(3)
        );

        assertThrows(DataJudException.class, () -> client.converterPayloadDataJud("{invalido"));
        assertThrows(DataJudException.class, () -> client.converterPayloadDataJud("{}"));
    }

    @Test
    @DisplayName("Lança DataJudException quando DATAJUD_API_KEY não está configurada no modo real")
    void deveLancarExcecaoSemApiKey() {
        DataJudClientService client = new DataJudClientService(
                HttpClient.newHttpClient(),
                "https://api-publica.datajud.cnj.jus.br",
                "",
                Duration.ofSeconds(3)
        );

        assertThrows(DataJudException.class,
                () -> client.buscarAtualizacoesExternas("0001234-56.2024.8.26.0100"));
    }
}
