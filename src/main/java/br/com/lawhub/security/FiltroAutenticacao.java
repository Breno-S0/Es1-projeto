package br.com.lawhub.security;

import br.com.lawhub.config.AppConfig;
import br.com.lawhub.controller.AutenticacaoController;
import br.com.lawhub.model.SessaoAcesso;
import br.com.lawhub.model.Usuario;
import br.com.lawhub.model.enums.TipoPerfil;
import br.com.lawhub.service.SegurancaService;
import io.javalin.http.Context;
import io.javalin.http.ForbiddenResponse;
import io.javalin.http.HandlerType;
import io.javalin.http.SameSite;
import io.javalin.http.Cookie;
import io.javalin.http.UnauthorizedResponse;

import java.util.Map;

public class FiltroAutenticacao {
    public static final String NOME_COOKIE_SESSAO = "LAWHUB_SESSION";
    public static final String ATTR_USUARIO = "usuarioAutenticado";
    public static final String ATTR_SESSAO = "sessaoAtual";

    private final AutenticacaoController autenticacaoController;
    private final SegurancaService segurancaService;
    private final AppConfig appConfig;

    public FiltroAutenticacao(AutenticacaoController autenticacaoController,
                              SegurancaService segurancaService,
                              AppConfig appConfig) {
        this.autenticacaoController = autenticacaoController;
        this.segurancaService = segurancaService;
        this.appConfig = appConfig;
    }

    public void aplicarCabecalhosSeguranca(Context ctx) {
        ctx.header("X-Content-Type-Options", "nosniff");
        ctx.header("X-Frame-Options", "DENY");
        ctx.header("Referrer-Policy", "strict-origin-when-cross-origin");
        if (appConfig.isSslEnabled()) {
            ctx.header("Strict-Transport-Security", "max-age=31536000; includeSubDomains");
        }
    }

    public void verificarAcessoRotaProtegida(Context ctx) {
        String path = ctx.path();
        if (isRotaPublica(path)) {
            return;
        }

        ctx.header("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0");

        String token = ctx.cookie(NOME_COOKIE_SESSAO);
        SessaoAcesso sessao = autenticacaoController.obterSessaoValida(token);
        Usuario usuario = autenticacaoController.obterUsuarioAutenticado(sessao);

        if (sessao == null || usuario == null) {
            limparCookieSessao(ctx);
            if (isRequisicaoApiOuSse(ctx)) {
                throw new UnauthorizedResponse("Sessão expirada ou não autenticada.");
            }
            ctx.redirect("/login", io.javalin.http.HttpStatus.SEE_OTHER);
            ctx.skipRemainingHandlers();
            return;
        }

        ctx.attribute(ATTR_SESSAO, sessao);
        ctx.attribute(ATTR_USUARIO, usuario);

        if (!possuiPermissaoParaRota(usuario.getTipoPerfil(), path)) {
            if (isRequisicaoApiOuSse(ctx)) {
                throw new ForbiddenResponse("Acesso negado: perfil sem permissão para este recurso.");
            }
            ctx.status(403);
            ctx.render("templates/erro-acesso.html", Map.of(
                    "usuario", usuario,
                    "csrfToken", sessao.getCsrfToken(),
                    "rotaPainel", autenticacaoController.determinarRotaPerfil(usuario.getTipoPerfil()),
                    "mensagem", "Seu perfil (" + usuario.getTipoPerfil().getDescricao()
                            + ") não possui permissão para acessar esta área."
            ));
            ctx.skipRemainingHandlers();
            return;
        }

        if (exigeValidacaoCsrf(ctx.method())) {
            String csrfRecebido = extrairTokenCsrf(ctx);
            if (!segurancaService.validarTokenCsrf(sessao, csrfRecebido)) {
                if (isRequisicaoApiOuSse(ctx)) {
                    throw new ForbiddenResponse("Token CSRF inválido ou ausente.");
                }
                ctx.status(403).result("Requisição bloqueada: Token CSRF inválido ou ausente.");
                ctx.skipRemainingHandlers();
            }
        }
    }

    public Cookie criarCookieSessao(String tokenSessao) {
        Cookie cookie = new Cookie(
                NOME_COOKIE_SESSAO,
                tokenSessao,
                "/",
                8 * 3600,
                appConfig.isSslEnabled(),
                0,
                true,
                null,
                null,
                SameSite.LAX
        );
        return cookie;
    }

    public void limparCookieSessao(Context ctx) {
        Cookie expirado = new Cookie(
                NOME_COOKIE_SESSAO,
                "",
                "/",
                0,
                appConfig.isSslEnabled(),
                0,
                true,
                null,
                null,
                SameSite.LAX
        );
        ctx.cookie(expirado);
    }

    public static Usuario obterUsuario(Context ctx) {
        Usuario u = ctx.attribute(ATTR_USUARIO);
        if (u == null) {
            throw new UnauthorizedResponse("Usuário não autenticado.");
        }
        return u;
    }

    public static SessaoAcesso obterSessao(Context ctx) {
        SessaoAcesso s = ctx.attribute(ATTR_SESSAO);
        if (s == null) {
            throw new UnauthorizedResponse("Sessão não encontrada.");
        }
        return s;
    }

    private boolean isRotaPublica(String path) {
        return path.equals("/")
                || path.equals("/login")
                || path.startsWith("/css/")
                || path.startsWith("/js/")
                || path.startsWith("/images/")
                || path.equals("/favicon.ico")
                || path.equals("/health");
    }

    private boolean possuiPermissaoParaRota(TipoPerfil perfil, String path) {
        if (path.equals("/logout") || path.startsWith("/notificacoes")) {
            return true;
        }
        if (path.startsWith("/cliente")) {
            return perfil == TipoPerfil.CLIENTE;
        }
        if (path.startsWith("/admin")) {
            return perfil == TipoPerfil.ADMINISTRADOR;
        }
        if (path.startsWith("/interno/secretaria")) {
            return perfil == TipoPerfil.SECRETARIO;
        }
        if (path.startsWith("/interno/processos")) {
            return perfil == TipoPerfil.ADVOGADO;
        }
        if (path.startsWith("/interno/tarefas")) {
            return perfil == TipoPerfil.ADVOGADO || perfil == TipoPerfil.ESTAGIARIO;
        }
        if (path.startsWith("/interno")) {
            return perfil.isEquipeInterna();
        }
        return false;
    }

    private boolean exigeValidacaoCsrf(HandlerType method) {
        return method == HandlerType.POST
                || method == HandlerType.PUT
                || method == HandlerType.PATCH
                || method == HandlerType.DELETE;
    }

    private String extrairTokenCsrf(Context ctx) {
        String headerToken = ctx.header("X-CSRF-Token");
        if (headerToken != null && !headerToken.isBlank()) {
            return headerToken;
        }
        return ctx.formParam("_csrf");
    }

    private boolean isRequisicaoApiOuSse(Context ctx) {
        String accept = ctx.header("Accept");
        String requestedWith = ctx.header("X-Requested-With");
        return ctx.path().contains("/api/")
                || ctx.path().endsWith("/eventos")
                || (accept != null && (accept.contains("application/json") || accept.contains("text/event-stream")))
                || "XMLHttpRequest".equalsIgnoreCase(requestedWith);
    }
}
