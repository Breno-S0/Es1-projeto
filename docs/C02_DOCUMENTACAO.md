# Documentação Técnica — User Story C.02 (Enviar Documentos)

## 1. Objetivo da Funcionalidade
Permitir que o cliente autenticado acesse um **Portal do Cliente** completamente separado do ambiente interno de gestão para consultar solicitações documentais pendentes, acompanhar o histórico e os status de validação de arquivos enviados anteriormente e submeter um ou mais documentos em formato **PDF íntegro** vinculados a um processo ativo, armazenando-os com **criptografia em repouso AES-256-GCM** e notificando automaticamente o advogado responsável.

---

## 2. Regras de Negócio e Requisitos Atendidos
- **RNG-1 e RNG-5 (Portal Isolado do Cliente):** Interface exclusiva em `/cliente/documentos`, sem menu ou acesso às rotas internas do escritório.
- **C.02 — RN-1 e Distinção de `SOLICITADO`:**
  - Documentos efetivamente enviados pelo cliente iniciam obrigatoriamente com `StatusDocumento.AGUARDANDO_APROVACAO` e podem assumir `APROVADO` ou `REPROVADO` (com exibição do motivo da reprovação).
  - O estado `StatusDocumento.SOLICITADO` (previsto no diagrama da Sprint 3) é preservado especificamente para representar pedidos formais de documentos ainda pendentes de atendimento pelo cliente.
- **C.02 — RN-2 (Restrição Exclusiva a PDF e Aviso Prévio):** Exibição destacada antes do envio informando que somente arquivos PDF íntegros são aceitos.
- **C.02 — RN-3 e Fluxos Alternativos 1 e 2 (Validação Real no Servidor):**
  - Verificação binária do cabeçalho mágico `%PDF-` (rejeita arquivos de outros formatos mesmo se renomeados para `.pdf`, exibindo `"Formato inválido: apenas arquivos PDF são suportados."`).
  - Validação estrutural completa da árvore de páginas e tabela *xref* via **Apache PDFBox** (rejeita PDFs truncados ou corrompidos exibindo `"Arquivo PDF corrompido. Selecione um arquivo íntegro."`).
  - Limite máximo configurável de tamanho por arquivo (`10 MB` por padrão).
- **C.02 — RN-4 e Pós-Condição (Notificação Automática):** Envio de notificação persistida no SQLite ao advogado responsável/equipe do processo e registro de confirmação ao cliente (`"Envio concluído"`).
- **C.02 — RN-5 e Autorização (Vínculo com Processo Ativo):** O servidor valida em `ProcessoDAO.possuiAcessoClienteAtivo` se o processo pertence ao cliente autenticado e não está arquivado, bloqueando acesso a processos e arquivos de terceiros.
- **RNF-1 e RNF-11 (Criptografia em Repouso AES-256-GCM):** Arquivos validados são criptografados com chave externa de 256 bits (nunca incluída no repositório Git), IV aleatório de 96 bits por arquivo, tag de autenticação GCM de 128 bits e verificação de integridade `SHA-256`.

---

## 3. Classes Envolvidas e Responsabilidades

| Camada | Classe | Responsabilidade |
|---|---|---|
| **View (`<<boundary>>`)** | `DocumentoView` (`templates/documentos-cliente.html` + `static/js/documentos.js`) | Renderiza o Portal do Cliente, processa o upload `multipart/form-data` (`POST /cliente/documentos/enviar`) e disponibiliza a visualização/download autenticado (`GET /cliente/documentos/{id}/download`). |
| **Controller (`<<control>>`)** | `DocumentoController` | Verifica a identidade e o vínculo ativo do cliente com o processo, coordena validação e criptografia em `ArquivoService`, comanda a persistência em `DocumentoDAO`, aciona `NotificacaoService` e protege o download autorizado. |
| **Service (`<<service>>`)** | `ArquivoService` | Valida assinatura binária `%PDF-` e integridade estrutural via Apache PDFBox (`Loader.loadPDF`), criptografa/descriptografa com `AES/GCM/NoPadding`, calcula hash `SHA-256` e descarta arquivos órfãos em caso de falha. |
| **Service (`<<service>>`)** | `NotificacaoService` | Notifica o advogado responsável pelo processo e confirma o recebimento ao cliente (`notificarNovoDocumento`). |
| **DAO (`<<dao>>`)** | `DocumentoDAO` | Lista solicitações e documentos do cliente, busca por ID e executa persistência transacional (`salvarDocumentosEnviados`), atualizando solicitações `SOLICITADO` atendidas para `AGUARDANDO_APROVACAO` ou inserindo novos registros. |
| **DAO (`<<dao>>`)** | `ProcessoDAO`, `UsuarioDAO` | Recuperam os processos ativos do cliente (`buscarAtivosPorCliente`) e validam permissões de envio e leitura. |
| **Model (`<<entity>>`)** | `Documento`, `Processo`, `StatusDocumento` | Representam os metadados do documento, referência ao artefato criptografado, IV, hash SHA-256 e status de validação. |
| **DTO (`<<dto>>`)** | `ArquivoUploadDTO`, `ResultadoEnvioDocumentoDTO` | Desacoplam os bytes recebidos da camada HTTP e transportam códigos padronizados e mensagens de validação do controller para a view. |

---

## 4. Fluxo de Execução Real
1. O cliente autenticado acessa `GET /cliente/documentos` → `DocumentoView.acessarAbaDocumentos(ctx)` obtém os processos ativos (`listarProcessosAtivosCliente`) e separa `listarDocumentos(idCliente)` em **Solicitações Pendentes** (`SOLICITADO`) e **Histórico de Documentos Enviados** (`AGUARDANDO_APROVACAO`, `APROVADO`, `REPROVADO`).
2. O cliente seleciona um processo ativo (ou clica em **Atender pedido** em uma solicitação pendente), escolhe um ou mais arquivos PDF e aciona **Enviar documento(s)** (`POST /cliente/documentos/enviar` com `_csrf`).
3. `DocumentoController.processarEnvio(...)` valida `ProcessoDAO.possuiAcessoClienteAtivo(idProcesso, idCliente)`.
4. `ArquivoService.validarFormatoPDF(arquivos)` inspeciona o cabeçalho `%PDF-` e carrega a estrutura com `Loader.loadPDF`:
   - Formato inválido → retorna código `2` (`"Formato inválido: apenas arquivos PDF são suportados."`).
   - PDF corrompido → retorna código `3` (`"Arquivo PDF corrompido. Selecione um arquivo íntegro."`).
5. Sendo íntegros, cada PDF é cifrado via `ArquivoService.criptografarArquivo` (`AES-256-GCM`) e gravado em `data/documentos_criptografados/<uuid>.pdf.enc`.
6. `DocumentoDAO.salvarDocumentosEnviados` grava os metadados no SQLite em transação única com status `AGUARDANDO_APROVACAO`.
7. `NotificacaoService.notificarNovoDocumento` registra notificação para o advogado responsável e para o cliente, exibindo `"Envio concluído"`.

---

## 5. Operações no Banco SQLite
- Listagem de documentos e solicitações do cliente (`SELECT ... FROM documentos d JOIN processos p ... WHERE d.cliente_id = ?`).
- Validação de acesso a processo ativo (`SELECT 1 FROM processos p WHERE p.id = ? AND p.status_ativo = 1 AND p.fase_atual <> 'ARQUIVADO' AND ...`).
- Transação de envio (`UPDATE documentos SET ... status = 'AGUARDANDO_APROVACAO' WHERE id = ? AND status = 'SOLICITADO'` e/ou `INSERT INTO documentos (...) VALUES (...)`).
- Inserção de notificações (`INSERT INTO notificacoes (...) VALUES (...)`).

---

## 6. Relação entre Diagramas e Implementação e Correções sobre a Sprint 3
- **Confirmação da Análise da Sprint 3 (páginas 53 e 54):** Diferentemente de A.01, A.04 e U.01, a C.02 **já apresentava `DocumentoDAO`** na Sprint 3.
- **Correções e aprimoramentos aplicados na Sprint 4:**
  1. **Inclusão de `ProcessoDAO` e `UsuarioDAO` no `DocumentoController`:** Na Sprint 3, `processarEnvio(idProcesso, arquivos)` não recebia `idCliente` nem consultava `ProcessoDAO`, o que permitiria envio para processos de terceiros ou arquivados. Corrigiu-se a assinatura para validar o vínculo no servidor.
  2. **Uso de `ArquivoUploadDTO` e `ResultadoEnvioDocumentoDTO`:** Substituíram-se referências diretas a `java.io.File` temporário não protegido e códigos inteiros soltos por DTOs explícitos mantendo compatibilidade semântica com os códigos `1`, `2` e `3` de `validarFormatoPDF`.
  3. **Metadados criptográficos em `Documento`:** Adicionaram-se `caminhoCriptografado`, `ivBase64`, `hashSha256` e `tamanhoBytes` para suportar AES-256-GCM auditável.

---

## 7. Roteiro de Demonstração Sugerido
*(Arquivos prontos em `docs/demonstracao/arquivos-teste/`)*
1. Entrar como cliente `carlos.mendes` (`Cliente@2026`) → observar o Portal do Cliente separado, o aviso de restrição a PDF, as 2 solicitações pendentes (`SOLICITADO`) e o histórico contendo documentos `Aprovado`, `Reprovado` (com motivo visível) e `Aguardando aprovação`.
2. Selecionar um processo ativo e tentar enviar `anotacao-formato-invalido.txt` e depois `falso-pdf-extensao-adulterada.pdf` → demonstrar `"Formato inválido: apenas arquivos PDF são suportados."`.
3. Tentar enviar `documento-pdf-corrompido.pdf` → demonstrar `"Arquivo PDF corrompido. Selecione um arquivo íntegro."`.
4. Clicar em **Atender pedido** em uma solicitação pendente, selecionar `comprovante-residencia-ficticio.pdf` e enviar → demonstrar a mensagem `"Envio concluído"`, a transição da solicitação para o histórico com status **Aguardando aprovação** e a abertura do PDF descriptografado em **Abrir PDF**.
5. Abrir o arquivo `.pdf.enc` correspondente na pasta `data/documentos_criptografados/` em um editor de texto para comprovar que o conteúdo em disco está totalmente ilegível/criptografado, e depois entrar como `mariana.almeida` para visualizar a notificação recebida no sino superior!

---

## 8. Possíveis Perguntas do Professor e Respostas Técnicas
1. **Por que verificar apenas a extensão `.pdf` ou o `Content-Type` enviado pelo navegador não é suficiente?**
   Porque tanto o nome do arquivo quanto o cabeçalho MIME são controlados pelo cliente e podem ser facilmente forjados. O `ArquivoService` valida os bytes mágicos `%PDF-` e executa o *parsing* completo da estrutura PDF com o Apache PDFBox no servidor.
2. **Onde fica armazenada a chave AES-256 e por que usar o modo GCM?**
   A chave fica fora do código-fonte e fora do versionamento Git (lida da variável de ambiente `LAWHUB_AES_KEY` ou do arquivo ignorado `data/keys/aes-master.key`). O modo **GCM (Galois/Counter Mode)** fornece criptografia autenticada (AEAD): além de confidencialidade, valida uma tag de autenticação de 128 bits que detecta qualquer adulteração do arquivo criptografado em disco.
3. **Como o estado `SOLICITADO` convive com os três status da RN-1?**
   `SOLICITADO` representa uma pendência cadastrada pelo advogado (integração mínima com A.05) antes que exista um PDF enviado pelo cliente. Assim que o cliente envia o PDF correspondente, o documento passa a ter arquivo criptografado e assume o status inicial obrigatório de validação `AGUARDANDO_APROVACAO`.
