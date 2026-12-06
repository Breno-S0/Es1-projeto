package br.com.lawhub.view;

import br.com.lawhub.controller.TarefaController;
import br.com.lawhub.model.Processo;
import br.com.lawhub.model.StatusTarefa;
import br.com.lawhub.model.Tarefa;
import br.com.lawhub.model.Usuario;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;
import java.util.Scanner;

public class QuadroTarefasView {
    private final TarefaController tarefaController;
    private final Scanner scanner;

    private static class OperacaoCanceladaException extends RuntimeException {}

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
                case "3" -> fluxoAlterarStatus(idAdvogadoLogado);
                case "4" -> fluxoEditarTarefa(idAdvogadoLogado);
                case "0" -> {
                    executando = false;
                    System.out.println("Encerrando Lawhub A.04.");
                }
                default -> System.out.println("Opcao invalida. Escolha entre 0 e 4.");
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

            System.out.println("\n--- CRIAR TAREFA (digite 'cancelar' a qualquer momento) ---");
            Processo processo = selecionarProcesso(processos);

            List<Usuario> equipe = tarefaController.listarEquipeProcesso(processo.getId());
            if (equipe.isEmpty()) {
                System.out.println("Nenhum membro ativo na equipe deste processo.");
                return;
            }
            Usuario responsavel = selecionarUsuario(equipe, processo.getId());

            String titulo = lerTextoObrigatorio("Titulo: ");
            String descricao = lerEntrada("Descricao (opcional): ");
            LocalDate dataLimite = lerDataValida("Data limite (YYYY-MM-DD): ", null);

            Tarefa criada = tarefaController.criarTarefa(
                titulo, descricao, dataLimite, processo.getId(), idAdvogado, responsavel.getId()
            );
            System.out.println("Tarefa criada com sucesso: " + criada);
        } catch (OperacaoCanceladaException e) {
            System.out.println("Operacao cancelada.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            System.out.println("Erro ao criar tarefa: " + e.getMessage());
        }
    }

    private void fluxoAlterarStatus(Long idAdvogado) {
        try {
            List<Tarefa> tarefas = tarefaController.carregarQuadroTarefas(idAdvogado);
            if (tarefas.isEmpty()) {
                System.out.println("Nenhuma tarefa disponivel para alterar status.");
                return;
            }

            System.out.println("\n--- ALTERAR STATUS (digite 'cancelar' a qualquer momento) ---");
            Tarefa selecionada = selecionarTarefa(tarefas);
            System.out.printf("Selecionada: #%d | '%s' | Status atual: %s%n",
                selecionada.getId(), selecionada.getTitulo(), selecionada.getStatus());

            StatusTarefa novoStatus = selecionarStatus();
            if (novoStatus == selecionada.getStatus()) {
                System.out.println("A tarefa ja esta com o status " + novoStatus + ". Nenhuma alteracao feita.");
                return;
            }

            Tarefa atualizada = tarefaController.alterarStatusTarefa(selecionada.getId(), novoStatus);
            System.out.println("Status atualizado com sucesso: " + atualizada);
        } catch (OperacaoCanceladaException e) {
            System.out.println("Operacao cancelada.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            System.out.println("Erro ao alterar status: " + e.getMessage());
        }
    }

    private void fluxoEditarTarefa(Long idAdvogado) {
        try {
            List<Tarefa> tarefas = tarefaController.carregarQuadroTarefas(idAdvogado);
            if (tarefas.isEmpty()) {
                System.out.println("Nenhuma tarefa disponivel para editar.");
                return;
            }

            System.out.println("\n--- EDITAR TAREFA (digite 'cancelar' a qualquer momento) ---");
            Tarefa selecionada = selecionarTarefa(tarefas);
            System.out.printf("Editando: #%d | '%s' | Desc: '%s' | Prazo: %s | Proc: #%d | Resp: #%d%n",
                selecionada.getId(), selecionada.getTitulo(), selecionada.getDescricao(),
                selecionada.getDataLimite(), selecionada.getProcessoId(), selecionada.getResponsavelId());

            List<Processo> processos = tarefaController.listarProcessosDisponiveis(idAdvogado);
            Processo novoProcesso = selecionarProcesso(processos);

            String entradaDesc = lerEntrada("Nova descricao (Enter para manter '" + selecionada.getDescricao() + "'): ");
            String novaDescricao = entradaDesc.isEmpty() ? selecionada.getDescricao() : entradaDesc;

            LocalDate novaDataLimite = lerDataValida(
                "Nova data limite YYYY-MM-DD (Enter para manter " + selecionada.getDataLimite() + "): ",
                selecionada.getDataLimite()
            );

            Tarefa atualizada = tarefaController.editarTarefa(
                selecionada.getId(), novaDescricao, novaDataLimite, novoProcesso.getId()
            );
            System.out.println("Tarefa atualizada com sucesso: " + atualizada);
        } catch (OperacaoCanceladaException e) {
            System.out.println("Operacao cancelada.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            System.out.println("Erro ao editar tarefa: " + e.getMessage());
        }
    }

    private Tarefa selecionarTarefa(List<Tarefa> tarefas) {
        System.out.println("Tarefas disponiveis:");
        for (Tarefa t : tarefas) {
            System.out.printf("  #%d | %s | Status: %s | Prazo: %s | Proc: #%d | Resp: #%d%n",
                t.getId(), t.getTitulo(), t.getStatus(), t.getDataLimite(), t.getProcessoId(), t.getResponsavelId());
        }

        while (true) {
            Long id = lerLong("ID da tarefa: ");
            Optional<Tarefa> encontrada = tarefas.stream().filter(t -> t.getId().equals(id)).findFirst();
            if (encontrada.isPresent()) {
                return encontrada.get();
            }
            System.out.println("Tarefa #" + id + " nao encontrada na lista. Tente novamente.");
        }
    }

    private Processo selecionarProcesso(List<Processo> processos) {
        System.out.println("Processos disponiveis:");
        processos.forEach(p -> System.out.println("  " + p));

        while (true) {
            Long id = lerLong("ID do processo: ");
            Optional<Processo> encontrado = processos.stream().filter(p -> p.getId().equals(id)).findFirst();
            if (encontrado.isPresent()) {
                return encontrado.get();
            }
            System.out.println("Processo #" + id + " invalido. Escolha um ID da lista.");
        }
    }

    private Usuario selecionarUsuario(List<Usuario> equipe, Long idProcesso) {
        System.out.println("Membros da equipe do processo #" + idProcesso + ":");
        equipe.forEach(u -> System.out.println("  " + u));

        while (true) {
            Long id = lerLong("ID do responsavel: ");
            Optional<Usuario> encontrado = equipe.stream().filter(u -> u.getId().equals(id)).findFirst();
            if (encontrado.isPresent()) {
                return encontrado.get();
            }
            System.out.println("Usuario #" + id + " nao pertence a equipe do processo #" + idProcesso + ". Tente novamente.");
        }
    }

    private StatusTarefa selecionarStatus() {
        StatusTarefa[] valores = StatusTarefa.values();
        System.out.println("Selecione o novo status:");
        for (int i = 0; i < valores.length; i++) {
            System.out.printf("  [%d] %s%n", i + 1, valores[i]);
        }

        while (true) {
            String entrada = lerEntrada("Opcao (1-" + valores.length + "): ");
            try {
                int indice = Integer.parseInt(entrada);
                if (indice >= 1 && indice <= valores.length) {
                    return valores[indice - 1];
                }
            } catch (NumberFormatException ignored) {
            }
            System.out.println("Opcao invalida. Digite um numero entre 1 e " + valores.length + ".");
        }
    }

    private String lerTextoObrigatorio(String prompt) {
        while (true) {
            String valor = lerEntrada(prompt);
            if (!valor.isBlank()) {
                return valor;
            }
            System.out.println("Este campo e obrigatorio. Tente novamente.");
        }
    }

    private Long lerLong(String prompt) {
        while (true) {
            String entrada = lerEntrada(prompt);
            try {
                return Long.parseLong(entrada);
            } catch (NumberFormatException e) {
                System.out.println("Valor numerico invalido: '" + entrada + "'. Tente novamente.");
            }
        }
    }

    private LocalDate lerDataValida(String prompt, LocalDate valorPadrao) {
        while (true) {
            String entrada = lerEntrada(prompt);
            if (entrada.isEmpty() && valorPadrao != null) {
                return valorPadrao;
            }
            try {
                LocalDate data = LocalDate.parse(entrada);
                if (data.isBefore(LocalDate.now())) {
                    System.out.println("A data limite nao pode estar no passado (hoje: " + LocalDate.now() + "). Tente novamente.");
                    continue;
                }
                return data;
            } catch (DateTimeParseException e) {
                System.out.println("Data invalida. Use o formato YYYY-MM-DD (ex: " + LocalDate.now().plusDays(5) + ").");
            }
        }
    }

    private String lerEntrada(String prompt) {
        System.out.print(prompt);
        String entrada = scanner.nextLine().trim();
        if (entrada.equalsIgnoreCase("cancelar")) {
            throw new OperacaoCanceladaException();
        }
        return entrada;
    }
}