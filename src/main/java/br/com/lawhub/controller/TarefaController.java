package br.com.lawhub.controller;

import br.com.lawhub.dao.ProcessoDAO;
import br.com.lawhub.dao.TarefaDAO;
import br.com.lawhub.dao.UsuarioDAO;
import br.com.lawhub.dto.DadosFormularioDTO;
import br.com.lawhub.model.Processo;
import br.com.lawhub.model.Tarefa;
import br.com.lawhub.model.Usuario;
import br.com.lawhub.model.enums.StatusTarefa;
import br.com.lawhub.model.enums.TipoPerfil;
import br.com.lawhub.service.NotificacaoService;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class TarefaController {
    private final TarefaDAO tarefaDAO;
    private final ProcessoDAO processoDAO;
    private final UsuarioDAO usuarioDAO;
    private final NotificacaoService notificacaoService;

    public TarefaController(TarefaDAO tarefaDAO,
                            ProcessoDAO processoDAO,
                            UsuarioDAO usuarioDAO,
                            NotificacaoService notificacaoService) {
        this.tarefaDAO = tarefaDAO;
        this.processoDAO = processoDAO;
        this.usuarioDAO = usuarioDAO;
        this.notificacaoService = notificacaoService;
    }

    public List<Tarefa> carregarQuadroTarefas(Long idUsuario) {
        Usuario usuario = obterUsuarioAtivo(idUsuario);
        if (usuario.getTipoPerfil() == TipoPerfil.ADVOGADO) {
            return tarefaDAO.buscarPorEquipeAdvogado(idUsuario);
        }
        if (usuario.getTipoPerfil() == TipoPerfil.ESTAGIARIO) {
            return tarefaDAO.buscarPorResponsavel(idUsuario);
        }
        throw new SecurityException("Perfil não autorizado para acessar o quadro de tarefas.");
    }

    public DadosFormularioDTO obterDadosFormularioTarefa(Long idAdvogado) {
        validarAdvogado(idAdvogado);
        List<Processo> processos = processoDAO.buscarPorAdvogado(idAdvogado);
        Map<Long, List<Usuario>> membrosPorProcesso = new LinkedHashMap<>();
        Map<Long, Usuario> todosMembrosMap = new LinkedHashMap<>();

        for (Processo processo : processos) {
            List<Usuario> equipe = processoDAO.obterMembrosEquipe(processo.getId());
            membrosPorProcesso.put(processo.getId(), equipe);
            for (Usuario m : equipe) {
                todosMembrosMap.putIfAbsent(m.getId(), m);
            }
        }
        return new DadosFormularioDTO(processos, List.copyOf(todosMembrosMap.values()), membrosPorProcesso);
    }

    public List<Usuario> listarResponsaveisAutorizadosPorProcesso(Long idAdvogado, Long idProcesso) {
        validarAdvogado(idAdvogado);
        if (!processoDAO.possuiAcessoAdvogado(idProcesso, idAdvogado)) {
            throw new SecurityException("Acesso negado ao processo selecionado.");
        }
        return processoDAO.obterMembrosEquipe(idProcesso);
    }

    public Tarefa criarTarefa(String titulo, String desc, LocalDate limite,
                              Long idProc, Long idCriador, Long idResp) {
        Usuario criador = validarAdvogado(idCriador);
        validarCamposTextoEData(titulo, desc, limite, idProc, idResp);

        Processo processo = validarProcessoDaEquipeAdvogado(idProc, idCriador);
        Usuario responsavel = validarResponsavelAutorizadoNoProcesso(idResp, idProc);

        Tarefa nova = Tarefa.criar(titulo, desc, limite, processo, criador, responsavel);
        if (!nova.validarDadosObrigatorios()) {
            throw new IllegalArgumentException("Preencha todos os campos obrigatórios da tarefa.");
        }

        Tarefa persistida = tarefaDAO.salvar(nova);
        notificacaoService.notificarNovaTarefa(responsavel, persistida);
        return persistida;
    }

    public Tarefa alterarStatusTarefa(Long idTarefa, StatusTarefa novoStatus, Long idUsuarioSolicitante) {
        if (idTarefa == null || novoStatus == null) {
            throw new IllegalArgumentException("Tarefa e novo status são obrigatórios.");
        }
        Usuario solicitante = obterUsuarioAtivo(idUsuarioSolicitante);
        Tarefa existente = tarefaDAO.buscarPorId(idTarefa);
        if (existente == null) {
            throw new IllegalArgumentException("Tarefa não encontrada.");
        }

        Long idProcesso = existente.getProcesso().getId();
        boolean autorizado = false;
        if (solicitante.getTipoPerfil() == TipoPerfil.ADVOGADO) {
            autorizado = processoDAO.possuiAcessoAdvogado(idProcesso, solicitante.getId());
        } else if (solicitante.getTipoPerfil() == TipoPerfil.ESTAGIARIO) {
            autorizado = existente.getResponsavel() != null
                    && solicitante.getId().equals(existente.getResponsavel().getId());
        }
        if (!autorizado) {
            throw new SecurityException("Você não possui permissão para alterar o status desta tarefa.");
        }

        existente.atualizarStatus(novoStatus);
        Tarefa atualizada = tarefaDAO.atualizarStatus(idTarefa, novoStatus);

        List<Usuario> equipe = processoDAO.obterMembrosEquipe(idProcesso);
        notificacaoService.notificarAtualizacaoStatus(equipe, atualizada);
        return atualizada;
    }

    public Tarefa editarTarefa(Long idTarefa, String novoTitulo, String novaDesc,
                               LocalDate novaDataLimite, Long idProcesso,
                               Long idResponsavel, Long idAdvogadoEditor) {
        validarAdvogado(idAdvogadoEditor);
        if (idTarefa == null) {
            throw new IllegalArgumentException("Identificador da tarefa é obrigatório.");
        }
        Tarefa existente = tarefaDAO.buscarPorId(idTarefa);
        if (existente == null) {
            throw new IllegalArgumentException("Tarefa não encontrada.");
        }
        if (!processoDAO.possuiAcessoAdvogado(existente.getProcesso().getId(), idAdvogadoEditor)) {
            throw new SecurityException("Você não possui permissão para editar tarefas deste processo.");
        }

        validarCamposTextoEData(novoTitulo, novaDesc, novaDataLimite, idProcesso, idResponsavel);
        Processo novoProcesso = validarProcessoDaEquipeAdvogado(idProcesso, idAdvogadoEditor);
        Usuario novoResponsavel = validarResponsavelAutorizadoNoProcesso(idResponsavel, idProcesso);

        Long respAnteriorId = existente.getResponsavel() != null ? existente.getResponsavel().getId() : null;
        existente.atualizarDados(novoTitulo, novaDesc, novaDataLimite, novoProcesso, novoResponsavel);
        if (!existente.validarDadosObrigatorios()) {
            throw new IllegalArgumentException("Dados obrigatórios inválidos na edição da tarefa.");
        }

        Tarefa atualizada = tarefaDAO.atualizar(existente);
        if (!novoResponsavel.getId().equals(respAnteriorId)) {
            notificacaoService.notificarNovaTarefa(novoResponsavel, atualizada);
        } else {
            notificacaoService.notificarEdicaoTarefa(novoResponsavel, atualizada);
        }
        return atualizada;
    }

    public boolean usuarioPodeVisualizarEventoTarefa(Long idUsuario, TipoPerfil perfil,
                                                     Tarefa tarefa, Long idResponsavelAnterior,
                                                     Long idProcessoAnterior) {
        if (perfil == TipoPerfil.ADVOGADO) {
            return processoDAO.possuiAcessoAdvogado(tarefa.getProcesso().getId(), idUsuario)
                    || (idProcessoAnterior != null && processoDAO.possuiAcessoAdvogado(idProcessoAnterior, idUsuario));
        }
        if (perfil == TipoPerfil.ESTAGIARIO) {
            return (tarefa.getResponsavel() != null && idUsuario.equals(tarefa.getResponsavel().getId()))
                    || (idResponsavelAnterior != null && idUsuario.equals(idResponsavelAnterior));
        }
        return false;
    }

    public Set<Long> listarProcessosVisiveisNoQuadro(List<Tarefa> tarefas, List<Processo> processosAdvogado) {
        Set<Long> ids = new LinkedHashSet<>();
        if (processosAdvogado != null) {
            processosAdvogado.forEach(p -> ids.add(p.getId()));
        }
        if (tarefas != null) {
            tarefas.forEach(t -> ids.add(t.getProcesso().getId()));
        }
        return ids;
    }

    private void validarCamposTextoEData(String titulo, String desc, LocalDate limite, Long idProc, Long idResp) {
        if (titulo == null || titulo.trim().isEmpty()) {
            throw new IllegalArgumentException("O campo Título é obrigatório.");
        }
        if (desc == null || desc.trim().isEmpty()) {
            throw new IllegalArgumentException("O campo Descrição é obrigatório.");
        }
        if (limite == null) {
            throw new IllegalArgumentException("O campo Data limite é obrigatório.");
        }
        if (idProc == null) {
            throw new IllegalArgumentException("Selecione um processo vinculado válido.");
        }
        if (idResp == null) {
            throw new IllegalArgumentException("Selecione um responsável autorizado da equipe jurídica.");
        }
    }

    private Processo validarProcessoDaEquipeAdvogado(Long idProcesso, Long idAdvogado) {
        Processo processo = processoDAO.buscarPorId(idProcesso);
        if (processo == null || !processo.isEmAndamento()) {
            throw new IllegalArgumentException("O processo selecionado não existe ou não está em andamento.");
        }
        if (!processoDAO.possuiAcessoAdvogado(idProcesso, idAdvogado)) {
            throw new SecurityException("O processo informado não pertence à sua equipe jurídica.");
        }
        return processo;
    }

    private Usuario validarResponsavelAutorizadoNoProcesso(Long idResponsavel, Long idProcesso) {
        Usuario responsavel = usuarioDAO.buscarPorId(idResponsavel);
        if (responsavel == null || !responsavel.podeReceberTarefa()) {
            throw new SecurityException("Não é permitido atribuir tarefas a clientes ou contas inativas/não autorizadas.");
        }
        if (!processoDAO.possuiAcessoEquipeJuridica(idProcesso, idResponsavel)) {
            throw new SecurityException("O responsável selecionado não possui acesso ao processo escolhido.");
        }
        return responsavel;
    }

    private Usuario validarAdvogado(Long idUsuario) {
        Usuario u = obterUsuarioAtivo(idUsuario);
        if (u.getTipoPerfil() != TipoPerfil.ADVOGADO) {
            throw new SecurityException("Apenas advogados autenticados podem criar ou editar tarefas.");
        }
        return u;
    }

    private Usuario obterUsuarioAtivo(Long idUsuario) {
        Usuario u = usuarioDAO.buscarPorId(idUsuario);
        if (u == null || !u.isAtivo()) {
            throw new SecurityException("Usuário inválido ou inativo.");
        }
        return u;
    }
}