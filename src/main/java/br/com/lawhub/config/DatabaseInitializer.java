package br.com.lawhub.config;

import br.com.lawhub.dao.DocumentoDAO;
import br.com.lawhub.dao.MovimentacaoProcessualDAO;
import br.com.lawhub.dao.NotificacaoDAO;
import br.com.lawhub.dao.ProcessoDAO;
import br.com.lawhub.dao.TarefaDAO;
import br.com.lawhub.dao.UsuarioDAO;
import br.com.lawhub.dto.ArquivoUploadDTO;
import br.com.lawhub.model.Documento;
import br.com.lawhub.model.MovimentacaoProcessual;
import br.com.lawhub.model.Notificacao;
import br.com.lawhub.model.Processo;
import br.com.lawhub.model.Tarefa;
import br.com.lawhub.model.Usuario;
import br.com.lawhub.model.enums.FaseProcesso;
import br.com.lawhub.model.enums.StatusConta;
import br.com.lawhub.model.enums.StatusDocumento;
import br.com.lawhub.model.enums.StatusTarefa;
import br.com.lawhub.model.enums.TipoPerfil;
import br.com.lawhub.service.ArquivoService;
import br.com.lawhub.service.SegurancaService;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Inicializador não destrutivo de dados fictícios de demonstração.
 * Popula o banco SQLite somente na primeira execução (quando vazio).
 */
public class DatabaseInitializer {
    private final UsuarioDAO usuarioDAO;
    private final ProcessoDAO processoDAO;
    private final MovimentacaoProcessualDAO movimentacaoDAO;
    private final TarefaDAO tarefaDAO;
    private final DocumentoDAO documentoDAO;
    private final NotificacaoDAO notificacaoDAO;
    private final SegurancaService segurancaService;
    private final ArquivoService arquivoService;

    public DatabaseInitializer(UsuarioDAO usuarioDAO,
                               ProcessoDAO processoDAO,
                               MovimentacaoProcessualDAO movimentacaoDAO,
                               TarefaDAO tarefaDAO,
                               DocumentoDAO documentoDAO,
                               NotificacaoDAO notificacaoDAO,
                               SegurancaService segurancaService,
                               ArquivoService arquivoService) {
        this.usuarioDAO = usuarioDAO;
        this.processoDAO = processoDAO;
        this.movimentacaoDAO = movimentacaoDAO;
        this.tarefaDAO = tarefaDAO;
        this.documentoDAO = documentoDAO;
        this.notificacaoDAO = notificacaoDAO;
        this.segurancaService = segurancaService;
        this.arquivoService = arquivoService;
    }

    public void popularDadosIniciaisSeVazio() {
        if (usuarioDAO.contarUsuarios() > 0) {
            return;
        }

        // 1. Perfis fictícios completos (U.01)
        Usuario advMariana = criarAdvogado("mariana.almeida", "Dra. Mariana Almeida",
                "mariana.almeida@lawhub.demo.br", "Adv@2026", "SP 412.890",
                "Direito Cível e Empresarial", 40, StatusConta.ATIVO);

        Usuario advRafael = criarAdvogado("rafael.costa", "Dr. Rafael Costa",
                "rafael.costa@lawhub.demo.br", "Adv@2026", "SP 389.120",
                "Direito Trabalhista", 35, StatusConta.ATIVO);

        // Advogada ativa sem processos em andamento (para demonstrar Fluxo Alternativo 1 da A.01)
        criarAdvogado("camila.rocha", "Dra. Camila Rocha",
                "camila.rocha@lawhub.demo.br", "Adv@2026", "SP 501.334",
                "Direito Tributário", 30, StatusConta.ATIVO);

        Usuario estagLucas = criarUsuarioSimples("lucas.ferreira", "Lucas Ferreira",
                "lucas.ferreira@lawhub.demo.br", "Estag@2026", TipoPerfil.ESTAGIARIO, StatusConta.ATIVO);

        Usuario estagBeatriz = criarUsuarioSimples("beatriz.santos", "Beatriz Santos",
                "beatriz.santos@lawhub.demo.br", "Estag@2026", TipoPerfil.ESTAGIARIO, StatusConta.ATIVO);

        Usuario cliCarlos = criarCliente("carlos.mendes", "Carlos Eduardo Mendes",
                "carlos.mendes@cliente.demo.br", "Cliente@2026", "123.456.789-00", "(16) 99100-0101", StatusConta.ATIVO);

        Usuario cliHorizonte = criarCliente("horizonte.ltda", "Horizonte Logística Ltda.",
                "contato@horizonte.demo.br", "Cliente@2026", "12.345.678/0001-90", "(16) 3370-0202", StatusConta.ATIVO);

        Usuario secPatricia = criarUsuarioSimples("patricia.lima", "Patrícia Lima",
                "patricia.lima@lawhub.demo.br", "Sec@2026", TipoPerfil.SECRETARIO, StatusConta.ATIVO);

        criarUsuarioSimples("admin.lawhub", "Administrador do Sistema",
                "admin@lawhub.demo.br", "Admin@2026", TipoPerfil.ADMINISTRADOR, StatusConta.ATIVO);

        // Contas inativa e bloqueada (para demonstrar RN-4 / Fluxo Alternativo 3 da U.01)
        criarAdvogado("roberto.inativo", "Dr. Roberto Silva",
                "roberto.silva@lawhub.demo.br", "Inativo@2026", "SP 210.445",
                "Direito Civil", 20, StatusConta.INATIVO);

        criarCliente("fernanda.bloqueada", "Fernanda Souza",
                "fernanda.souza@cliente.demo.br", "Bloq@2026", "987.654.321-00", "(11) 98800-0303", StatusConta.BLOQUEADO);

        // 2. Processos em todas as fases do RNG-7 (A.01, A.04, C.02)
        Processo p1 = criarProcesso(
                "1004521-88.2025.8.26.0566",
                "Ação de Indenização por Danos Materiais — Mendes vs. Construtora Vértice S.A.",
                "Reparação civil decorrente de vícios construtivos em imóvel residencial.",
                "TJSP", "Procedimento Comum Cível",
                FaseProcesso.INSTRUTORIA, true, LocalDate.of(2025, 3, 14),
                LocalDateTime.now().minusHours(3), cliCarlos.getId(), advMariana.getId()
        );
        processoDAO.vincularUsuarioProcesso(p1.getId(), advMariana.getId(), "ADVOGADO_RESPONSAVEL");
        processoDAO.vincularUsuarioProcesso(p1.getId(), estagLucas.getId(), "ESTAGIARIO_EQUIPE");
        processoDAO.vincularUsuarioProcesso(p1.getId(), cliCarlos.getId(), "CLIENTE_PARTE");

        Processo p2 = criarProcesso(
                "1012890-42.2025.8.26.0100",
                "Ação Revisional de Contrato Bancário — Mendes vs. Banco Atlântico",
                "Revisão de encargos contratuais e repetição de indébito.",
                "TJSP", "Procedimento Comum Cível",
                FaseProcesso.POSTULATORIA, true, LocalDate.of(2025, 8, 22),
                LocalDateTime.now().minusHours(5), cliCarlos.getId(), advMariana.getId()
        );
        processoDAO.vincularUsuarioProcesso(p2.getId(), advMariana.getId(), "ADVOGADO_RESPONSAVEL");
        processoDAO.vincularUsuarioProcesso(p2.getId(), advRafael.getId(), "ADVOGADO_EQUIPE");
        processoDAO.vincularUsuarioProcesso(p2.getId(), estagLucas.getId(), "ESTAGIARIO_EQUIPE");
        processoDAO.vincularUsuarioProcesso(p2.getId(), cliCarlos.getId(), "CLIENTE_PARTE");

        Processo p3 = criarProcesso(
                "1008734-19.2024.8.26.0566",
                "Cumprimento de Sentença Cível — Mendes vs. Seguradora Sul",
                "Execução definitiva de título judicial transitado em julgado.",
                "TJSP", "Cumprimento de Sentença",
                FaseProcesso.EXECUCAO, true, LocalDate.of(2024, 5, 9),
                LocalDateTime.now().minusHours(2), cliCarlos.getId(), advMariana.getId()
        );
        processoDAO.vincularUsuarioProcesso(p3.getId(), advMariana.getId(), "ADVOGADO_RESPONSAVEL");
        processoDAO.vincularUsuarioProcesso(p3.getId(), estagLucas.getId(), "ESTAGIARIO_EQUIPE");
        processoDAO.vincularUsuarioProcesso(p3.getId(), cliCarlos.getId(), "CLIENTE_PARTE");

        Processo p4 = criarProcesso(
                "0010452-77.2025.5.15.0006",
                "Reclamação Trabalhista — Ex-Colaborador vs. Horizonte Logística Ltda.",
                "Defesa empresarial em reclamação de horas extras e adicional noturno.",
                "TRT15", "Ação Trabalhista - Rito Ordinário",
                FaseProcesso.DECISORIA, true, LocalDate.of(2025, 2, 18),
                LocalDateTime.now().minusHours(4), cliHorizonte.getId(), advRafael.getId()
        );
        processoDAO.vincularUsuarioProcesso(p4.getId(), advRafael.getId(), "ADVOGADO_RESPONSAVEL");
        processoDAO.vincularUsuarioProcesso(p4.getId(), estagBeatriz.getId(), "ESTAGIARIO_EQUIPE");
        processoDAO.vincularUsuarioProcesso(p4.getId(), cliHorizonte.getId(), "CLIENTE_PARTE");

        Processo p5 = criarProcesso(
                "0011920-31.2024.5.15.0106",
                "Recurso Ordinário Trabalhista — Horizonte Logística Ltda.",
                "Recurso interposto perante a 3ª Câmara do TRT da 15ª Região.",
                "TRT15", "Recurso Ordinário",
                FaseProcesso.RECURSAL, true, LocalDate.of(2024, 9, 3),
                LocalDateTime.now().minusHours(6), cliHorizonte.getId(), advRafael.getId()
        );
        processoDAO.vincularUsuarioProcesso(p5.getId(), advRafael.getId(), "ADVOGADO_RESPONSAVEL");
        processoDAO.vincularUsuarioProcesso(p5.getId(), estagLucas.getId(), "ESTAGIARIO_EQUIPE");
        processoDAO.vincularUsuarioProcesso(p5.getId(), estagBeatriz.getId(), "ESTAGIARIO_EQUIPE");
        processoDAO.vincularUsuarioProcesso(p5.getId(), cliHorizonte.getId(), "CLIENTE_PARTE");

        Processo p6 = criarProcesso(
                "1001120-05.2023.8.26.0566",
                "Ação Declaratória de Inexistência de Débito (Encerrada)",
                "Processo encerrado com baixa definitiva após quitação integral.",
                "TJSP", "Procedimento Comum Cível",
                FaseProcesso.ARQUIVADO, false, LocalDate.of(2023, 4, 10),
                LocalDateTime.of(2025, 11, 20, 17, 10), cliCarlos.getId(), advMariana.getId()
        );
        processoDAO.vincularUsuarioProcesso(p6.getId(), advMariana.getId(), "ADVOGADO_RESPONSAVEL");
        processoDAO.vincularUsuarioProcesso(p6.getId(), cliCarlos.getId(), "CLIENTE_PARTE");

        // Processo sem advogado responsável visível na tela inicial da Secretaria (S.01 visão resumida)
        criarProcesso(
                "1019440-11.2026.8.26.0566",
                "Mandado de Segurança Cível — Importado via DataJud (Aguardando Triagem)",
                "Processo recém-importado aguardando direcionamento pela secretaria.",
                "TJSP", "Mandado de Segurança",
                FaseProcesso.POSTULATORIA, true, LocalDate.now().minusDays(2),
                LocalDateTime.now().minusHours(1), null, null
        );

        // 3. Histórico de movimentações processuais iniciais (A.01)
        movimentacaoDAO.salvarMovimentacoes(p1.getId(), List.of(
                new MovimentacaoProcessual(p1.getId(), 26, LocalDateTime.of(2025, 3, 14, 10, 12),
                        "Distribuição Livre — 2ª Vara Cível de São Carlos", FaseProcesso.POSTULATORIA, "SISTEMA"),
                new MovimentacaoProcessual(p1.getId(), 85, LocalDateTime.of(2025, 4, 8, 15, 30),
                        "Juntada de Mandado de Citação Cumprido Positivo", FaseProcesso.POSTULATORIA, "SISTEMA"),
                new MovimentacaoProcessual(p1.getId(), 970, LocalDateTime.of(2026, 11, 18, 14, 20),
                        "Decisão de Saneamento e Organização do Processo — Deferida produção de prova documental suplementar",
                        FaseProcesso.INSTRUTORIA, "DATAJUD_SIMULADO")
        ));
        movimentacaoDAO.salvarMovimentacoes(p2.getId(), List.of(
                new MovimentacaoProcessual(p2.getId(), 26, LocalDateTime.of(2025, 8, 22, 9, 45),
                        "Distribuição por Sorteio — 15ª Vara Cível Central", FaseProcesso.POSTULATORIA, "SISTEMA")
        ));
        movimentacaoDAO.salvarMovimentacoes(p3.getId(), List.of(
                new MovimentacaoProcessual(p3.getId(), 219, LocalDateTime.of(2025, 2, 11, 16, 0),
                        "Sentença de Procedência Transitada em Julgado", FaseProcesso.DECISORIA, "SISTEMA"),
                new MovimentacaoProcessual(p3.getId(), 132, LocalDateTime.of(2026, 10, 19, 11, 15),
                        "Iniciado Cumprimento Definitivo de Sentença", FaseProcesso.EXECUCAO, "SISTEMA")
        ));
        movimentacaoDAO.salvarMovimentacoes(p4.getId(), List.of(
                new MovimentacaoProcessual(p4.getId(), 193, LocalDateTime.of(2026, 9, 12, 14, 0),
                        "Realizada Audiência de Instrução Trabalhista", FaseProcesso.INSTRUTORIA, "SISTEMA")
        ));
        movimentacaoDAO.salvarMovimentacoes(p5.getId(), List.of(
                new MovimentacaoProcessual(p5.getId(), 1051, LocalDateTime.of(2026, 8, 25, 17, 5),
                        "Remessa dos Autos ao Tribunal Regional do Trabalho da 15ª Região", FaseProcesso.RECURSAL, "SISTEMA")
        ));
        movimentacaoDAO.salvarMovimentacoes(p6.getId(), List.of(
                new MovimentacaoProcessual(p6.getId(), 246, LocalDateTime.of(2025, 11, 20, 17, 0),
                        "Arquivamento Definitivo com Baixa na Distribuição", FaseProcesso.ARQUIVADO, "SISTEMA")
        ));

        // 4. Tarefas nos 3 status do quadro Kanban (A.04)
        LocalDate hoje = LocalDate.now();
        salvarTarefaSeed("Elaborar manifestação sobre laudo pericial contábil",
                "Analisar conclusões periciais juntadas no processo e redigir impugnação técnica fundamentada.",
                hoje.plusDays(2), p1, advMariana, estagLucas, StatusTarefa.ATRIBUIDA);

        salvarTarefaSeed("Revisar planilha de recálculo contratual",
                "Conferir taxas de juros aplicadas nas parcelas de 2024 e anexar memória de cálculo na réplica.",
                hoje.plusDays(6), p2, advMariana, advMariana, StatusTarefa.EM_ANDAMENTO);

        salvarTarefaSeed("Protocolar pedido de bloqueio via SISBAJUD",
                "Requerer penhora online após decurso do prazo de pagamento voluntário do art. 523 do CPC.",
                hoje.plusDays(12), p3, advMariana, advMariana, StatusTarefa.ATRIBUIDA);

        salvarTarefaSeed("Conferir certidão de citação e tempestividade",
                "Verificação dos prazos processuais após juntada da contestação bancária.",
                hoje.minusDays(3), p2, advMariana, estagLucas, StatusTarefa.CONCLUIDA);

        salvarTarefaSeed("Preparar memoriais finais trabalhistas",
                "Sintetizar depoimentos das testemunhas para entrega antes da prolação da sentença.",
                hoje.plusDays(3), p4, advRafael, estagBeatriz, StatusTarefa.EM_ANDAMENTO);

        salvarTarefaSeed("Organizar jurisprudência para sustentação oral no TRT-15",
                "Selecionar acórdãos recentes da 3ª Câmara sobre jornada externa.",
                hoje.plusDays(9), p5, advRafael, estagLucas, StatusTarefa.ATRIBUIDA);

        // 5. Documentos nos 4 status da C.02 (SOLICITADO, AGUARDANDO_APROVACAO, APROVADO, REPROVADO)
        // Solicitações pendentes (representando pedidos originados em A.05)
        Documento sol1 = new Documento();
        sol1.setProcessoId(p1.getId());
        sol1.setClienteId(cliCarlos.getId());
        sol1.setSolicitadoPorId(advMariana.getId());
        sol1.setTituloSolicitacao("Notas fiscais do reparo hidráulico emergencial");
        sol1.setNomeArquivo("Pendente de envio pelo cliente");
        sol1.setFormato("PDF");
        sol1.setStatus(StatusDocumento.SOLICITADO);
        documentoDAO.salvarRegistroDemonstracao(sol1);

        Documento sol2 = new Documento();
        sol2.setProcessoId(p2.getId());
        sol2.setClienteId(cliCarlos.getId());
        sol2.setSolicitadoPorId(advMariana.getId());
        sol2.setTituloSolicitacao("Extratos bancários consolidados (Jan a Jun/2025)");
        sol2.setNomeArquivo("Pendente de envio pelo cliente");
        sol2.setFormato("PDF");
        sol2.setStatus(StatusDocumento.SOLICITADO);
        documentoDAO.salvarRegistroDemonstracao(sol2);

        // Documentos reais criptografados com AES-256-GCM para histórico de Carlos Mendes
        salvarDocumentoCriptografadoSeed(
                p1.getId(), cliCarlos.getId(), advMariana.getId(),
                "Contrato de compra e venda do imóvel",
                "contrato-compra-venda-imovel.pdf",
                GeradorPdfDemonstracao.gerarPdfValido(
                        "INSTRUMENTO PARTICULAR DE COMPRA E VENDA (FICTICIO)",
                        "Comprador Ficticio: Carlos Eduardo Mendes",
                        "Objeto: Unidade residencial demonstrativa - Loteamento Jardim Universitario.",
                        "Documento validado e aprovado pela equipe juridica."
                ),
                LocalDateTime.now().minusDays(10),
                StatusDocumento.APROVADO,
                null
        );

        salvarDocumentoCriptografadoSeed(
                p1.getId(), cliCarlos.getId(), advMariana.getId(),
                "Comprovante de residência atualizado",
                "comprovante-residencia-anterior-ilegivel.pdf",
                GeradorPdfDemonstracao.gerarPdfValido(
                        "COPIA DIGITALIZADA DE BAIXA NITIDEZ (DEMONSTRACAO)",
                        "Cliente Ficticio: Carlos Eduardo Mendes",
                        "Exemplo de documento reprovado em A.05 para demonstrar status e motivo.",
                        "Solicitado reenvio com leitura nitida de CEP e data de emissao."
                ),
                LocalDateTime.now().minusDays(4),
                StatusDocumento.REPROVADO,
                "Digitalização com corte na margem inferior impedindo a leitura da data de emissão. Envie nova cópia legível."
        );

        salvarDocumentoCriptografadoSeed(
                p3.getId(), cliCarlos.getId(), advMariana.getId(),
                "Dados bancários para levantamento de alvará",
                "dados-bancarios-alvara-judicial.pdf",
                GeradorPdfDemonstracao.gerarPdfValido(
                        "DECLARACAO DE CONTA BANCARIA PARA ALVARA (FICTICIO)",
                        "Titular Ficticio: Carlos Eduardo Mendes",
                        "Banco Demonstrativo 000 - Agencia 0001 - Conta Ficticia 99999-0",
                        "Status atual: Aguardando aprovacao pela advogada responsavel."
                ),
                LocalDateTime.now().minusDays(1),
                StatusDocumento.AGUARDANDO_APROVACAO,
                null
        );

        // Solicitação e documento do segundo cliente (Horizonte Logística) para demonstrar isolamento entre clientes
        Documento solHorizonte = new Documento();
        solHorizonte.setProcessoId(p4.getId());
        solHorizonte.setClienteId(cliHorizonte.getId());
        solHorizonte.setSolicitadoPorId(advRafael.getId());
        solHorizonte.setTituloSolicitacao("Cartões de ponto assinados do período de 2024");
        solHorizonte.setNomeArquivo("Pendente de envio pelo cliente");
        solHorizonte.setFormato("PDF");
        solHorizonte.setStatus(StatusDocumento.SOLICITADO);
        documentoDAO.salvarRegistroDemonstracao(solHorizonte);

        // 6. Notificações iniciais coerentes (A.04, C.02 RN-6)
        notificacaoDAO.salvar(new Notificacao(
                cliCarlos.getId(),
                "Solicitação de documento pendente",
                "Dra. Mariana Almeida solicitou o envio de \"Notas fiscais do reparo hidráulico emergencial\" no processo 1004521-88.2025.8.26.0566.",
                "DOCUMENTO",
                sol1.getIdDocumento()
        ));
        notificacaoDAO.salvar(new Notificacao(
                advMariana.getId(),
                "Documento aguardando análise",
                "Carlos Eduardo Mendes enviou \"dados-bancarios-alvara-judicial.pdf\" no processo 1008734-19.2024.8.26.0566.",
                "DOCUMENTO",
                p3.getId()
        ));
        notificacaoDAO.salvar(new Notificacao(
                estagLucas.getId(),
                "Tarefa com prazo próximo",
                "A tarefa \"Elaborar manifestação sobre laudo pericial contábil\" vence em 2 dias.",
                "TAREFA",
                p1.getId()
        ));
        notificacaoDAO.salvar(new Notificacao(
                secPatricia.getId(),
                "Novo processo importado via DataJud",
                "O processo 1019440-11.2026.8.26.0566 aguarda direcionamento a um advogado responsável.",
                "PROCESSO",
                null
        ));
    }

    private Usuario criarAdvogado(String username, String nome, String email, String senha,
                                  String oab, String area, int cargaHoraria, StatusConta status) {
        Usuario u = new Usuario(null, username, nome, email,
                segurancaService.gerarHashSenha(senha), TipoPerfil.ADVOGADO, status);
        u.setNumeroOAB(oab);
        u.setAreaAtuacao(area);
        u.setCargaHorariaSemanal(cargaHoraria);
        return usuarioDAO.salvar(u);
    }

    private Usuario criarCliente(String username, String nome, String email, String senha,
                                 String cpfCnpj, String telefone, StatusConta status) {
        Usuario u = new Usuario(null, username, nome, email,
                segurancaService.gerarHashSenha(senha), TipoPerfil.CLIENTE, status);
        u.setCpfCnpj(cpfCnpj);
        u.setTelefone(telefone);
        return usuarioDAO.salvar(u);
    }

    private Usuario criarUsuarioSimples(String username, String nome, String email, String senha,
                                        TipoPerfil perfil, StatusConta status) {
        Usuario u = new Usuario(null, username, nome, email,
                segurancaService.gerarHashSenha(senha), perfil, status);
        return usuarioDAO.salvar(u);
    }

    private Processo criarProcesso(String cnj, String titulo, String descricao, String tribunal,
                                   String classe, FaseProcesso fase, boolean ativo, LocalDate abertura,
                                   LocalDateTime ultimaSync, Long clienteId, Long advId) {
        Processo p = new Processo();
        p.setNumeroCNJ(cnj);
        p.setTitulo(titulo);
        p.setDescricao(descricao);
        p.setTribunal(tribunal);
        p.setClasseProcessual(classe);
        p.setFaseAtual(fase);
        p.setStatusAtivo(ativo);
        p.setDataAbertura(abertura);
        p.setUltimaAtualizacaoDataJud(ultimaSync);
        p.setClienteId(clienteId);
        p.setAdvogadoResponsavelId(advId);
        return processoDAO.salvar(p);
    }

    private void salvarTarefaSeed(String titulo, String desc, LocalDate limite,
                                  Processo proc, Usuario criador, Usuario resp, StatusTarefa status) {
        Tarefa t = Tarefa.criar(titulo, desc, limite, proc, criador, resp);
        t.setStatus(status);
        tarefaDAO.salvar(t);
    }

    private void salvarDocumentoCriptografadoSeed(Long idProcesso, Long idCliente, Long idSolicitante,
                                                  String tituloSol, String nomeArq, byte[] pdfBytes,
                                                  LocalDateTime dataEnvio, StatusDocumento status,
                                                  String motivoReprovacao) {
        ArquivoService.ArquivoCriptografado cripto = arquivoService.criptografarArquivo(
                new ArquivoUploadDTO(nomeArq, "application/pdf", pdfBytes));
        Documento d = new Documento();
        d.setProcessoId(idProcesso);
        d.setClienteId(idCliente);
        d.setSolicitadoPorId(idSolicitante);
        d.setTituloSolicitacao(tituloSol);
        d.setNomeArquivo(cripto.nomeOriginalSanitizado());
        d.setFormato("PDF");
        d.setTamanhoBytes(cripto.tamanhoOriginalBytes());
        d.setCaminhoCriptografado(cripto.nomeArquivoCriptografado());
        d.setIvBase64(cripto.ivBase64());
        d.setHashSha256(cripto.hashSha256());
        d.setDataEnvio(dataEnvio);
        d.setStatus(status);
        d.setMotivoReprovacao(motivoReprovacao);
        documentoDAO.salvarRegistroDemonstracao(d);
    }
}
