# Matriz de Rastreabilidade — Lawhub (Sprint 4)

Esta matriz relaciona os Requisitos Funcionais (User Stories), Regras de Negócio Globais (RNG) e Requisitos Não Funcionais (RNF) definidos na documentação oficial com as classes, métodos, interfaces web e testes automatizados implementados, identificando explicitamente o status de atendimento no protótipo.

---

## 1. User Stories da Sprint 4 (Escopo Principal)

| Código | User Story / Regras Principais | Status | Classes Principais | Métodos-Chave | Telas / Templates | Testes Automatizados |
|---|---|---|---|---|---|---|
| **U.01** | Realizar login para os 5 perfis (username ou e-mail, validação de campos, erro genérico, bloqueio de inativo/bloqueado, sessão, CSRF, logout, redirecionamento) | **Atendido** | `LoginView`, `AutenticacaoController`, `SegurancaService`, `UsuarioDAO`, `SessaoAcessoDAO`, `FiltroAutenticacao`, `Usuario`, `SessaoAcesso`, `ResultadoLoginDTO` | `autenticarUsuario`, `determinarRotaPerfil`, `verificarHashSenha`, `validarTokenCsrf`, `verificarAcessoRotaProtegida`, `encerrarSessao` | `templates/login.html`, `templates/erro-acesso.html`, `templates/painel-secretaria.html`, `templates/painel-admin.html` | `U01AutenticacaoTest` (4 casos de teste completos) |
| **A.01** | Visualizar processos em andamento do advogado, fases processuais (RNG-7), sincronização DataJud, detalhes, linha do tempo e contingência local | **Atendido** | `PainelProcessosView`, `ProcessoController`, `DataJudService`, `ProcessoDAO`, `MovimentacaoProcessualDAO`, `Processo`, `MovimentacaoProcessual`, `FaseProcesso` | `listarProcessosAdvogado`, `sincronizarMovimentacoesDetalhado`, `buscarAtualizacoesExternas`, `obterDetalhesProcesso`, `obterMovimentacoesProcesso`, `salvarMovimentacoes` | `templates/processos.html`, `static/js/processos.js` | `A01ProcessosTest` (4 casos de teste completos) |
| **A.04** | Gerenciar tarefas e fluxo de trabalho interno em quadro Kanban (Atribuída, Em andamento, Concluída), criação, edição, filtro de equipe por processo e tempo real SSE | **Atendido** | `QuadroTarefasView`, `TarefaController`, `TarefaDAO`, `ProcessoDAO`, `UsuarioDAO`, `NotificacaoService`, `Tarefa`, `StatusTarefa`, `DadosFormularioDTO` | `carregarQuadroTarefas`, `obterDadosFormularioTarefa`, `criarTarefa`, `alterarStatusTarefa`, `editarTarefa`, `registrarClienteTempoReal` | `templates/tarefas.html`, `static/js/tarefas.js` | `A04TarefasTest` (3 casos de teste incluindo SSE e pós-restart) |
| **C.02** | Enviar documentos PDF íntegros no Portal do Cliente, validação PDFBox, criptografia AES-256-GCM em repouso, solicitações `SOLICITADO`, histórico e notificações | **Atendido** | `DocumentoView`, `DocumentoController`, `ArquivoService`, `DocumentoDAO`, `ProcessoDAO`, `NotificacaoService`, `Documento`, `StatusDocumento` | `listarDocumentos`, `processarEnvio`, `validarFormatoPDF`, `criptografarArquivo`, `descriptografarConteudoAutorizado`, `notificarNovoDocumento` | `templates/documentos-cliente.html`, `static/js/documentos.js` | `C02DocumentosTest` (4 casos de teste) + `A04TarefasTest` (persistência PDF) |

---

## 2. Regras de Negócio Globais (RNG)

| ID | Descrição Resumida | Status | Implementação / Observação |
|---|---|---|---|
| **RNG-1** | Cinco perfis com controles de acesso específicos | **Atendido** | `TipoPerfil`, `FiltroAutenticacao.possuiPermissaoParaRota`, `AutenticacaoController.determinarRotaPerfil`. |
| **RNG-2** | Classificação de prazos por cores (Verde > 7d, Amarelo 4–7d, Vermelho <= 3d/vencido) e alertas | **Parcialmente Atendido** | Classificação por cores implementada em `Tarefa.getNivelUrgenciaPrazo()` e nos cartões do Kanban (A.04). O módulo completo de prazos processuais (A.03 / S.02) está fora do escopo da Sprint 4. |
| **RNG-3** | Equipe Jurídica por processo e estrutura/status das tarefas Kanban | **Atendido** | Tabela `processo_usuarios`, `ProcessoDAO.obterMembrosEquipe`, `ProcessoDAO.possuiAcessoEquipeJuridica`, `TarefaController` e `StatusTarefa`. |
| **RNG-4** | Busca automática de movimentações via DataJud no painel principal | **Atendido** | `DataJudService` + `ProcessoController.sincronizarMovimentacoesDetalhado` acionado em `PainelProcessosView.acessarAreaProcessos`. |
| **RNG-5** | Separação total entre gestão interna e Portal do Cliente | **Atendido** | `FiltroAutenticacao` bloqueia `CLIENTE` em `/interno/*` e `/admin/*` (`HTTP 403`) e utiliza layout exclusivo em `templates/documentos-cliente.html`. |
| **RNG-6** | Operação estritamente Web via navegador | **Parcialmente Atendido** | Aplicação 100% Web acessada via navegador sobre Javalin/Jetty; na demonstração acadêmica executa em servidor local em vez de infraestrutura remota em nuvem. |
| **RNG-7** | Fases processuais definidas e coleta de movimentações via DataJud | **Atendido** | Enum `FaseProcesso` com as 6 fases exatas e classificação automática em `DataJudService.classificarFasePorMovimento`. |

---

## 3. Requisitos Não Funcionais (RNF)

| ID | Descrição Resumida | Status | Implementação / Limitação |
|---|---|---|---|
| **RNF-1** | Criptografia em repouso (AES-256) dos PDFs enviados | **Parcialmente Atendido** | **Atendido integralmente para os PDFs da C.02** via `AES-256-GCM` com chave externa (`ArquivoService`). Os metadados textuais de processos no SQLite local permanecem em tabela relacional padrão (em produção recomenda-se SQLCipher / disco criptografado). |
| **RNF-2** | Disponibilidade mínima de 99% ao mês | **Fora do Escopo do Protótipo** | Depende de hospedagem em ambiente de produção redundante e monitoramento contínuo, não verificável em protótipo acadêmico local. |
| **RNF-3** | Utilização de HTTPS na comunicação | **Parcialmente Atendido** | Suporte real a conector TLS (`TLSv1.3`/`TLSv1.2`), cookie `Secure` e HSTS implementado em `LawhubApp` via `LAWHUB_SSL_ENABLED=true`. Por padrão, em desenvolvimento local sem certificado instalado no navegador, executa em HTTP na porta `7070`. |
| **RNF-4** | Interface responsiva (computadores, tablets e celulares) | **Atendido** | Layout fluido com CSS Grid/Flexbox e *media queries* para `1080px` e `780px` em `static/css/lawhub.css`. |
| **RNF-5** | Conformidade WCAG 2.2 nível AA | **Parcialmente Atendido** | Rótulos `<label>`, atributos `aria-*`, alto contraste em paleta escura, foco visível e alternativa por teclado (`<select>`) ao *drag and drop* implementados; entretanto, não foi realizada auditoria formal certificada de todos os critérios WCAG 2.2 AA. |
| **RNF-6** | Interface exclusivamente em Português do Brasil (pt-BR) | **Atendido** | Todos os templates HTML, mensagens de validação, status, datas (`dd/MM/yyyy`) e notificações estão em `pt-BR`. |
| **RNF-7** | Restrição de acesso a funcionalidades e dados por perfil | **Atendido** | Verificado no servidor em `FiltroAutenticacao`, `ProcessoController`, `TarefaController` e `DocumentoController`. |
| **RNF-8** | Cópias de segurança automáticas a cada 24h por 30 dias | **Fora do Escopo do Protótipo** | Requisito operacional de infraestrutura/produção (rotinas agendadas de backup externo). |
| **RNF-9** | Registro de operações relevantes (usuário, data/hora e ação) | **Parcialmente Atendido** | Sessões (`data_hora_login`), criações/edições de tarefas (`criado_em`, `atualizado_em`, `criador_id`), envios de documentos (`data_envio`, `cliente_id`) e notificações são registrados com data/hora e autor; trilha completa de auditoria administrativa pertence a `AD.01`. |
| **RNF-10** | Armazenamento e processamento em servidores remotos via web | **Parcialmente Atendido** | Arquitetura cliente-servidor Web pronta para implantação remota, executada localmente para avaliação acadêmica. |
| **RNF-11** | Confidencialidade contra acessos não autorizados | **Atendido** | Senhas com BCrypt, sessões `HttpOnly`, proteção CSRF, AES-256-GCM nos PDFs e checagem de propriedade/vínculo de processo em todos os endpoints. |
| **RNF-12** | Tempo de resposta até 3 segundos em 95% das requisições | **Parcialmente Atendido** | Em execução local, páginas e APIs respondem em dezenas de milissegundos e o `DataJudService` possui timeout configurável; teste de carga distribuída não fez parte do escopo. |

---

## 4. Demais User Stories do Produto (Contexto Geral)

| Código | Descrição | Status na Sprint 4 |
|---|---|---|
| **E.01** | Estagiário visualizar e atualizar status das tarefas atribuídas | **Integrado à A.04 / U.01** (estagiário autentica, visualiza apenas suas tarefas e altera status em tempo real). |
| **A.05** | Advogado solicitar e aprovar/reprovar documentos do cliente | **Integração Mínima de Demonstração** (dados iniciais de solicitações `SOLICITADO`, aprovações e reprovações + notificações ao advogado em `C.02`). |
| **S.01 / AD.01** | Direcionamento pela secretaria e gestão de cadastros pelo administrador | **Tela Inicial Coerente** (`painel-secretaria.html` e `painel-admin.html` para redirecionamento do login `U.01`, sem CRUD completo). |
| **C.01, C.03, A.02, A.03, S.02** | Fases para cliente, honorários e módulo completo de prazos | **Fora do Escopo da Sprint 4**. |
