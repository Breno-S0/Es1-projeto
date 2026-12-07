package br.com.lawhub.view;

import br.com.lawhub.controller.ProcessoController;
import br.com.lawhub.dto.ResultadoSincronizacaoDTO;
import br.com.lawhub.model.MovimentacaoProcessual;
import br.com.lawhub.model.Processo;
import br.com.lawhub.model.SessaoAcesso;
import br.com.lawhub.model.Usuario;
import br.com.lawhub.model.enums.FaseProcesso;
import br.com.lawhub.model.enums.ModoDataJud;
import br.com.lawhub.security.FiltroAutenticacao;
import br.com.lawhub.service.NotificacaoService;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.ForbiddenResponse;
import io.javalin.http.NotFoundResponse;

import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PainelProcessosView {
    private static final DateTimeFormatter FORMATADOR_DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final ProcessoController processoController;
    private final NotificacaoService notificacaoService;

    public PainelProcessosView(ProcessoController processoController, NotificacaoService notificacaoService) {
        this.processoController = processoController;
        this.notificacaoService = notificacaoService;
    }

    public void registrarRotas(Javalin app) {
        app.get("/interno/processos", this::acessarAreaProcessos);
        app.get("/interno/processos/api/{id}", this::selecionarProcessoJson);
    }

    public void acessarAreaProcessos(Context ctx) {
        Usuario advogado = FiltroAutenticacao.obterUsuario(ctx);
        SessaoAcesso sessao = FiltroAutenticacao.obterSessao(ctx);

        String filtroFase = ctx.queryParam("fase");
        String termoBusca = ctx.queryParam("busca");
        String idSelecionadoParam = ctx.queryParam("processoId");
        boolean simularFalha = "1".equals(ctx.queryParam("simularFalhaDataJud"));

        List<Processo> processosEmAndamento = processoController.listarProcessosAdvogado(advogado.getId());
        ResultadoSincronizacaoDTO resultadoSync = processoController.sincronizarMovimentacoesDetalhado(
                processosEmAndamento, simularFalha);

        List<Processo> processosExibidos = processoController.listarProcessosFiltrados(
                advogado.getId(), filtroFase, termoBusca);

        Processo processoSelecionado = null;
        List<MovimentacaoProcessual> movimentacoes = List.of();
        String erroAcessoDetalhe = null;

        if (idSelecionadoParam != null && !idSelecionadoParam.isBlank()) {
            try {
                Long idProc = Long.parseLong(idSelecionadoParam.trim());
                processoSelecionado = processoController.obterDetalhesProcesso(idProc, advogado.getId());
                if (processoSelecionado != null) {
                    movimentacoes = processoController.obterMovimentacoesProcesso(idProc, advogado.getId());
                }
            } catch (NumberFormatException ignored) {
                erroAcessoDetalhe = "Identificador de processo inválido.";
            } catch (SecurityException se) {
                ctx.status(403);
                erroAcessoDetalhe = se.getMessage();
            }
        } else if (!processosExibidos.isEmpty()) {
            processoSelecionado = processosExibidos.get(0);
            movimentacoes = processoController.obterMovimentacoesProcesso(processoSelecionado.getId(), advogado.getId());
        }

        boolean dadosDesatualizados = !resultadoSync.isSincronizado()
                || processosEmAndamento.stream().anyMatch(Processo::isSincronizacaoDesatualizada);

        Map<String, Object> model = new HashMap<>();
        model.put("usuario", advogado);
        model.put("csrfToken", sessao.getCsrfToken());
        model.put("paginaAtiva", "processos");
        model.put("processos", processosExibidos);
        model.put("semProcessosEmAndamento", processosEmAndamento.isEmpty());
        model.put("mensagemListaVazia", "Não há processos em andamento para exibir.");
        model.put("processoSelecionado", processoSelecionado);
        model.put("movimentacoes", movimentacoes);
        model.put("fasesDisponiveis", FaseProcesso.values());
        model.put("filtroFase", filtroFase != null ? filtroFase : "EM_ANDAMENTO");
        model.put("termoBusca", termoBusca != null ? termoBusca : "");
        model.put("sincronizadoComSucesso", resultadoSync.isSincronizado());
        model.put("dadosDesatualizados", dadosDesatualizados);
        model.put("avisoSincronizacao", resultadoSync.getMensagemAviso());
        model.put("modoDataJud", resultadoSync.getModoUtilizado());
        model.put("modoSimuladoAtivo", resultadoSync.getModoUtilizado() == ModoDataJud.SIMULADO);
        model.put("simularFalhaAtivo", simularFalha);
        model.put("erroAcessoDetalhe", erroAcessoDetalhe);

        // Indicadores reais do banco para os cartões superiores
        model.put("totalEmAndamento", processosEmAndamento.size());
        model.put("totalFaseInstrutoriaOuDecisoria", processosEmAndamento.stream()
                .filter(p -> p.getFaseAtual() == FaseProcesso.INSTRUTORIA || p.getFaseAtual() == FaseProcesso.DECISORIA)
                .count());
        model.put("totalFaseExecucaoOuRecursal", processosEmAndamento.stream()
                .filter(p -> p.getFaseAtual() == FaseProcesso.EXECUCAO || p.getFaseAtual() == FaseProcesso.RECURSAL)
                .count());

        model.put("notificacoes", notificacaoService.listarPorUsuario(advogado.getId(), 8));
        model.put("notificacoesNaoLidas", notificacaoService.contarNaoLidas(advogado.getId()));

        ctx.render("templates/processos.html", model);
    }

    public void selecionarProcessoJson(Context ctx) {
        Usuario advogado = FiltroAutenticacao.obterUsuario(ctx);
        Long idProcesso;
        try {
            idProcesso = Long.parseLong(ctx.pathParam("id"));
        } catch (NumberFormatException e) {
            throw new NotFoundResponse("Processo inválido.");
        }
        try {
            Processo processo = processoController.obterDetalhesProcesso(idProcesso, advogado.getId());
            if (processo == null) {
                throw new NotFoundResponse("Processo não encontrado.");
            }
            List<MovimentacaoProcessual> movimentacoes = processoController.obterMovimentacoesProcesso(
                    idProcesso, advogado.getId());

            List<Map<String, Object>> movsJson = movimentacoes.stream().map(m -> {
                Map<String, Object> item = new HashMap<>();
                item.put("id", m.getId());
                item.put("codigoMovimento", m.getCodigoMovimento());
                item.put("dataHoraFormatada", m.getDataHora().format(FORMATADOR_DATA_HORA));
                item.put("descricao", m.getDescricao());
                item.put("faseCodigo", m.getFaseAssociada().name());
                item.put("faseDescricao", m.getFaseAssociada().getDescricao());
                item.put("origem", m.getOrigem());
                return item;
            }).toList();

            Map<String, Object> resposta = new HashMap<>();
            resposta.put("id", processo.getId());
            resposta.put("numeroCNJ", processo.getNumeroCNJ());
            resposta.put("titulo", processo.getTitulo());
            resposta.put("descricao", processo.getDescricao());
            resposta.put("tribunal", processo.getTribunal());
            resposta.put("classeProcessual", processo.getClasseProcessual());
            resposta.put("faseCodigo", processo.getFaseAtual().name());
            resposta.put("faseDescricao", processo.getFaseAtual().getDescricao());
            resposta.put("emAndamento", processo.isEmAndamento());
            resposta.put("clienteNome", processo.getClienteNome());
            resposta.put("advogadoResponsavelNome", processo.getAdvogadoResponsavelNome());
            resposta.put("ultimaSincronizacao", processo.getUltimaAtualizacaoDataJud() != null
                    ? processo.getUltimaAtualizacaoDataJud().format(FORMATADOR_DATA_HORA) : "Nunca sincronizado");
            resposta.put("desatualizado", processo.isSincronizacaoDesatualizada());
            resposta.put("movimentacoes", movsJson);
            ctx.json(resposta);
        } catch (SecurityException se) {
            throw new ForbiddenResponse(se.getMessage());
        }
    }
}
