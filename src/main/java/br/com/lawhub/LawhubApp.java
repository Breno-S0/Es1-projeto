package br.com.lawhub;

import br.com.lawhub.config.AppConfig;
import br.com.lawhub.config.DatabaseInitializer;
import br.com.lawhub.config.DatabaseManager;
import br.com.lawhub.config.GeradorPdfDemonstracao;
import br.com.lawhub.controller.AutenticacaoController;
import br.com.lawhub.controller.DocumentoController;
import br.com.lawhub.controller.ProcessoController;
import br.com.lawhub.controller.TarefaController;
import br.com.lawhub.dao.DocumentoDAO;
import br.com.lawhub.dao.MovimentacaoProcessualDAO;
import br.com.lawhub.dao.NotificacaoDAO;
import br.com.lawhub.dao.ProcessoDAO;
import br.com.lawhub.dao.SessaoAcessoDAO;
import br.com.lawhub.dao.TarefaDAO;
import br.com.lawhub.dao.UsuarioDAO;
import br.com.lawhub.security.FiltroAutenticacao;
import br.com.lawhub.service.ArquivoService;
import br.com.lawhub.service.DataJudService;
import br.com.lawhub.service.NotificacaoService;
import br.com.lawhub.service.SegurancaService;
import br.com.lawhub.view.DocumentoView;
import br.com.lawhub.view.LoginView;
import br.com.lawhub.view.PainelInicialView;
import br.com.lawhub.view.PainelProcessosView;
import br.com.lawhub.view.QuadroTarefasView;
import io.javalin.Javalin;
import io.javalin.http.staticfiles.Location;
import io.javalin.rendering.template.JavalinThymeleaf;
import org.eclipse.jetty.server.ServerConnector;
import org.eclipse.jetty.util.ssl.SslContextFactory;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Map;

/**
 * Composição central da aplicação Lawhub por injeção de dependências via construtor.
 */
public class LawhubApp {
    private final AppConfig appConfig;
    private final DatabaseManager databaseManager;
    private final Javalin javalin;
    private final QuadroTarefasView quadroTarefasView;

    private final UsuarioDAO usuarioDAO;
    private final SessaoAcessoDAO sessaoAcessoDAO;
    private final ProcessoDAO processoDAO;
    private final MovimentacaoProcessualDAO movimentacaoProcessualDAO;
    private final TarefaDAO tarefaDAO;
    private final DocumentoDAO documentoDAO;
    private final NotificacaoDAO notificacaoDAO;

    private final SegurancaService segurancaService;
    private final DataJudService dataJudService;
    private final ArquivoService arquivoService;
    private final NotificacaoService notificacaoService;

    private final AutenticacaoController autenticacaoController;
    private final ProcessoController processoController;
    private final TarefaController tarefaController;
    private final DocumentoController documentoController;

    public LawhubApp(AppConfig appConfig, boolean popularDemonstracao) {
        this.appConfig = appConfig;
        this.databaseManager = new DatabaseManager(appConfig.getDbPath());
        this.databaseManager.inicializarEsquema();

        // Camada DAO
        this.usuarioDAO = new UsuarioDAO(databaseManager);
        this.sessaoAcessoDAO = new SessaoAcessoDAO(databaseManager);
        this.processoDAO = new ProcessoDAO(databaseManager);
        this.movimentacaoProcessualDAO = new MovimentacaoProcessualDAO(databaseManager);
        this.tarefaDAO = new TarefaDAO(databaseManager);
        this.documentoDAO = new DocumentoDAO(databaseManager);
        this.notificacaoDAO = new NotificacaoDAO(databaseManager);

        // Camada Service
        this.segurancaService = new SegurancaService();
        this.dataJudService = new DataJudService(appConfig);
        this.arquivoService = new ArquivoService(appConfig);
        this.notificacaoService = new NotificacaoService(notificacaoDAO, processoDAO);

        if (popularDemonstracao) {
            DatabaseInitializer initializer = new DatabaseInitializer(
                    usuarioDAO, processoDAO, movimentacaoProcessualDAO,
                    tarefaDAO, documentoDAO, notificacaoDAO,
                    segurancaService, arquivoService
            );
            initializer.popularDadosIniciaisSeVazio();
            GeradorPdfDemonstracao.garantirArquivosDemonstracaoEmDisco();
        }

        // Camada Controller
        this.autenticacaoController = new AutenticacaoController(usuarioDAO, sessaoAcessoDAO, segurancaService);
        this.processoController = new ProcessoController(
                processoDAO, movimentacaoProcessualDAO, usuarioDAO, dataJudService);
        this.tarefaController = new TarefaController(
                tarefaDAO, processoDAO, usuarioDAO, notificacaoService);
        this.documentoController = new DocumentoController(
                documentoDAO, processoDAO, usuarioDAO, arquivoService, notificacaoService);

        // Segurança e Camada View
        FiltroAutenticacao filtroAutenticacao = new FiltroAutenticacao(
                autenticacaoController, segurancaService, appConfig);
        LoginView loginView = new LoginView(autenticacaoController, filtroAutenticacao, appConfig);
        PainelProcessosView painelProcessosView = new PainelProcessosView(processoController, notificacaoService);
        this.quadroTarefasView = new QuadroTarefasView(tarefaController, tarefaDAO, notificacaoService);
        DocumentoView documentoView = new DocumentoView(documentoController, notificacaoService);
        PainelInicialView painelInicialView = new PainelInicialView(usuarioDAO, processoDAO, notificacaoService);

        TemplateEngine templateEngine = configurarThymeleaf();

        this.javalin = Javalin.create(config -> {
            config.showJavalinBanner = false;
            config.fileRenderer(new JavalinThymeleaf(templateEngine));
            config.staticFiles.add("/static", Location.CLASSPATH);
            config.http.maxRequestSize = appConfig.getMaxUploadBytes() + (2L * 1024 * 1024);

            if (appConfig.isSslEnabled() && Files.exists(Paths.get(appConfig.getSslKeystorePath()))) {
                config.jetty.modifyServer(server -> {
                    SslContextFactory.Server sslContextFactory = new SslContextFactory.Server();
                    sslContextFactory.setKeyStorePath(appConfig.getSslKeystorePath());
                    sslContextFactory.setKeyStorePassword(appConfig.getSslKeystorePassword());
                    sslContextFactory.setIncludeProtocols("TLSv1.3", "TLSv1.2");
                    ServerConnector sslConnector = new ServerConnector(server, sslContextFactory);
                    sslConnector.setPort(appConfig.getSslPort());
                    server.addConnector(sslConnector);
                });
            }
        });

        this.javalin.before(filtroAutenticacao::aplicarCabecalhosSeguranca);
        this.javalin.before(filtroAutenticacao::verificarAcessoRotaProtegida);
        this.javalin.get("/health", ctx -> ctx.json(Map.of("status", "UP", "aplicacao", "Lawhub")));

        loginView.registrarRotas(this.javalin);
        painelProcessosView.registrarRotas(this.javalin);
        this.quadroTarefasView.registrarRotas(this.javalin);
        documentoView.registrarRotas(this.javalin);
        painelInicialView.registrarRotas(this.javalin);
    }

    private TemplateEngine configurarThymeleaf() {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("/");
        resolver.setSuffix("");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCharacterEncoding("UTF-8");
        resolver.setCacheable(false);

        TemplateEngine engine = new TemplateEngine();
        engine.setTemplateResolver(resolver);
        return engine;
    }

    public LawhubApp start(int port) {
        javalin.start(port);
        return this;
    }

    public int port() {
        return javalin.port();
    }

    public void stop() {
        quadroTarefasView.encerrarConexoesSse();
        javalin.stop();
    }

    public AppConfig getAppConfig() { return appConfig; }
    public DatabaseManager getDatabaseManager() { return databaseManager; }
    public UsuarioDAO getUsuarioDAO() { return usuarioDAO; }
    public SessaoAcessoDAO getSessaoAcessoDAO() { return sessaoAcessoDAO; }
    public ProcessoDAO getProcessoDAO() { return processoDAO; }
    public MovimentacaoProcessualDAO getMovimentacaoProcessualDAO() { return movimentacaoProcessualDAO; }
    public TarefaDAO getTarefaDAO() { return tarefaDAO; }
    public DocumentoDAO getDocumentoDAO() { return documentoDAO; }
    public NotificacaoDAO getNotificacaoDAO() { return notificacaoDAO; }
    public SegurancaService getSegurancaService() { return segurancaService; }
    public DataJudService getDataJudService() { return dataJudService; }
    public ArquivoService getArquivoService() { return arquivoService; }
    public NotificacaoService getNotificacaoService() { return notificacaoService; }
    public AutenticacaoController getAutenticacaoController() { return autenticacaoController; }
    public ProcessoController getProcessoController() { return processoController; }
    public TarefaController getTarefaController() { return tarefaController; }
    public DocumentoController getDocumentoController() { return documentoController; }
}
