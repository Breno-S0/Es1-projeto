package br.com.lawhub.service;

import br.com.lawhub.dao.NotificacaoDAO;
import br.com.lawhub.dao.ProcessoDAO;
import br.com.lawhub.model.Documento;
import br.com.lawhub.model.Notificacao;
import br.com.lawhub.model.Processo;
import br.com.lawhub.model.Tarefa;
import br.com.lawhub.model.Usuario;
import br.com.lawhub.model.enums.TipoPerfil;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class NotificacaoService {
    private final NotificacaoDAO notificacaoDAO;
    private final ProcessoDAO processoDAO;

    public NotificacaoService(NotificacaoDAO notificacaoDAO, ProcessoDAO processoDAO) {
        this.notificacaoDAO = notificacaoDAO;
        this.processoDAO = processoDAO;
    }

    public void notificarNovaTarefa(Usuario destinatario, Tarefa tarefa) {
        if (destinatario == null || destinatario.getId() == null || tarefa == null) {
            return;
        }
        String numProcesso = tarefa.getProcesso() != null ? tarefa.getProcesso().getNumeroCNJ() : "-";
        String titulo = "Nova tarefa atribuída";
        String msg = String.format("A tarefa \"%s\" (Processo %s) foi atribuída a você com prazo até %s.",
                tarefa.getTitulo(), numProcesso, tarefa.getDataLimite());
        notificacaoDAO.salvar(new Notificacao(destinatario.getId(), titulo, msg, "TAREFA", tarefa.getId()));
    }

    public void notificarAtualizacaoStatus(List<Usuario> equipe, Tarefa tarefa) {
        if (equipe == null || tarefa == null) {
            return;
        }
        String numProcesso = tarefa.getProcesso() != null ? tarefa.getProcesso().getNumeroCNJ() : "-";
        String titulo = "Status de tarefa atualizado";
        String msg = String.format("A tarefa \"%s\" (Processo %s) foi movida para \"%s\".",
                tarefa.getTitulo(), numProcesso, tarefa.getStatus().getDescricao());
        Set<Long> notificados = new LinkedHashSet<>();
        for (Usuario membro : equipe) {
            if (membro != null && membro.getId() != null && notificados.add(membro.getId())) {
                notificacaoDAO.salvar(new Notificacao(membro.getId(), titulo, msg, "TAREFA", tarefa.getId()));
            }
        }
    }

    public void notificarEdicaoTarefa(Usuario destinatario, Tarefa tarefa) {
        if (destinatario == null || destinatario.getId() == null || tarefa == null) {
            return;
        }
        String numProcesso = tarefa.getProcesso() != null ? tarefa.getProcesso().getNumeroCNJ() : "-";
        String titulo = "Tarefa atualizada";
        String msg = String.format("Os dados da tarefa \"%s\" (Processo %s, prazo %s) foram atualizados.",
                tarefa.getTitulo(), numProcesso, tarefa.getDataLimite());
        notificacaoDAO.salvar(new Notificacao(destinatario.getId(), titulo, msg, "TAREFA", tarefa.getId()));
    }

    public void notificarNovoDocumento(Long idProcesso, List<Documento> documentos) {
        if (idProcesso == null || documentos == null || documentos.isEmpty()) {
            return;
        }
        Processo processo = processoDAO.buscarPorId(idProcesso);
        if (processo == null) {
            return;
        }
        String nomesArquivos = documentos.stream()
                .map(Documento::getNomeArquivo)
                .collect(Collectors.joining(", "));
        Long referenciaDocId = documentos.get(0).getIdDocumento();

        // Notifica advogado responsável e advogados da equipe jurídica do processo (C.02 RN-4 / A.05 RN-2)
        Set<Long> advogadosDestino = new LinkedHashSet<>();
        if (processo.getAdvogadoResponsavelId() != null) {
            advogadosDestino.add(processo.getAdvogadoResponsavelId());
        }
        for (Usuario membro : processoDAO.obterMembrosEquipe(idProcesso)) {
            if (membro.getTipoPerfil() == TipoPerfil.ADVOGADO && membro.getId() != null) {
                advogadosDestino.add(membro.getId());
            }
        }
        for (Long idAdvogado : advogadosDestino) {
            notificacaoDAO.salvar(new Notificacao(
                    idAdvogado,
                    "Novo documento enviado pelo cliente",
                    String.format("Documento(s) [%s] recebido(s) no processo %s — aguardando aprovação.",
                            nomesArquivos, processo.getNumeroCNJ()),
                    "DOCUMENTO",
                    referenciaDocId
            ));
        }

        // Registra confirmação de recebimento para o cliente (C.02 pós-condição)
        Long idCliente = documentos.get(0).getClienteId();
        if (idCliente != null) {
            notificacaoDAO.salvar(new Notificacao(
                    idCliente,
                    "Envio de documento concluído",
                    String.format("Seu envio [%s] para o processo %s foi recebido e aguarda aprovação do advogado.",
                            nomesArquivos, processo.getNumeroCNJ()),
                    "DOCUMENTO",
                    referenciaDocId
            ));
        }
    }

    public List<Notificacao> listarPorUsuario(Long idUsuario, int limite) {
        return notificacaoDAO.listarPorUsuario(idUsuario, limite);
    }

    public int contarNaoLidas(Long idUsuario) {
        return notificacaoDAO.contarNaoLidas(idUsuario);
    }

    public void marcarTodasComoLidas(Long idUsuario) {
        notificacaoDAO.marcarTodasComoLidas(idUsuario);
    }
}
