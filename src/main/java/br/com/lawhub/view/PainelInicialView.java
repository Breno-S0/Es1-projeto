package br.com.lawhub.view;

import br.com.lawhub.dao.ProcessoDAO;
import br.com.lawhub.dao.UsuarioDAO;
import br.com.lawhub.model.Processo;
import br.com.lawhub.model.SessaoAcesso;
import br.com.lawhub.model.Usuario;
import br.com.lawhub.model.enums.StatusConta;
import br.com.lawhub.security.FiltroAutenticacao;
import br.com.lawhub.service.NotificacaoService;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Renderiza as telas iniciais coerentes para perfis cujas estórias completas
 * não pertencem ao escopo da Sprint 4 (Secretário e Administrador), bem como
 * operações compartilhadas de leitura de notificações.
 */
public class PainelInicialView {
    private final UsuarioDAO usuarioDAO;
    private final ProcessoDAO processoDAO;
    private final NotificacaoService notificacaoService;

    public PainelInicialView(UsuarioDAO usuarioDAO,
                             ProcessoDAO processoDAO,
                             NotificacaoService notificacaoService) {
        this.usuarioDAO = usuarioDAO;
        this.processoDAO = processoDAO;
        this.notificacaoService = notificacaoService;
    }

    public void registrarRotas(Javalin app) {
        app.get("/interno/secretaria", this::exibirPainelSecretaria);
        app.get("/admin/painel", this::exibirPainelAdministrador);
        app.post("/notificacoes/marcar-lidas", this::marcarNotificacoesComoLidas);
    }

    public void exibirPainelSecretaria(Context ctx) {
        Usuario usuario = FiltroAutenticacao.obterUsuario(ctx);
        SessaoAcesso sessao = FiltroAutenticacao.obterSessao(ctx);
        List<Processo> processosEmAndamento = processoDAO.listarTodosEmAndamento();
        long semAdvogado = processosEmAndamento.stream()
                .filter(p -> p.getAdvogadoResponsavelId() == null)
                .count();

        Map<String, Object> model = new HashMap<>();
        model.put("usuario", usuario);
        model.put("csrfToken", sessao.getCsrfToken());
        model.put("paginaAtiva", "secretaria");
        model.put("processos", processosEmAndamento);
        model.put("totalEmAndamento", processosEmAndamento.size());
        model.put("totalSemAdvogado", semAdvogado);
        model.put("notificacoes", notificacaoService.listarPorUsuario(usuario.getId(), 8));
        model.put("notificacoesNaoLidas", notificacaoService.contarNaoLidas(usuario.getId()));
        ctx.render("templates/painel-secretaria.html", model);
    }

    public void exibirPainelAdministrador(Context ctx) {
        Usuario usuario = FiltroAutenticacao.obterUsuario(ctx);
        SessaoAcesso sessao = FiltroAutenticacao.obterSessao(ctx);
        List<Usuario> usuarios = usuarioDAO.listarTodos();
        long totalAtivos = usuarios.stream().filter(u -> u.getStatusConta() == StatusConta.ATIVO).count();
        long totalBloqueadosOuInativos = usuarios.size() - totalAtivos;

        Map<String, Object> model = new HashMap<>();
        model.put("usuario", usuario);
        model.put("csrfToken", sessao.getCsrfToken());
        model.put("paginaAtiva", "admin");
        model.put("usuariosCadastrados", usuarios);
        model.put("totalUsuarios", usuarios.size());
        model.put("totalAtivos", totalAtivos);
        model.put("totalRestritos", totalBloqueadosOuInativos);
        model.put("notificacoes", notificacaoService.listarPorUsuario(usuario.getId(), 8));
        model.put("notificacoesNaoLidas", notificacaoService.contarNaoLidas(usuario.getId()));
        ctx.render("templates/painel-admin.html", model);
    }

    public void marcarNotificacoesComoLidas(Context ctx) {
        Usuario usuario = FiltroAutenticacao.obterUsuario(ctx);
        notificacaoService.marcarTodasComoLidas(usuario.getId());
        String referer = ctx.header("Referer");
        if ("XMLHttpRequest".equalsIgnoreCase(ctx.header("X-Requested-With"))
                || (ctx.header("Accept") != null && ctx.header("Accept").contains("application/json"))) {
            ctx.json(Map.of("ok", true));
            return;
        }
        ctx.redirect(referer != null && referer.startsWith("/") ? referer : "/", HttpStatus.SEE_OTHER);
    }
}
