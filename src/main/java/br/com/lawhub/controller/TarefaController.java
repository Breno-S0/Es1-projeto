package br.com.lawhub.controller;

import br.com.lawhub.dao.ProcessoDAO;
import br.com.lawhub.dao.TarefaDAO;
import br.com.lawhub.dao.UsuarioDAO;
import br.com.lawhub.model.Processo;
import br.com.lawhub.model.StatusTarefa;
import br.com.lawhub.model.Tarefa;
import br.com.lawhub.model.Usuario;
import br.com.lawhub.service.NotificacaoService;

import java.time.LocalDate;
import java.util.List;

public class TarefaController {
    private final TarefaDAO tarefaDAO;
    private final ProcessoDAO processoDAO;
    private final UsuarioDAO usuarioDAO;
    private final NotificacaoService notificacaoService;

    public TarefaController(TarefaDAO tarefaDAO, ProcessoDAO processoDAO,
                            UsuarioDAO usuarioDAO, NotificacaoService notificacaoService) {
        this.tarefaDAO = tarefaDAO;
        this.processoDAO = processoDAO;
        this.usuarioDAO = usuarioDAO;
        this.notificacaoService = notificacaoService;
    }

    public List<Tarefa> carregarQuadroTarefas(Long idAdvogado) {
        validarId(idAdvogado, "idAdvogado");
        return tarefaDAO.buscarPorEquipeAdvogado(idAdvogado);
    }

    public List<Processo> listarProcessosDisponiveis(Long idAdvogado) {
        validarId(idAdvogado, "idAdvogado");
        return processoDAO.buscarPorAdvogado(idAdvogado);
    }

    public List<Usuario> listarEquipeProcesso(Long idProcesso) {
        validarId(idProcesso, "idProcesso");
        return usuarioDAO.buscarEquipePorProcesso(idProcesso);
    }

    public Tarefa criarTarefa(String titulo, String descricao, LocalDate dataLimite,
                              Long idProcesso, Long idCriador, Long idResponsavel) {
        if (titulo == null || titulo.isBlank()) {
            throw new IllegalArgumentException("Titulo da tarefa e obrigatorio.");
        }
        
        if (dataLimite == null) {
            throw new IllegalArgumentException("Data limite e obrigatoria.");
        }
        if (dataLimite.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Data limite nao pode ser anterior a data atual.");
        }

        validarId(idProcesso, "idProcesso");
        validarId(idCriador, "idCriador");
        validarId(idResponsavel, "idResponsavel");

        Processo processo = processoDAO.buscarPorId(idProcesso)
            .orElseThrow(() -> new IllegalArgumentException("Processo nao encontrado: " + idProcesso));

        if (!processo.isStatusAtivo()) {
            throw new IllegalStateException("Nao e possivel vincular tarefa a processo inativo.");
        }

        Usuario responsavel = usuarioDAO.buscarPorId(idResponsavel)
            .orElseThrow(() -> new IllegalArgumentException("Responsavel nao encontrado: " + idResponsavel));

        if (!responsavel.isAtivo()) {
            throw new IllegalStateException("Responsavel inativo nao pode receber tarefas.");
        }

        if (!usuarioDAO.possuiAcessoProcesso(idResponsavel, idProcesso)) {
            throw new IllegalArgumentException("Responsavel nao possui acesso ao processo informado (RN-3).");
        }

        Tarefa tarefa = new Tarefa(
            null,
            titulo.trim(),
            descricao == null ? "" : descricao.trim(),
            StatusTarefa.ATRIBUIDA,
            dataLimite,
            idProcesso,
            idCriador,
            idResponsavel
        );

        Tarefa criada = tarefaDAO.criar(tarefa);
        notificacaoService.notificarNovaTarefa(responsavel, criada);
        return criada;
    }

    public Tarefa alterarStatusTarefa(Long idTarefa, StatusTarefa novoStatus) {
        validarId(idTarefa, "idTarefa");
        if (novoStatus == null) {
            throw new IllegalArgumentException("Novo status e obrigatorio.");
        }

        Tarefa tarefa = tarefaDAO.buscarPorId(idTarefa)
            .orElseThrow(() -> new IllegalArgumentException("Tarefa nao encontrada: " + idTarefa));

        tarefaDAO.atualizarStatus(idTarefa, novoStatus);
        tarefa.setStatus(novoStatus);

        List<Usuario> equipe = usuarioDAO.buscarEquipePorProcesso(tarefa.getProcessoId());
        notificacaoService.notificarAtualizacaoStatus(equipe, tarefa);
        return tarefa;
    }

    public Tarefa editarTarefa(Long idTarefa, String novaDescricao, LocalDate novaDataLimite, Long idProcesso) {
        validarId(idTarefa, "idTarefa");

        if (novaDataLimite == null) {
            throw new IllegalArgumentException("Nova data limite e obrigatoria.");
        }
        if (novaDataLimite.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Nova data limite nao pode ser anterior a data atual.");
        }

        validarId(idProcesso, "idProcesso");

        Tarefa tarefa = tarefaDAO.buscarPorId(idTarefa)
            .orElseThrow(() -> new IllegalArgumentException("Tarefa nao encontrada: " + idTarefa));

        Processo processo = processoDAO.buscarPorId(idProcesso)
            .orElseThrow(() -> new IllegalArgumentException("Processo nao encontrado: " + idProcesso));

        if (!processo.isStatusAtivo()) {
            throw new IllegalStateException("Processo alvo esta inativo.");
        }

        if (!usuarioDAO.possuiAcessoProcesso(tarefa.getResponsavelId(), idProcesso)) {
            throw new IllegalStateException("Responsavel atual da tarefa nao tem acesso ao processo " + idProcesso);
        }

        String descTratada = novaDescricao == null ? "" : novaDescricao.trim();
        tarefaDAO.atualizarDados(idTarefa, descTratada, novaDataLimite, idProcesso);

        tarefa.setDescricao(descTratada);
        tarefa.setDataLimite(novaDataLimite);
        tarefa.setProcessoId(idProcesso);
        return tarefa;
    }

    private void validarId(Long id, String campo) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("Campo invalido: " + campo);
        }
    }
}