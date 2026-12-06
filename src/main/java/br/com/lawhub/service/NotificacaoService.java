package br.com.lawhub.service;

import br.com.lawhub.model.Tarefa;
import br.com.lawhub.model.Usuario;

import java.util.List;

public class NotificacaoService {

    public void notificarNovaTarefa(Usuario responsavel, Tarefa tarefa) {
        System.out.printf("[NOTIFICACAO] Nova tarefa #%d ('%s') atribuida a %s (prazo: %s).%n",
            tarefa.getId(), tarefa.getTitulo(), responsavel.getNome(), tarefa.getDataLimite());
    }

    public void notificarAtualizacaoStatus(List<Usuario> equipe, Tarefa tarefa) {
        for (Usuario membro : equipe) {
            System.out.printf("[NOTIFICACAO - TEMPO REAL] Tarefa #%d ('%s') alterada para %s -> notificado %s.%n",
                tarefa.getId(), tarefa.getTitulo(), tarefa.getStatus(), membro.getNome());
        }
    }
}