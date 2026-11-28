# Documentação — User Story A.01 (Sprint 4)

## 1. Escopo Implementado
Implementação exclusiva da **User Story A.01**:
> Visualização de processos em andamento vinculados a um advogado, com consulta de fase atual, sincronização de movimentações com o DataJud, fallback para dados persistidos, seleção de processo, consulta de detalhes e histórico de movimentações.

Requisitos atendidos:
- Acesso à área de processos do advogado com validação de perfil (`ADVOGADO` ativo).
- Listagem apenas dos processos **em andamento** (`status_ativo = 1` e `fase_atual <> 'ARQUIVADO'`) vinculados ao advogado.
- Exibição das fases atuais (`POSTULATORIA`, `INSTRUTORIA`, `DECISORIA`, `RECURSAL`, `EXECUCAO`).
- Sincronização com DataJud com atualização e persistência local (sem duplicar movimentações).
- Fallback automático para os últimos dados salvos em caso de falha de comunicação, timeout ou resposta inválida, exibindo:
  > `Não foi possível sincronizar. Exibindo últimos dados salvos.`
- Lista vazia exibindo:
  > `Não há processos em andamento para exibir.`
- Seleção de processo com verificação de autorização do advogado, exibição dos detalhes e do histórico de movimentações ordenado.

## 2. Arquitetura (MVC + DAO + Service)
A implementação segue **MVC** com separação estrita da **camada DAO** (corrigindo a observação da Sprint 3) e do **serviço externo DataJud**:

| Camada | Pacote | Classes | Responsabilidade |
|---|---|---|---|
| **View (Boundary)** | `br.es1.a01.view` + `resources/static` | `PainelProcessosView`, `index.html`, `styles.css`, `app.js` | Interface demonstrável, endpoints HTTP da A.01 e exibição de listas, detalhes, avisos e erros. Não acessa banco nem DataJud diretamente. |
| **Controller** | `br.es1.a01.controller` | `ProcessoController`, `AcessoNaoAutorizadoException` | Orquestração da A.01, validação de autorização, coordenação da sincronização e fallback. |
| **Model (Entidades)** | `br.es1.a01.model` | `Usuario`, `TipoPerfil`, `Processo`, `FaseProcesso`, `MovimentacaoProcessual`, `ResultadoSincronizacao` | Entidades de domínio puras, sem lógica de SQL ou persistência. |
| **DAO (Persistência)** | `br.es1.a01.dao` | `DatabaseConnection`, `UsuarioDAO`/`Impl`, `ProcessoDAO`/`Impl`, `MovimentacaoProcessualDAO`/`Impl` | Acesso a dados via JDBC/SQLite: consultas, vínculos de autorização, atualização de fase/data e persistência idempotente de movimentações. |
| **Service (DataJud)** | `br.es1.a01.service` | `DataJudService`, `DataJudClientService`, `DataJudDemoProvider`, `DataJudServiceRouter`, `DataJudMode`, `DataJudException` | Integração externa desacoplada da persistência, separando explicitamente o cliente HTTP real do modo demonstrativo. |

## 3. Persistência (SQLite)
Os dados são persistidos em banco SQLite local (`data/es1_processos.db` por padrão, configurável via variável de ambiente `DB_URL`), sobrevivendo à reinicialização da aplicação.

Tabelas criadas automaticamente por `DatabaseConnection.inicializarSchema()`:
- `usuarios`
- `processos`
- `processo_advogados` (relacionamento N:N entre advogados e processos)
- `movimentacoes_processuais` (com restrição `UNIQUE (processo_id, data_hora, descricao)`)

Na primeira execução com banco vazio, `popularDadosDemonstracaoSeVazio()` insere dados de demonstração para:
- **Dra. Ana Silva (ID 1)**: 3 processos em andamento + 1 processo arquivado (filtrado fora da lista).
- **Dr. Carlos Souza (ID 2)**: 1 processo em andamento (ID 5).
- **Dra. Marina Costa (ID 3)**: 0 processos (cenário de lista vazia).
- **João Pereira (ID 4)**: perfil `CLIENTE` (cenário de acesso não autorizado).

## 4. Integração DataJud e Limitações Conhecidas
- **Integração Real (`DataJudClientService`)**: Implementada via `java.net.http.HttpClient` contra a API Pública do DataJud (CNJ), com timeout (5s), validação de status HTTP, tratamento de JSON inválido e mapeamento para `MovimentacaoProcessual` e `FaseProcesso`. Requer a variável de ambiente `DATAJUD_API_KEY` (nunca armazenada no repositório).
- **Modo Demonstração (`DataJudDemoProvider`)**: Explicitamente separado da integração real e rotulado na interface como *Dados de Demonstração*, permitindo simular **Sucesso** e **Falha / Fallback** durante a apresentação sem depender de chave de API ou disponibilidade externa.
- **Limitações conhecidas**:
  - A consulta real à API do DataJud não é executada automaticamente em testes unitários sem chave `DATAJUD_API_KEY` e acesso externo; o parser de payload JSON e o tratamento de erro são validados em `DataJudServiceTest`.
  - A inferência de `FaseProcesso` na API real é baseada em palavras-chave do nome da movimentação retornada pelo CNJ.
  - A autenticação completa de login/sessão pertence a outra User Story; para a demonstração da A.01, o advogado autenticado é selecionado na interface.

## 5. Como Executar a Aplicação
Pré-requisitos: **Java 21** e **Maven 3.9+**.

```bash
mvn compile exec:java
```

A aplicação inicia na porta `8080` (ou valor definido em `PORT`) e serve a interface da A.01 em `http://localhost:8080`.

Para usar a API real do DataJud:
```bash
export DATAJUD_API_KEY="sua-chave-publica-cnj"
mvn compile exec:java
```

## 6. Como Demonstrar os Cenários da A.01
1. **Listagem e fases atuais**: Selecione *Dra. Ana Silva* e clique em **Carregar Dados Salvos** (exibe 3 processos em andamento; o processo arquivado não aparece).
2. **Sincronização bem-sucedida**: Selecione *Modo Demonstração — Sucesso* e clique em **Sincronizar e Listar** (atualiza fases, data de sincronização e persiste novas movimentações no SQLite).
3. **Detalhes e histórico**: Clique em qualquer processo da lista para ver os detalhes e a linha do tempo de movimentações.
4. **Falha e Fallback**: Selecione *Modo Demonstração — Falha / Fallback* e clique em **Sincronizar e Listar** (exibe o aviso `"Não foi possível sincronizar. Exibindo últimos dados salvos."` mantendo os últimos dados persistidos).
5. **Lista vazia**: Selecione *Dra. Marina Costa* (exibe `"Não há processos em andamento para exibir."`).
6. **Acesso não autorizado**: Clique em **Testar Acesso Não Autorizado** (tenta acessar processo de outro advogado -> HTTP 403) ou selecione *João Pereira (CLIENTE)* (bloqueio por perfil -> HTTP 403).
7. **Persistência após reinicialização**: Após sincronizar, encerre o processo (`Ctrl+C`), execute `mvn compile exec:java` novamente e clique em **Carregar Dados Salvos** — as fases e movimentações sincronizadas permanecem gravadas no SQLite.

## 7. Como Executar os Testes
```bash
mvn test
```

## 8. Diagramas Atualizados (PlantUML)
- Diagrama de Classes (com camada DAO): `docs/diagramas/a01_classes_projeto.puml`
- Diagrama de Sequência (com camada DAO e fluxos alternativos): `docs/diagramas/a01_sequencia_projeto.puml`
