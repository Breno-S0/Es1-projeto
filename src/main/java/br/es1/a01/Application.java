package br.es1.a01;

import br.es1.a01.controller.ProcessoController;
import br.es1.a01.dao.DatabaseConnection;
import br.es1.a01.dao.MovimentacaoProcessualDAO;
import br.es1.a01.dao.MovimentacaoProcessualDAOImpl;
import br.es1.a01.dao.ProcessoDAO;
import br.es1.a01.dao.ProcessoDAOImpl;
import br.es1.a01.dao.UsuarioDAO;
import br.es1.a01.dao.UsuarioDAOImpl;
import br.es1.a01.service.DataJudMode;
import br.es1.a01.service.DataJudServiceRouter;
import br.es1.a01.view.PainelProcessosView;

import java.io.IOException;

/**
 * Ponto de entrada da aplicação demonstrável da User Story A.01.
 * Realiza a composição das camadas DAO, Service, Controller e View (MVC).
 */
public class Application {
    public static void main(String[] args) throws IOException {
        int porta = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        String dbUrl = System.getenv().getOrDefault("DB_URL", "jdbc:sqlite:data/es1_processos.db");

        DatabaseConnection databaseConnection = new DatabaseConnection(dbUrl);
        databaseConnection.inicializarSchema();
        databaseConnection.popularDadosDemonstracaoSeVazio();

        UsuarioDAO usuarioDAO = new UsuarioDAOImpl(databaseConnection);
        ProcessoDAO processoDAO = new ProcessoDAOImpl(databaseConnection);
        MovimentacaoProcessualDAO movimentacaoDAO = new MovimentacaoProcessualDAOImpl(databaseConnection);

        DataJudMode modoInicial = (System.getenv("DATAJUD_API_KEY") != null
                && !System.getenv("DATAJUD_API_KEY").isBlank())
                ? DataJudMode.REAL_API
                : DataJudMode.DEMO_SUCCESS;

        DataJudServiceRouter dataJudRouter = new DataJudServiceRouter(modoInicial);
        ProcessoController controller = new ProcessoController(
                usuarioDAO, processoDAO, movimentacaoDAO, dataJudRouter);
        PainelProcessosView view = new PainelProcessosView(controller, dataJudRouter);

        view.iniciarServidor(porta);
        System.out.println("Aplicação A.01 (MVC + DAO) iniciada na porta " + porta);
        System.out.println("Banco SQLite: " + dbUrl);
        System.out.println("Modo DataJud inicial: " + modoInicial.getDescricao());
    }
}
