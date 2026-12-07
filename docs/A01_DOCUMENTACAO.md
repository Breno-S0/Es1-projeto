# Documentação Técnica — User Story A.01 (Visualizar Processos em Andamento)

## 1. Objetivo da Funcionalidade
Permitir que o advogado autenticado acompanhe, no painel principal da equipe jurídica, exclusivamente os processos em andamento aos quais possui acesso, visualizando sua fase processual atual, data da última sincronização e histórico cronológico de movimentações atualizado via integração com a API do DataJud (CNJ), com tratamento resiliente de falhas externas.

---

## 2. Regras de Negócio e Requisitos Atendidos
- **A.01 — RN-1 e RNG-3 (Restrição por Vínculo / Equipe Jurídica):** O advogado visualiza apenas processos nos quais é advogado responsável ou integrante da equipe jurídica (`processo_usuarios`). Tentativas de consultar detalhes ou movimentações de processos de terceiros são bloqueadas no servidor (`SecurityException` → `HTTP 403`).
- **A.01 — RN-2 e RNG-7 (Fases Processuais e Processos em Andamento vs. Arquivados):** Suporte às seis fases previstas (`Postulatória`, `Instrutória/Probatória`, `Decisória`, `Recursal`, `Execução` e `Arquivado`). Por padrão, o painel lista os processos **em andamento** (`status_ativo = 1` e `fase_atual != ARQUIVADO`), permitindo consultar processos `Arquivado` de forma explícita pelo filtro de fase.
- **A.01 — RN-3 e RNG-4 (Sincronização Automática DataJud):** Ao acessar a área de processos, o sistema aciona automaticamente a sincronização externa, evita duplicação de movimentações e atualiza a fase e o horário da última sincronização.
- **Fluxo Alternativo 1 (Ausência de Processos em Andamento):** Quando o advogado não possui processos ativos vinculados (ex.: conta `camila.rocha`), exibe-se `"Não há processos em andamento para exibir."`.
- **Fluxo Alternativo 2 (Indisponibilidade do DataJud):** Se a API externa falhar ou exceder o timeout, os dados já persistidos no SQLite são preservados e exibidos acompanhados do alerta de que os dados podem estar desatualizados.

---

## 3. Classes Envolvidas e Responsabilidades

| Camada | Classe | Responsabilidade |
|---|---|---|
| **View (`<<boundary>>`)** | `PainelProcessosView` (`templates/processos.html` + `static/js/processos.js`) | Recebe `GET /interno/processos` e `GET /interno/processos/api/{id}`, aciona o controller, prepara indicadores reais e renderiza lista, filtros, alertas de sincronização e linha do tempo de movimentações. |
| **Controller (`<<control>>`)** | `ProcessoController` | Valida o perfil ativo de advogado, lista processos da equipe, coordena a sincronização com o `DataJudService`, aplica atualização de domínio em `Processo` e bloqueia acesso a processos de terceiros. |
| **Service (`<<service>>`)** | `DataJudService` | Comunica-se com a API Pública do DataJud via `java.net.http.HttpClient` (com timeout configurável), interpreta o JSON no padrão Elasticsearch do CNJ (`hits.hits[0]._source.movimentos`), classifica fases processuais e oferece modo de demonstração simulado claramente identificado. |
| **DAO (`<<dao>>`)** | `ProcessoDAO` | Executa consultas SQL parametrizadas de processos por advogado, verificação de vínculo de acesso (`possuiAcessoAdvogado`) e persistência de fase e data de sincronização (`atualizarFaseESincronizacao`). |
| **DAO (`<<dao>>`)** | `MovimentacaoProcessualDAO` | Persiste lotes de movimentações em transação única (`INSERT OR IGNORE` + restrição `UNIQUE`) e consulta o histórico ordenado por data decrescente (`buscarPorProcesso`). |
| **DAO (`<<dao>>`)** | `UsuarioDAO` | Recupera o cadastro do advogado autenticado para validação no servidor. |
| **Model (`<<entity>>`)** | `Processo`, `MovimentacaoProcessual`, `Usuario`, `FaseProcesso`, `ModoDataJud` | Representam os dados jurídicos, o cálculo de processo em andamento (`isEmAndamento()`), verificação de defasagem (`isSincronizacaoDesatualizada()`) e transição de fase (`atualizarFaseEDataSincronizacao`). |
| **DTO (`<<dto>>`)** | `ResultadoSincronizacaoDTO` | Transporta o resultado da sincronização (sucesso/falha, quantidade de novas movimentações, modo de operação e mensagem de alerta). |

---

## 4. Fluxo de Execução Real
1. O advogado autenticado acessa `GET /interno/processos` → `PainelProcessosView.acessarAreaProcessos(ctx)`.
2. `ProcessoController.listarProcessosAdvogado(idAdvogado)` valida o advogado via `UsuarioDAO` e consulta `ProcessoDAO.buscarPorAdvogado(idAdvogado)`.
3. Caso a lista esteja vazia, a view renderiza diretamente o estado vazio `"Não há processos em andamento para exibir."` (Fluxo Alternativo 1).
4. Caso existam processos em andamento, `ProcessoController.sincronizarMovimentacoesDetalhado(...)` consulta `DataJudService.buscarAtualizacoesExternas(numeroCNJ, tribunal)` para cada processo:
   - Em caso de sucesso, grava movimentações inéditas via `MovimentacaoProcessualDAO.salvarMovimentacoes(...)`, atualiza a entidade `processo.atualizarFaseEDataSincronizacao(...)` e persiste em `ProcessoDAO.atualizarFaseESincronizacao(processo)`.
   - Em caso de `DataJudIndisponivelException`, captura a falha sem apagar ou corromper os registros existentes no SQLite e retorna `ResultadoSincronizacaoDTO` com `sincronizado = false` e aviso ao advogado (Fluxo Alternativo 2).
5. Ao clicar em um processo da lista, `processos.js` requisita `GET /interno/processos/api/{id}` (ou navega via `?processoId={id}`), acionando `obterDetalhesProcesso` e `obterMovimentacoesProcesso`, ambos protegidos por `ProcessoDAO.possuiAcessoAdvogado`.

---

## 5. Operações no Banco SQLite
- Consulta de processos em andamento vinculados ao advogado (`SELECT ... FROM processos p WHERE (p.advogado_responsavel_id = ? OR EXISTS (...)) AND p.status_ativo = 1 AND p.fase_atual <> 'ARQUIVADO'`).
- Inserção transacional idempotente de movimentações (`INSERT OR IGNORE INTO movimentacoes_processuais ...` apoiada por `UNIQUE (processo_id, data_hora, descricao)`).
- Atualização de fase e carimbo de sincronização (`UPDATE processos SET fase_atual = ?, status_ativo = ?, ultima_atualizacao_datajud = ? WHERE id = ?`).
- Consulta da linha do tempo (`SELECT * FROM movimentacoes_processuais WHERE processo_id = ? ORDER BY data_hora DESC, id DESC`).

---

## 6. Relação entre Diagramas e Implementação e Correções sobre a Sprint 3
- **Correções realizadas em relação à Sprint 3 (páginas 40, 41 e 42):**
  1. **Introdução de `ProcessoDAO`, `MovimentacaoProcessualDAO` e `UsuarioDAO`:** Na Sprint 3, métodos SQL como `buscarPorAdvogado`, `buscarPorId`, `salvarMovimentacoes` e `buscarPorProcesso` estavam acoplados diretamente às entidades `Processo`, `MovimentacaoProcessual` e `Usuario`. Todos foram movidos para DAOs dedicados, mantendo na entidade `Processo` apenas a regra de domínio `atualizarFaseEDataSincronizacao`.
  2. **Verificação explícita de autorização nos métodos de detalhe e movimentações:** Na página 41, `obterDetalhesProcesso(idProcesso)` e `obterMovimentacoesProcesso(idProcesso)` não recebiam o identificador do advogado autenticado, impossibilitando validar o acesso de forma segura. As assinaturas foram corrigidas para receber `(idProcesso, idAdvogado)` e checar `ProcessoDAO.possuiAcessoAdvogado`.
  3. **Retorno rico da sincronização (`ResultadoSincronizacaoDTO`):** Além do método booleano `sincronizarMovimentacoes`, adicionou-se `sincronizarMovimentacoesDetalhado` para identificar claramente se o sistema operou em modo real, simulado de demonstração ou em contingência local.

---

## 7. Roteiro de Demonstração Sugerido
1. Realizar login como `mariana.almeida` (`Adv@2026`) → observar os 3 processos em andamento vinculados, os indicadores superiores e o selo **DataJud: Modo de Demonstração (Simulado)**.
2. Clicar entre os processos da tabela para inspecionar a mudança instantânea dos detalhes e da linha do tempo de movimentações.
3. Filtrar por fase `Arquivado` → demonstrar o processo encerrado (`1001120-05.2023.8.26.0566`) separado dos processos em andamento.
4. Clicar no botão **Testar falha DataJud** no cabeçalho → demonstrar o Fluxo Alternativo 2 (aviso amarelo de falha de sincronização mantendo os últimos dados locais do SQLite).
5. Tentar acessar no navegador `/interno/processos/api/4` (processo exclusivo do Dr. Rafael) → demonstrar bloqueio `HTTP 403`.
6. Sair e entrar como `camila.rocha` (`Adv@2026`) → demonstrar a mensagem `"Não há processos em andamento para exibir."` (Fluxo Alternativo 1).

---

## 8. Possíveis Perguntas do Professor e Respostas Técnicas
1. **Como o sistema evita duplicar movimentações toda vez que o advogado abre a tela de processos?**
   A tabela `movimentacoes_processuais` possui a restrição de integridade `UNIQUE (processo_id, data_hora, descricao)` combinada com `INSERT OR IGNORE` dentro de uma transação JDBC em `MovimentacaoProcessualDAO.salvarMovimentacoes`.
2. **Qual a diferença arquitetural entre o modo Real e o modo Simulado do DataJud?**
   Ambos passam pelo mesmo `DataJudService` e pelo mesmo parser JSON (`extrairMovimentacoesDeJsonDataJud`) que lê a estrutura `hits.hits[0]._source.movimentos` do Elasticsearch do CNJ. A diferença é apenas a fonte do JSON (chamada HTTP POST com `HttpClient` vs. carga simulada local marcada explicitamente com `origem = DATAJUD_SIMULADO`).
3. **Por que `atualizarFaseEDataSincronizacao` permaneceu em `Processo` enquanto `atualizarFaseESincronizacao` foi para `ProcessoDAO`?**
   Porque alterar o estado interno do objeto em memória e ajustar `statusAtivo` conforme a nova `FaseProcesso` é uma regra de domínio do `Model`, ao passo que executar o comando `UPDATE` via JDBC pertence exclusivamente à camada `DAO`.
