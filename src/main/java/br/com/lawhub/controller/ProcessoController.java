package br.com.lawhub.controller;

import br.com.lawhub.dao.MovimentacaoProcessualDAO;
import br.com.lawhub.dao.ProcessoDAO;
import br.com.lawhub.dao.UsuarioDAO;
import br.com.lawhub.dto.ResultadoSincronizacaoDTO;
import br.com.lawhub.model.MovimentacaoProcessual;
import br.com.lawhub.model.Processo;
import br.com.lawhub.model.Usuario;
import br.com.lawhub.model.enums.FaseProcesso;
import br.com.lawhub.model.enums.ModoDataJud;
import br.com.lawhub.model.enums.TipoPerfil;
import br.com.lawhub.service.DataJudService;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public class ProcessoController {
    private final ProcessoDAO processoDAO;
    private final MovimentacaoProcessualDAO movimentacaoProcessualDAO;
    private final UsuarioDAO usuarioDAO;
    private final DataJudService dataJudService;

    public ProcessoController(ProcessoDAO processoDAO,
                              MovimentacaoProcessualDAO movimentacaoProcessualDAO,
                              UsuarioDAO usuarioDAO,
                              DataJudService dataJudService) {
        this.processoDAO = processoDAO;
        this.movimentacaoProcessualDAO = movimentacaoProcessualDAO;
        this.usuarioDAO = usuarioDAO;
        this.dataJudService = dataJudService;
    }

    public List<Processo> listarProcessosAdvogado(Long idAdvogado) {
        validarAdvogadoAtivo(idAdvogado);
        return processoDAO.buscarPorAdvogado(idAdvogado);
    }

    public List<Processo> listarProcessosFiltrados(Long idAdvogado, String filtroFase, String termoBusca) {
        validarAdvogadoAtivo(idAdvogado);
        boolean incluirArquivados = "ARQUIVADO".equalsIgnoreCase(filtroFase) || "TODOS".equalsIgnoreCase(filtroFase);
        List<Processo> base = incluirArquivados
                ? processoDAO.buscarTodosPorAdvogadoIncluindoArquivados(idAdvogado)
                : processoDAO.buscarPorAdvogado(idAdvogado);

        return base.stream()
                .filter(p -> {
                    if (filtroFase == null || filtroFase.isBlank()
                            || "EM_ANDAMENTO".equalsIgnoreCase(filtroFase)
                            || "TODOS".equalsIgnoreCase(filtroFase)) {
                        return true;
                    }
                    return p.getFaseAtual().name().equalsIgnoreCase(filtroFase.trim());
                })
                .filter(p -> {
                    if (termoBusca == null || termoBusca.isBlank()) {
                        return true;
                    }
                    String t = termoBusca.trim().toLowerCase(Locale.ROOT);
                    return (p.getNumeroCNJ() != null && p.getNumeroCNJ().toLowerCase(Locale.ROOT).contains(t))
                            || (p.getTitulo() != null && p.getTitulo().toLowerCase(Locale.ROOT).contains(t))
                            || (p.getClienteNome() != null && p.getClienteNome().toLowerCase(Locale.ROOT).contains(t));
                })
                .collect(Collectors.toList());
    }

    public boolean sincronizarMovimentacoes(List<Processo> processos) {
        return sincronizarMovimentacoesDetalhado(processos, false).isSincronizado();
    }

    public ResultadoSincronizacaoDTO sincronizarMovimentacoesDetalhado(List<Processo> processos, boolean forcarSimulacaoFalha) {
        if (processos == null || processos.isEmpty()) {
            return new ResultadoSincronizacaoDTO(true, 0, dataJudService.getModoAtual(), null);
        }

        if (forcarSimulacaoFalha) {
            return new ResultadoSincronizacaoDTO(
                    false,
                    0,
                    ModoDataJud.INDISPONIVEL,
                    "Não foi possível sincronizar com a API do DataJud. Exibindo os últimos dados salvos localmente (os dados podem estar desatualizados)."
            );
        }

        int totalNovas = 0;
        try {
            for (Processo processo : processos) {
                if (!processo.isEmAndamento()) {
                    continue;
                }
                List<MovimentacaoProcessual> externas = dataJudService.buscarAtualizacoesExternas(
                        processo.getNumeroCNJ(), processo.getTribunal());

                FaseProcesso novaFase = processo.getFaseAtual();
                if (!externas.isEmpty()) {
                    totalNovas += movimentacaoProcessualDAO.salvarMovimentacoes(processo.getId(), externas);
                    MovimentacaoProcessual maisRecente = externas.get(externas.size() - 1);
                    if (maisRecente.getFaseAssociada() != null) {
                        novaFase = maisRecente.getFaseAssociada();
                    }
                }
                processo.atualizarFaseEDataSincronizacao(novaFase, LocalDateTime.now());
                processoDAO.atualizarFaseESincronizacao(processo);
            }
            return new ResultadoSincronizacaoDTO(true, totalNovas, dataJudService.getModoAtual(), null);
        } catch (DataJudService.DataJudIndisponivelException e) {
            return new ResultadoSincronizacaoDTO(
                    false,
                    totalNovas,
                    dataJudService.getModoAtual(),
                    "Não foi possível sincronizar com a API do DataJud. Exibindo os últimos dados salvos localmente (os dados podem estar desatualizados)."
            );
        }
    }

    public Processo obterDetalhesProcesso(Long idProcesso, Long idAdvogado) {
        validarAdvogadoAtivo(idAdvogado);
        if (!processoDAO.possuiAcessoAdvogado(idProcesso, idAdvogado)) {
            throw new SecurityException("Acesso negado: você não faz parte da equipe jurídica deste processo.");
        }
        return processoDAO.buscarPorId(idProcesso);
    }

    public List<MovimentacaoProcessual> obterMovimentacoesProcesso(Long idProcesso, Long idAdvogado) {
        validarAdvogadoAtivo(idAdvogado);
        if (!processoDAO.possuiAcessoAdvogado(idProcesso, idAdvogado)) {
            throw new SecurityException("Acesso negado às movimentações de processo de terceiros.");
        }
        return movimentacaoProcessualDAO.buscarPorProcesso(idProcesso);
    }

    private void validarAdvogadoAtivo(Long idAdvogado) {
        Usuario advogado = usuarioDAO.buscarPorId(idAdvogado);
        if (advogado == null || !advogado.isAtivo() || advogado.getTipoPerfil() != TipoPerfil.ADVOGADO) {
            throw new SecurityException("Operação permitida apenas para advogados autenticados e ativos.");
        }
    }
}
