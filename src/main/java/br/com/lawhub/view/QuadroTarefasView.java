package br.com.lawhub.view;

import br.com.lawhub.controller.TarefaController;
import br.com.lawhub.model.Processo;
import br.com.lawhub.model.StatusTarefa;
import br.com.lawhub.model.Tarefa;
import br.com.lawhub.model.Usuario;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Scanner;

public class QuadroTarefasView {
    private final TarefaController tarefaController;
    private final Scanner scanner;

    public QuadroTarefasView(TarefaController tarefaController) {
        this.tarefaController = tarefaController;
        this.scanner = new Scanner(System.in);
    }

    public void iniciar(Long idAdvogadoLogado) {
        boolean executando = true;

        while (executando) {
            exibirMenu(idAdvogadoLogado);
            String opcao = scanner.nextLine().trim();

            switch (opcao) {
                case "1" -> acessarAmbienteGestao(idAdvogadoLogado);
                case "2" -> fluxoCriarTarefa(idAdvogadoLogado);
                case "3" -> fluxoAlterarStatus();
                case "4" -> fluxoEditarTarefa(idAdvogadoLogado);
                case "0" -> {
                    executando = false;
                    System.out.println("Encerrando Lawhub A.04.");
                }
                default -> System.out.println("Opcao invalida.");
            }
        }
    }

    private void exibirMenu(Long idAdvogado) {
        System.out.println("\n=== LAWHUB - GESTAO DE TAREFAS (Advogado ID: " + idAdvogado + ") ===");
        System.out.println("[1] Visualizar quadro de tarefas");
        System.out.println("[2] Criar nova tarefa");
        System.out.println("[3] Alterar status de tarefa");
        System.out.println("[4] Editar tarefa (descricao, prazo, processo)");
        System.out.println("[0] Sair");
        System.out.print("Escolha: ");
    }

    public void acessarAmbienteGestao(Long idAdvogado) {
        List<Tarefa> tarefas = tarefaController.carregarQuadroTarefas(idAdvogado);
        renderizarQuadroTarefas(tarefas);
    }

    private void renderizarQuadroTarefas(List<Tarefa> tarefas) {
        System.out.println("\n--- QUADRO DE TAREFAS ---");
        if (tarefas.isEmpty()) {
            System.out.println("Nenhuma tarefa cadastrada para sua equipe.");
            return;
        }

        for (StatusTarefa coluna : StatusTarefa.values()) {
            System.out.println("\n[" + coluna + "]");
            List<Tarefa> daColuna = tarefas.stream()
                .filter(t -> t.getStatus() == coluna)
                .toList();

            if (daColuna.isEmpty()) {
                System.out.println("  (vazio)");
            } else {
                for (Tarefa t : daColuna) {
                    System.out.printf("  #%d | %s | Prazo: %s | Proc: #%d | Resp: #%d | Desc: %s%n",
                        t.getId(), t.getTitulo(), t.getDataLimite(),
                        t.getProcessoId(), t.getResponsavelId(), t.getDescricao());
                }
            }
        }
    }

    private void fluxoCriarTarefa(Long idAdvogado) {
        try {
            List<Processo> processos = tarefaController.listarProcessosDisponiveis(idAdvogado);
            if (processos.isEmpty()) {
                System.out.println("Voce nao possui processos ativos vinculados.");
                return;
            }

            System.out.println("\nProcessos disponiveis:");
            processos.forEach(p -> System.out.println("  " + p));

            Long idProcesso = lerLong("ID do processo: ");

            List<Usuario> equipe = tarefaController.listarEquipeProcesso(idProcesso);
            System.out.println("Membros da equipe do processo #" + idProcesso + ":");
            equipe.forEach(u -> System.out.println("  " + u));

            Long idResponsavel = lerLong("ID do responsavel: ");
            System.out.print("Titulo: ");
            String titulo = scanner.nextLine();
            System.out.print("Descricao: ");
            String descricao = scanner.nextLine();
            LocalDate dataLimite = lerData("Data limite (YYYY-MM-DD): ");

            Tarefa criada = tarefaController.criarTarefa(
                titulo, descricao, dataLimite, idProcesso, idAdvogado, idResponsavel
            );
            System.out.println("Tarefa criada com sucesso: " + criada);
        } catch (IllegalArgumentException | IllegalStateException e) {
            System.out.println("Erro ao criar tarefa: " + e.getMessage());
        }
    }

    private void fluxoAlterarStatus() {
        try {
            Long idTarefa = lerLong("ID da tarefa: ");
            System.out.println("Status disponiveis: ATRIBUIDA, EM_ANDAMENTO, CONCLUIDA");
            System.out.print("Novo status: ");
            StatusTarefa novoStatus = StatusTarefa.valueOf(scanner.nextLine().trim().toUpperCase());

            Tarefa atualizada = tarefaController.alterarStatusTarefa(idTarefa, novoStatus);
            System.out.println("Status atualizado: " + atualizada);
        } catch (IllegalArgumentException | IllegalStateException e) {
            System.out.println("Erro ao alterar status: " + e.getMessage());
        }
    }

    private void fluxoEditarTarefa(Long idAdvogado) {
        try {
            Long idTarefa = lerLong("ID da tarefa: ");

            List<Processo> processos = tarefaController.listarProcessosDisponiveis(idAdvogado);
            System.out.println("Processos disponiveis:");
            processos.forEach(p -> System.out.println("  " + p));

            Long novoProcessoId = lerLong("ID do processo (atual ou novo): ");
            System.out.print("Nova descricao: ");
            String novaDescricao = scanner.nextLine();
            LocalDate novaDataLimite = lerData("Nova data limite (YYYY-MM-DD): ");

            Tarefa atualizada = tarefaController.editarTarefa(idTarefa, novaDescricao, novaDataLimite, novoProcessoId);
            System.out.println("Tarefa atualizada: " + atualizada);
        } catch (IllegalArgumentException | IllegalStateException e) {
            System.out.println("Erro ao editar tarefa: " + e.getMessage());
        }
    }

    private Long lerLong(String prompt) {
        System.out.print(prompt);
        String entrada = scanner.nextLine().trim();
        try {
            return Long.parseLong(entrada);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Valor numerico invalido: '" + entrada + "'");
        }
    }

    private LocalDate lerData(String prompt) {
        System.out.print(prompt);
        String entrada = scanner.nextLine().trim();
        try {
            return LocalDate.parse(entrada);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Data invalida. Use o formato YYYY-MM-DD.");
        }
    }
}