package br.com.lawhub.view;

import br.com.lawhub.controller.TarefaController;
import br.com.lawhub.dao.TarefaDAO;
import br.com.lawhub.dto.DadosFormularioDTO;
import br.com.lawhub.model.Processo;
import br.com.lawhub.model.SessaoAcesso;
import br.com.lawhub.model.Tarefa;
import br.com.lawhub.model.Usuario;
import br.com.lawhub.model.enums.StatusTarefa;
import br.com.lawhub.model.enums.TipoPerfil;
import br.com.lawhub.security.FiltroAutenticacao;
import br.com.lawhub.service.NotificacaoService;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.javalin.Javalin;
import io.javalin.http.BadRequestResponse;
import io.javalin.http.Context;
import io.javalin.http.ForbiddenResponse;
import io.javalin.http.sse.SseClient;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

public class QuadroTarefasView {
    private static final DateTimeFormatter FORMATADOR_DATA_BR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final TarefaController tarefaController;
    private final TarefaDAO tarefaDAO;
    private final NotificacaoService notificacaoService;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final List<ConexaoSseQuadro> clientesSse = new CopyOnWriteArrayList<>();

    public QuadroTarefasView(TarefaController tarefaController,
                             TarefaDAO tarefaDAO,
                             NotificacaoService notificacaoService) {
        this.tarefaController = tarefaController;
        this.tarefaDAO = tarefaDAO;
        this.notificacaoService = notificacaoService;
    }

    public void registrarRotas(Javalin app) {
        app.get("/interno/tarefas", this::acessarAmbienteGestao);
        app.get("/interno/tarefas/api/lista", this::listarTarefasJson);
        app.get("/interno/tarefas/api/equipe/{idProcesso}", this::obterEquipePorProcessoJson);
        app.post("/interno/tarefas/api/criar", this::criarTarefa);
        app.post("/interno/tarefas/api/{id}/status", this::alterarStatusTarefa);
        app.post("/interno/tarefas/api/{id}/editar", this::editarTarefa);
        app.sse("/interno/tarefas/eventos", this::registrarClienteTempoReal);
    }

    public void acessarAmbienteGestao(Context ctx) {
        Usuario usuario = FiltroAutenticacao.obterUsuario(ctx);
        SessaoAcesso sessao = FiltroAutenticacao.obterSessao(ctx);

        String termoBusca = ctx.queryParam("busca");
        String filtroProcessoId = ctx.queryParam("processoId");
        String filtroResponsavelId = ctx.queryParam("responsavelId");

        List<Tarefa> todasTarefas = tarefaController.carregarQuadroTarefas(usuario.getId());
        List<Tarefa> filtradas = aplicarFiltros(todasTarefas, termoBusca, filtroProcessoId, filtroResponsavelId);

        List<Tarefa> colAtribuida = filtradas.stream().filter(t -> t.getStatus() == StatusTarefa.ATRIBUIDA).toList();
        List<Tarefa> colEmAndamento = filtradas.stream().filter(t -> t.getStatus() == StatusTarefa.EM_ANDAMENTO).toList();
        List<Tarefa> colConcluida = filtradas.stream().filter(t -> t.getStatus() == StatusTarefa.CONCLUIDA).toList();

        boolean podeGerenciar = usuario.getTipoPerfil() == TipoPerfil.ADVOGADO;
        List<Processo> processosFormulario = List.of();
        List<Usuario> membrosEquipe = List.of();
        String membrosPorProcessoJson = "{}";

        if (podeGerenciar) {
            DadosFormularioDTO formDto = tarefaController.obterDadosFormularioTarefa(usuario.getId());
            processosFormulario = formDto.getProcessos();
            membrosEquipe = formDto.getMembrosEquipe();
            membrosPorProcessoJson = serializarMapaEquipe(formDto.getMembrosPorProcesso());
        } else {
            Map<Long, Processo> mapProcs = new LinkedHashMap<>();
            for (Tarefa t : todasTarefas) {
                mapProcs.putIfAbsent(t.getProcesso().getId(), t.getProcesso());
            }
            processosFormulario = new ArrayList<>(mapProcs.values());
        }

        Map<String, Object> model = new HashMap<>();
        model.put("usuario", usuario);
        model.put("csrfToken", sessao.getCsrfToken());
        model.put("paginaAtiva", "tarefas");
        model.put("podeCriarEditar", podeGerenciar);
        model.put("tarefasAtribuidas", colAtribuida);
        model.put("tarefasEmAndamento", colEmAndamento);
        model.put("tarefasConcluidas", colConcluida);
        model.put("totalPendentes", colAtribuida.size() + colEmAndamento.size());
        model.put("totalConcluidas", colConcluida.size());
        model.put("totalUrgentes", todasTarefas.stream()
                .filter(t -> "VERMELHO".equals(t.getNivelUrgenciaPrazo()))
                .count());
        model.put("processosDisponiveis", processosFormulario);
        model.put("membrosEquipe", membrosEquipe);
        model.put("membrosPorProcessoJson", membrosPorProcessoJson);
        model.put("statusOpcoes", StatusTarefa.values());
        model.put("termoBusca", termoBusca != null ? termoBusca : "");
        model.put("filtroProcessoId", filtroProcessoId != null ? filtroProcessoId : "");
        model.put("filtroResponsavelId", filtroResponsavelId != null ? filtroResponsavelId : "");
        model.put("notificacoes", notificacaoService.listarPorUsuario(usuario.getId(), 8));
        model.put("notificacoesNaoLidas", notificacaoService.contarNaoLidas(usuario.getId()));

        ctx.render("templates/tarefas.html", model);
    }

    public void listarTarefasJson(Context ctx) {
        Usuario usuario = FiltroAutenticacao.obterUsuario(ctx);
        List<Tarefa> tarefas = tarefaController.carregarQuadroTarefas(usuario.getId());
        ctx.json(tarefas.stream().map(this::converterTarefaMapa).toList());
    }

    public void obterEquipePorProcessoJson(Context ctx) {
        Usuario advogado = FiltroAutenticacao.obterUsuario(ctx);
        try {
            Long idProcesso = Long.parseLong(ctx.pathParam("idProcesso"));
            List<Usuario> membros = tarefaController.listarResponsaveisAutorizadosPorProcesso(advogado.getId(), idProcesso);
            ctx.json(membros.stream().map(this::converterUsuarioSimples).toList());
        } catch (NumberFormatException e) {
            throw new BadRequestResponse("Identificador de processo inválido.");
        } catch (SecurityException se) {
            throw new ForbiddenResponse(se.getMessage());
        }
    }

    public void criarTarefa(Context ctx) {
        Usuario criador = FiltroAutenticacao.obterUsuario(ctx);
        try {
            String titulo = ctx.formParam("titulo");
            String descricao = ctx.formParam("descricao");
            LocalDate dataLimite = lerDataObrigatoria(ctx.formParam("dataLimite"));
            Long idProcesso = lerLongObrigatorio(ctx.formParam("idProcesso"), "Selecione um processo válido.");
            Long idResponsavel = lerLongObrigatorio(ctx.formParam("idResponsavel"), "Selecione um responsável válido.");

            Tarefa criada = tarefaController.criarTarefa(
                    titulo, descricao, dataLimite, idProcesso, criador.getId(), idResponsavel);
            propagarEventoTempoReal("CRIADA", criada, null, null);
            ctx.status(201).json(Map.of(
                    "sucesso", true,
                    "mensagem", "Tarefa criada com sucesso na coluna Atribuída.",
                    "tarefa", converterTarefaMapa(criada)
            ));
        } catch (IllegalArgumentException e) {
            ctx.status(400).json(Map.of("sucesso", false, "mensagem", e.getMessage()));
        } catch (SecurityException se) {
            ctx.status(403).json(Map.of("sucesso", false, "mensagem", se.getMessage()));
        }
    }

    public void alterarStatusTarefa(Context ctx) {
        Usuario usuario = FiltroAutenticacao.obterUsuario(ctx);
        try {
            Long idTarefa = lerLongObrigatorio(ctx.pathParam("id"), "Tarefa inválida.");
            String novoStatusStr = ctx.formParam("status");
            if (novoStatusStr == null || novoStatusStr.isBlank()) {
                throw new IllegalArgumentException("Informe o novo status da tarefa.");
            }
            StatusTarefa novoStatus = StatusTarefa.valueOf(novoStatusStr.trim().toUpperCase(Locale.ROOT));
            Tarefa atualizada = tarefaController.alterarStatusTarefa(idTarefa, novoStatus, usuario.getId());
            propagarEventoTempoReal("STATUS_ALTERADO", atualizada, null, null);
            ctx.json(Map.of(
                    "sucesso", true,
                    "mensagem", "Status atualizado para " + atualizada.getStatus().getDescricao() + ".",
                    "tarefa", converterTarefaMapa(atualizada)
            ));
        } catch (IllegalArgumentException e) {
            ctx.status(400).json(Map.of("sucesso", false, "mensagem", e.getMessage()));
        } catch (SecurityException se) {
            ctx.status(403).json(Map.of("sucesso", false, "mensagem", se.getMessage()));
        }
    }

    public void editarTarefa(Context ctx) {
        Usuario editor = FiltroAutenticacao.obterUsuario(ctx);
        try {
            Long idTarefa = lerLongObrigatorio(ctx.pathParam("id"), "Tarefa inválida.");
            Tarefa antes = tarefaDAO.buscarPorId(idTarefa);
            Long respAnterior = antes != null && antes.getResponsavel() != null ? antes.getResponsavel().getId() : null;
            Long procAnterior = antes != null && antes.getProcesso() != null ? antes.getProcesso().getId() : null;

            String titulo = ctx.formParam("titulo");
            String descricao = ctx.formParam("descricao");
            LocalDate dataLimite = lerDataObrigatoria(ctx.formParam("dataLimite"));
            Long idProcesso = lerLongObrigatorio(ctx.formParam("idProcesso"), "Selecione um processo válido.");
            Long idResponsavel = lerLongObrigatorio(ctx.formParam("idResponsavel"), "Selecione um responsável válido.");

            Tarefa editada = tarefaController.editarTarefa(
                    idTarefa, titulo, descricao, dataLimite, idProcesso, idResponsavel, editor.getId());
            propagarEventoTempoReal("EDITADA", editada, respAnterior, procAnterior);
            ctx.json(Map.of(
                    "sucesso", true,
                    "mensagem", "Tarefa atualizada com sucesso.",
                    "tarefa", converterTarefaMapa(editada)
            ));
        } catch (IllegalArgumentException e) {
            ctx.status(400).json(Map.of("sucesso", false, "mensagem", e.getMessage()));
        } catch (SecurityException se) {
            ctx.status(403).json(Map.of("sucesso", false, "mensagem", se.getMessage()));
        }
    }

    public void registrarClienteTempoReal(SseClient client) {
        Usuario usuario = FiltroAutenticacao.obterUsuario(client.ctx());
        ConexaoSseQuadro registro = new ConexaoSseQuadro(client, usuario.getId(), usuario.getTipoPerfil());
        client.keepAlive();
        client.onClose(() -> clientesSse.remove(registro));
        clientesSse.add(registro);
        client.sendEvent("conectado", "{\"status\":\"ativo\"}");
    }

    public void encerrarConexoesSse() {
        for (ConexaoSseQuadro conexao : clientesSse) {
            try {
                conexao.client.close();
            } catch (Exception ignored) {
            }
        }
        clientesSse.clear();
    }

    private void propagarEventoTempoReal(String tipoAcao, Tarefa tarefa,
                                         Long idResponsavelAnterior, Long idProcessoAnterior) {
        for (ConexaoSseQuadro conexao : clientesSse) {
            try {
                if (tarefaController.usuarioPodeVisualizarEventoTarefa(
                        conexao.usuarioId, conexao.perfil, tarefa, idResponsavelAnterior, idProcessoAnterior)) {
                    boolean permaneceVisivel = conexao.perfil == TipoPerfil.ADVOGADO
                            || (tarefa.getResponsavel() != null && conexao.usuarioId.equals(tarefa.getResponsavel().getId()));
                    Map<String, Object> payload = new HashMap<>();
                    payload.put("acao", tipoAcao);
                    payload.put("visivelNoQuadro", permaneceVisivel);
                    payload.put("tarefaId", tarefa.getId());
                    if (permaneceVisivel) {
                        payload.put("tarefa", converterTarefaMapa(tarefa));
                    }
                    conexao.client.sendEvent("tarefa-atualizada", objectMapper.writeValueAsString(payload));
                }
            } catch (Exception e) {
                clientesSse.remove(conexao);
            }
        }
    }

    private List<Tarefa> aplicarFiltros(List<Tarefa> base, String busca, String procIdStr, String respIdStr) {
        return base.stream()
                .filter(t -> {
                    if (busca == null || busca.isBlank()) {
                        return true;
                    }
                    String q = busca.trim().toLowerCase(Locale.ROOT);
                    return t.getTitulo().toLowerCase(Locale.ROOT).contains(q)
                            || t.getDescricao().toLowerCase(Locale.ROOT).contains(q)
                            || t.getProcesso().getNumeroCNJ().toLowerCase(Locale.ROOT).contains(q)
                            || t.getProcesso().getTitulo().toLowerCase(Locale.ROOT).contains(q);
                })
                .filter(t -> {
                    if (procIdStr == null || procIdStr.isBlank()) {
                        return true;
                    }
                    return String.valueOf(t.getProcesso().getId()).equals(procIdStr.trim());
                })
                .filter(t -> {
                    if (respIdStr == null || respIdStr.isBlank()) {
                        return true;
                    }
                    return String.valueOf(t.getResponsavel().getId()).equals(respIdStr.trim());
                })
                .toList();
    }

    private Map<String, Object> converterTarefaMapa(Tarefa t) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", t.getId());
        m.put("titulo", t.getTitulo());
        m.put("descricao", t.getDescricao());
        m.put("statusCodigo", t.getStatus().name());
        m.put("statusDescricao", t.getStatus().getDescricao());
        m.put("dataLimiteIso", t.getDataLimite().toString());
        m.put("dataLimiteFormatada", t.getDataLimite().format(FORMATADOR_DATA_BR));
        m.put("urgencia", t.getNivelUrgenciaPrazo());
        m.put("vencida", t.isPrazoVencido());
        m.put("processoId", t.getProcesso().getId());
        m.put("processoCNJ", t.getProcesso().getNumeroCNJ());
        m.put("processoTitulo", t.getProcesso().getTitulo());
        m.put("criadorId", t.getCriador().getId());
        m.put("criadorNome", t.getCriador().getNome());
        m.put("responsavelId", t.getResponsavel().getId());
        m.put("responsavelNome", t.getResponsavel().getNome());
        m.put("responsavelPerfil", t.getResponsavel().getTipoPerfil().getDescricao());
        m.put("responsavelIniciais", t.getResponsavel().getIniciais());
        return m;
    }

    private Map<String, Object> converterUsuarioSimples(Usuario u) {
        return Map.of(
                "id", u.getId(),
                "nome", u.getNome(),
                "perfil", u.getTipoPerfil().getDescricao()
        );
    }

    private String serializarMapaEquipe(Map<Long, List<Usuario>> mapa) {
        try {
            Map<String, List<Map<String, Object>>> convert = new LinkedHashMap<>();
            for (Map.Entry<Long, List<Usuario>> entry : mapa.entrySet()) {
                convert.put(String.valueOf(entry.getKey()),
                        entry.getValue().stream().map(this::converterUsuarioSimples).toList());
            }
            return objectMapper.writeValueAsString(convert);
        } catch (Exception e) {
            return "{}";
        }
    }

    private LocalDate lerDataObrigatoria(String valor) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException("O campo Data limite é obrigatório.");
        }
        try {
            return LocalDate.parse(valor.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Formato de data limite inválido.");
        }
    }

    private Long lerLongObrigatorio(String valor, String msgErro) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(msgErro);
        }
        try {
            return Long.parseLong(valor.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(msgErro);
        }
    }

    private record ConexaoSseQuadro(SseClient client, Long usuarioId, TipoPerfil perfil) {
    }
}