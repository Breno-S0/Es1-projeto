package br.com.lawhub.view;

import br.com.lawhub.config.AppConfig;
import br.com.lawhub.controller.AutenticacaoController;
import br.com.lawhub.dto.ResultadoLoginDTO;
import br.com.lawhub.model.SessaoAcesso;
import br.com.lawhub.model.Usuario;
import br.com.lawhub.security.FiltroAutenticacao;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;

import java.util.HashMap;
import java.util.Map;

public class LoginView {
    private final AutenticacaoController autenticacaoController;
    private final FiltroAutenticacao filtroAutenticacao;
    private final AppConfig appConfig;

    public LoginView(AutenticacaoController autenticacaoController,
                     FiltroAutenticacao filtroAutenticacao,
                     AppConfig appConfig) {
        this.autenticacaoController = autenticacaoController;
        this.filtroAutenticacao = filtroAutenticacao;
        this.appConfig = appConfig;
    }

    public void registrarRotas(Javalin app) {
        app.get("/", this::redirecionarRaiz);
        app.get("/login", this::acessarPaginaLogin);
        app.post("/login", this::submeterCredenciais);
        app.post("/logout", this::realizarLogout);
    }

    public void redirecionarRaiz(Context ctx) {
        Usuario autenticado = verificarSessaoExistente(ctx);
        if (autenticado != null) {
            ctx.redirect(autenticacaoController.determinarRotaPerfil(autenticado.getTipoPerfil()), HttpStatus.SEE_OTHER);
        } else {
            ctx.redirect("/login", HttpStatus.SEE_OTHER);
        }
    }

    public void acessarPaginaLogin(Context ctx) {
        Usuario autenticado = verificarSessaoExistente(ctx);
        if (autenticado != null) {
            ctx.redirect(autenticacaoController.determinarRotaPerfil(autenticado.getTipoPerfil()), HttpStatus.SEE_OTHER);
            return;
        }
        Map<String, Object> model = criarModeloPadrao("", false, false, null, false);
        if ("1".equals(ctx.queryParam("logout"))) {
            model.put("mensagemSucesso", "Sessão encerrada com segurança.");
        }
        ctx.render("templates/login.html", model);
    }

    public void submeterCredenciais(Context ctx) {
        String identificador = ctx.formParam("identificador");
        String senha = ctx.formParam("senha");

        ResultadoLoginDTO resultado = autenticacaoController.autenticarUsuario(identificador, senha);
        if (resultado.isAutenticado()) {
            ctx.cookie(filtroAutenticacao.criarCookieSessao(resultado.getTokenSessao()));
            redirecionarPainel(ctx, resultado.getRotaDestino());
            return;
        }

        if (resultado.isErroIdentificadorVazio() || resultado.isErroSenhaVazia()) {
            ctx.status(HttpStatus.BAD_REQUEST);
        } else if (resultado.isContaBloqueada()) {
            ctx.status(HttpStatus.FORBIDDEN);
        } else {
            ctx.status(HttpStatus.UNAUTHORIZED);
        }

        exibirMensagemErro(ctx, identificador, resultado);
    }

    public void redirecionarPainel(Context ctx, String rota) {
        ctx.redirect(rota, HttpStatus.SEE_OTHER);
    }

    public void exibirMensagemErro(Context ctx, String identificadorInformado, ResultadoLoginDTO resultado) {
        Map<String, Object> model = criarModeloPadrao(
                identificadorInformado != null ? identificadorInformado.trim() : "",
                resultado.isErroIdentificadorVazio(),
                resultado.isErroSenhaVazia(),
                resultado.getMensagemErro(),
                resultado.isContaBloqueada()
        );
        ctx.render("templates/login.html", model);
    }

    public void realizarLogout(Context ctx) {
        SessaoAcesso sessao = FiltroAutenticacao.obterSessao(ctx);
        autenticacaoController.encerrarSessao(sessao.getToken());
        filtroAutenticacao.limparCookieSessao(ctx);
        ctx.redirect("/login?logout=1", HttpStatus.SEE_OTHER);
    }

    private Usuario verificarSessaoExistente(Context ctx) {
        String token = ctx.cookie(FiltroAutenticacao.NOME_COOKIE_SESSAO);
        SessaoAcesso sessao = autenticacaoController.obterSessaoValida(token);
        return autenticacaoController.obterUsuarioAutenticado(sessao);
    }

    private Map<String, Object> criarModeloPadrao(String identificador,
                                                  boolean erroIdentificadorVazio,
                                                  boolean erroSenhaVazia,
                                                  String mensagemErro,
                                                  boolean contaBloqueada) {
        Map<String, Object> model = new HashMap<>();
        model.put("identificador", identificador);
        model.put("erroIdentificadorVazio", erroIdentificadorVazio);
        model.put("erroSenhaVazia", erroSenhaVazia);
        model.put("mensagemErro", mensagemErro);
        model.put("contaBloqueada", contaBloqueada);
        model.put("sslAtivo", appConfig.isSslEnabled());
        return model;
    }
}
