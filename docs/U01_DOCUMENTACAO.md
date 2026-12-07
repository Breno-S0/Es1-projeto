# Documentação Técnica — User Story U.01 (Realizar Login)

## 1. Objetivo da Funcionalidade
Permitir que usuários previamente cadastrados nos cinco perfis previstos na plataforma (**Administrador**, **Advogado**, **Secretário**, **Estagiário** e **Cliente**) realizem autenticação segura utilizando **nome de usuário ou e-mail** e senha, validando o status atual da conta no banco de dados e redirecionando cada perfil exclusivamente ao ambiente autorizado.

---

## 2. Regras de Negócio e Requisitos Atendidos
- **RNG-1 (Perfis e Permissões):** Controle de acesso diferenciado entre os cinco perfis do sistema.
- **RNG-5 (Isolamento do Portal do Cliente):** Bloqueio integral de rotas internas (`/interno/*` e `/admin/*`) para usuários do perfil `CLIENTE`, e bloqueio do Portal do Cliente (`/cliente/*`) para perfis internos.
- **U.01 — PC-1 (Unicidade de Credenciais):** Restrições `UNIQUE` nas colunas `username` e `email` da tabela `usuarios`.
- **U.01 — PC-2 / RNF-3 (Transporte HTTPS):** Suporte configurável a conector TLS (`TLSv1.3` / `TLSv1.2`) no servidor Jetty embarcado, cabeçalho `Strict-Transport-Security` e flag `Secure` no cookie de sessão quando `LAWHUB_SSL_ENABLED=true`.
- **U.01 — RN-1 e Fluxo Alternativo 1 (Campos Obrigatórios):** Retenção na tela de login com indicação `"Campo obrigatório"` quando identificador ou senha estão em branco.
- **U.01 — RN-2 e Fluxo Alternativo 2 (Mensagem Genérica de Segurança):** Retorno da mensagem única `"Usuário ou senha inválidos"` tanto para usuário inexistente quanto para senha incorreta, acompanhado de verificação fictícia BCrypt para mitigar enumeração por tempo de resposta (*timing attack*).
- **U.01 — RN-3 (Redirecionamento por Perfil):**
  - `CLIENTE` → `/cliente/documentos` (Portal do Cliente).
  - `ADVOGADO` → `/interno/processos` (Painel Interno — Processos e Quadro de Tarefas).
  - `ESTAGIARIO` → `/interno/tarefas` (Painel Interno restrito às tarefas atribuídas).
  - `SECRETARIO` → `/interno/secretaria` (Painel Inicial da Secretaria).
  - `ADMINISTRADOR` → `/admin/painel` (Painel Administrativo Inicial).
- **U.01 — RN-4 e Fluxo Alternativo 3 (Contas Inativas ou Bloqueadas):** Contas com `StatusConta.INATIVO` ou `StatusConta.BLOQUEADO` têm o acesso negado após validação das credenciais, exibindo `"Acesso bloqueado: perfil inativo. Entre em contato com a administração."`.
- **RNF-7 e RNF-11 (Autorização no Servidor e CSRF):** Sessão opaca persistida no servidor, cookie `HttpOnly` com `SameSite=Lax`, revalidação do perfil/status a cada requisição e validação de token CSRF em todas as requisições `POST`, `PUT`, `PATCH` e `DELETE`.

---

## 3. Classes Envolvidas e Responsabilidades

| Camada | Classe | Responsabilidade |
|---|---|---|
| **View (`<<boundary>>`)** | `LoginView` (`templates/login.html` + `static/js/login.js`) | Exibe o formulário de login (com opção de mostrar/ocultar senha), extrai parâmetros HTTP, gerencia o cookie de sessão e renderiza feedbacks de erro ou redirecionamentos HTTP 303. |
| **View (`<<boundary>>`)** | `PainelInicialView` (`templates/painel-secretaria.html`, `templates/painel-admin.html`) | Renderiza as telas iniciais coerentes para os perfis `SECRETARIO` e `ADMINISTRADOR`, fora do escopo funcional completo da Sprint 4. |
| **Security** | `FiltroAutenticacao` (`templates/erro-acesso.html`) | Intercepta todas as rotas protegidas antes dos controllers/views, valida a sessão ativa no servidor, verifica permissões de rota por `TipoPerfil` e exige token CSRF em operações mutáveis. |
| **Controller (`<<control>>`)** | `AutenticacaoController` | Coordena o fluxo de login, validação de campos, verificação de hash de senha, checagem de `StatusConta`, emissão de sessão, cálculo de rota de destino e encerramento de sessão (logout). |
| **Service (`<<service>>`)** | `SegurancaService` | Realiza geração e verificação de hashes BCrypt (`jBCrypt`), mitigação de *timing*, geração criptográfica (`SecureRandom` 256 bits) de tokens de sessão e CSRF, e comparação de CSRF em tempo constante (`MessageDigest.isEqual`). |
| **DAO (`<<dao>>`)** | `UsuarioDAO` | Consulta usuários por ID ou por `username`/`email` (`PreparedStatement` parametrizado) na tabela `usuarios`. |
| **DAO (`<<dao>>`)** | `SessaoAcessoDAO` | Registra sessões autenticadas, busca sessões ativas por token e invalida sessões no logout na tabela `sessoes_acesso`. |
| **Model (`<<entity>>`)** | `Usuario`, `SessaoAcesso`, `TipoPerfil`, `StatusConta` | Representam os dados e regras de domínio de conta, perfil, status cadastral e validade temporal da sessão. |
| **DTO (`<<dto>>`)** | `ResultadoLoginDTO` | Transporta o desfecho da autenticação (sucesso, rota, tokens ou motivo estruturado de falha) do `AutenticacaoController` para a `LoginView`. |

---

## 4. Fluxo de Execução Real
1. O usuário acessa `GET /login` → `LoginView.acessarPaginaLogin(ctx)` renderiza `templates/login.html`.
2. O usuário informa nome de usuário ou e-mail e senha (podendo alternar a visualização da senha via `login.js`) e envia `POST /login`.
3. `LoginView.submeterCredenciais(ctx)` invoca `AutenticacaoController.autenticarUsuario(identificador, senha)`.
4. Se algum campo estiver vazio, retorna `ResultadoLoginDTO.camposObrigatorios(...)` e a `LoginView` responde `HTTP 400` destacando `"Campo obrigatório"`.
5. `AutenticacaoController` consulta `UsuarioDAO.buscarPorEmailOuUsername(identificador)`.
6. Caso o usuário não exista, `SegurancaService.executarVerificacaoFicticia(senha)` é executado e retorna-se `"Usuário ou senha inválidos"` (`HTTP 401`).
7. Caso o usuário exista, `SegurancaService.verificarHashSenha(senha, usuario.getSenhaHash())` valida o hash BCrypt. Se inválido, retorna-se a mesma mensagem `"Usuário ou senha inválidos"` (`HTTP 401`).
8. Se a senha for válida, mas `usuario.getStatusConta() != StatusConta.ATIVO`, retorna-se `ResultadoLoginDTO.acessoBloqueado()` (`HTTP 403`).
9. Com credenciais válidas e conta ativa, `SegurancaService` gera `tokenSessao` e `csrfToken`, `SessaoAcessoDAO.registrarSessao(...)` grava o registro em `sessoes_acesso` e `LoginView` grava o cookie `LAWHUB_SESSION` (`HttpOnly`, `SameSite=Lax`) redirecionando ao painel do perfil.
10. No logout (`POST /logout` com `_csrf`), `SessaoAcessoDAO.encerrarSessao(token)` marca `ativa = 0` no SQLite e o cookie é removido.

---

## 5. Operações no Banco SQLite
- `SELECT * FROM usuarios WHERE LOWER(username) = LOWER(?) OR LOWER(email) = LOWER(?)` (`UsuarioDAO.buscarPorEmailOuUsername`).
- `INSERT INTO sessoes_acesso (usuario_id, token, csrf_token, data_hora_login, data_hora_expiracao, ativa) VALUES (?, ?, ?, ?, ?, 1)` (`SessaoAcessoDAO.registrarSessao`).
- `SELECT * FROM sessoes_acesso WHERE token = ? AND ativa = 1` (`SessaoAcessoDAO.buscarPorTokenAtivo`).
- `UPDATE sessoes_acesso SET ativa = 0 WHERE token = ?` (`SessaoAcessoDAO.encerrarSessao`).

---

## 6. Relação entre Diagramas e Implementação e Correções sobre a Sprint 3
- **Mapeamento da View:** A classe `<<boundary>> LoginView` existe fisicamente em `br.com.lawhub.view.LoginView` e delega a renderização visual ao template `templates/login.html` e ao script `static/js/login.js`.
- **Correções realizadas em relação à Sprint 3 (páginas 39, 50 e 51):**
  1. **Inclusão da Camada DAO (`UsuarioDAO` e `SessaoAcessoDAO`):** Na Sprint 3, `buscarPorEmailOuUsername` estava na entidade `Usuario` e `registrarSessao` estava na entidade `SessaoAcesso`. Ambos foram transferidos para DAOs dedicados com JDBC e `PreparedStatement`.
  2. **Remoção de métodos fictícios do diagrama:** Na página 50, `AutenticacaoController` continha `+ method1(Type): Type` e `+ method2(Type, Type): Type` residuais da ferramenta de modelagem, substituídos pelas operações reais de validação e encerramento de sessão.
  3. **Unificação da entidade `Usuario`:** Conciliou-se o atributo booleano `ativo` do diagrama geral (p. 39) com o enum `StatusConta` (`ATIVO`, `INATIVO`, `BLOQUEADO`) da U.01 (p. 50) e acrescentou-se `username` único exigido pela PC-1.
  4. **Substituição de `gerarTokenJWT` por token de sessão opaco no servidor:** Como o requisito exige invalidação imediata no logout e bloqueio instantâneo de contas inativadas pelo administrador, adotou-se sessão opaca persistida em `sessoes_acesso` em vez de JWT *stateless* irrevogável.
  5. **Separação dos ramos de senha inválida vs. conta inativa/bloqueada no diagrama de sequência:** Na página 51, os dois fluxos estavam agrupados em um único bloco `else`; na Sprint 4 foram separados conforme RN-2 e RN-4.

---

## 7. Roteiro de Demonstração Sugerido
1. Abrir `http://localhost:7070/login` e clicar em **Entrar** sem preencher os campos → demonstrar a validação `"Campo obrigatório"`.
2. Digitar `mariana.almeida` e uma senha errada, usando o botão **Mostrar/Ocultar** → demonstrar `"Usuário ou senha inválidos"`.
3. Entrar com conta inativa (`roberto.inativo` / `Inativo@2026`) ou bloqueada (`fernanda.bloqueada` / `Bloq@2026`) → demonstrar `"Acesso bloqueado: perfil inativo. Entre em contato com a administração."`.
4. Entrar como Cliente por e-mail (`carlos.mendes@cliente.demo.br` / `Cliente@2026`) → demonstrar redirecionamento ao Portal do Cliente (`/cliente/documentos`) e tentar acessar manualmente `http://localhost:7070/interno/processos` → demonstrar bloqueio `HTTP 403`.
5. Clicar em **Sair** e entrar como Advogada (`mariana.almeida` / `Adv@2026`), Estagiário (`lucas.ferreira` / `Estag@2026`), Secretária (`patricia.lima` / `Sec@2026`) e Administrador (`admin.lawhub` / `Admin@2026`).

---

## 8. Possíveis Perguntas do Professor e Respostas Técnicas
1. **Por que a mensagem de erro não informa se foi o usuário ou a senha que falhou?**
   Para atender à RN-2 e evitar enumeração de contas válidas por atacantes. Além disso, quando o usuário não existe no banco, `SegurancaService.executarVerificacaoFicticia` executa um cálculo BCrypt equivalente para evitar enumeração por diferença no tempo de resposta.
2. **Como o sistema impede que um cliente acesse rotas internas digitando a URL no navegador?**
   O `FiltroAutenticacao` executa no servidor antes de todas as rotas protegidas, recupera a `SessaoAcesso` pelo cookie `HttpOnly` no SQLite, recarrega o `Usuario` real via `UsuarioDAO` e valida a matriz `possuiPermissaoParaRota(TipoPerfil, path)`. Nenhum ID vindo do navegador é usado como prova de identidade.
3. **Por que foi usado token de sessão em banco em vez de JWT puro citado no rascunho da Sprint 3?**
   Porque tokens opacos persistidos em `sessoes_acesso` permitem revogação imediata no logout e bloqueio instantâneo caso o Administrador altere `status_conta` para `INATIVO` ou `BLOQUEADO`, sem aguardar expiração de token no cliente.
