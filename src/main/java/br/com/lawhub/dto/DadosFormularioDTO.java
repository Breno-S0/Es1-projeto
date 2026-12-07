package br.com.lawhub.dto;

import br.com.lawhub.model.Processo;
import br.com.lawhub.model.Usuario;

import java.util.List;
import java.util.Map;

public class DadosFormularioDTO {
    private final List<Processo> processos;
    private final List<Usuario> membrosEquipe;
    private final Map<Long, List<Usuario>> membrosPorProcesso;

    public DadosFormularioDTO(List<Processo> processos,
                              List<Usuario> membrosEquipe,
                              Map<Long, List<Usuario>> membrosPorProcesso) {
        this.processos = processos;
        this.membrosEquipe = membrosEquipe;
        this.membrosPorProcesso = membrosPorProcesso;
    }

    public List<Processo> getProcessos() {
        return processos;
    }

    public List<Usuario> getMembrosEquipe() {
        return membrosEquipe;
    }

    public Map<Long, List<Usuario>> getMembrosPorProcesso() {
        return membrosPorProcesso;
    }
}