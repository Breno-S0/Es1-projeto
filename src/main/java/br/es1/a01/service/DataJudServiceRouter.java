package br.es1.a01.service;

import br.es1.a01.model.MovimentacaoProcessual;

import java.util.List;

/**
 * Roteador de serviço DataJud que delega a execução para a integração real
 * ({@link DataJudClientService}) ou para o provedor demonstrativo ({@link DataJudDemoProvider}),
 * mantendo as duas implementações completamente desacopladas.
 */
public class DataJudServiceRouter implements DataJudService {
    private final DataJudClientService realClient;
    private final DataJudDemoProvider demoSuccessProvider;
    private final DataJudDemoProvider demoFailureProvider;
    private volatile DataJudMode modoAtual;

    public DataJudServiceRouter(DataJudMode modoInicial) {
        this(
                new DataJudClientService(),
                new DataJudDemoProvider(false),
                new DataJudDemoProvider(true),
                modoInicial
        );
    }

    public DataJudServiceRouter(
            DataJudClientService realClient,
            DataJudDemoProvider demoSuccessProvider,
            DataJudDemoProvider demoFailureProvider,
            DataJudMode modoInicial
    ) {
        this.realClient = realClient;
        this.demoSuccessProvider = demoSuccessProvider;
        this.demoFailureProvider = demoFailureProvider;
        this.modoAtual = modoInicial;
    }

    public DataJudMode getModoAtual() {
        return modoAtual;
    }

    public void setModoAtual(DataJudMode modoAtual) {
        if (modoAtual != null) {
            this.modoAtual = modoAtual;
        }
    }

    private DataJudService ativo() {
        return switch (modoAtual) {
            case REAL_API -> realClient;
            case DEMO_FAILURE -> demoFailureProvider;
            case DEMO_SUCCESS -> demoSuccessProvider;
        };
    }

    @Override
    public List<MovimentacaoProcessual> buscarAtualizacoesExternas(String numeroCNJ) {
        return ativo().buscarAtualizacoesExternas(numeroCNJ);
    }

    @Override
    public String getOrigemDados() {
        return ativo().getOrigemDados();
    }
}
