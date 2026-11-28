package br.es1.a01.service;

import br.es1.a01.model.FaseProcesso;
import br.es1.a01.model.MovimentacaoProcessual;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Provedor de DADOS DE DEMONSTRAÇÃO separado da integração real com o DataJud.
 * Permite demonstrar de forma determinística tanto a sincronização bem-sucedida
 * quanto a falha de comunicação com fallback durante a apresentação da Sprint 4.
 */
public class DataJudDemoProvider implements DataJudService {
    private final boolean simularFalha;

    private static final Map<String, List<MovimentacaoProcessual>> ATUALIZACOES_DEMO = Map.of(
            "0001234-56.2024.8.26.0100", List.of(
                    new MovimentacaoProcessual(
                            null,
                            null,
                            LocalDateTime.of(2026, 11, 20, 15, 40),
                            "[DEMO DataJud] Audiência de instrução realizada; autos conclusos para sentença.",
                            FaseProcesso.DECISORIA
                    )
            ),
            "0009876-12.2023.8.26.0002", List.of(
                    new MovimentacaoProcessual(
                            null,
                            null,
                            LocalDateTime.of(2026, 11, 21, 10, 15),
                            "[DEMO DataJud] Sentença publicada julgando parcialmente procedentes os pedidos; aberto prazo recursal.",
                            FaseProcesso.RECURSAL
                    )
            ),
            "0015432-89.2025.8.26.0100", List.of(
                    new MovimentacaoProcessual(
                            null,
                            null,
                            LocalDateTime.of(2026, 11, 22, 16, 0),
                            "[DEMO DataJud] Citação efetivada; iniciado cumprimento e bloqueio de ativos (Sisbajud).",
                            FaseProcesso.EXECUCAO
                    )
            ),
            "0022222-33.2024.8.26.0053", List.of(
                    new MovimentacaoProcessual(
                            null,
                            null,
                            LocalDateTime.of(2026, 11, 23, 11, 30),
                            "[DEMO DataJud] Recurso incluído em pauta de julgamento da 2ª Câmara de Direito Público.",
                            FaseProcesso.RECURSAL
                    )
            )
    );

    public DataJudDemoProvider(boolean simularFalha) {
        this.simularFalha = simularFalha;
    }

    @Override
    public List<MovimentacaoProcessual> buscarAtualizacoesExternas(String numeroCNJ) {
        if (simularFalha) {
            throw new DataJudException(
                    "[Modo Demonstração] Falha simulada de comunicação/timeout com a API DataJud.");
        }
        return ATUALIZACOES_DEMO.getOrDefault(numeroCNJ, List.of());
    }

    @Override
    public String getOrigemDados() {
        return simularFalha
                ? "Dados de Demonstração (Simulação de Falha)"
                : "Dados de Demonstração (Simulação de Sucesso)";
    }
}
