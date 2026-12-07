# Lawhub — Plataforma Jurídica Web (Sprint 4)

Trabalho acadêmico desenvolvido para a disciplina de **Engenharia de Software 1** da **Universidade Federal de São Carlos (UFSCar)**.

O **Lawhub** é uma aplicação web monolítica integrada em arquitetura **MVC + DAO** destinada à gestão de processos jurídicos, fluxo colaborativo de tarefas em quadro Kanban e envio seguro de documentos por clientes em portal dedicado.

Esta entrega implementa de forma integrada as quatro *user stories* da **Sprint 4**:
- **U.01 — Realizar login:** Autenticação segura por nome de usuário ou e-mail para os cinco perfis do sistema, BCrypt, sessões no servidor, proteção CSRF, controle de acesso por perfil e logout.
- **A.01 — Visualizar processos em andamento:** Painel de processos vinculados à equipe jurídica do advogado, fases processuais do CNJ, histórico de movimentações e integração resiliente com a API do DataJud (modo real via `HttpClient` e modo simulado de demonstração claramente identificado).
- **A.04 — Gerenciar tarefas e fluxo de trabalho interno:** Quadro Kanban com três colunas (*Atribuída*, *Em andamento* e *Concluída*), criação e edição completas, seletor dinâmico de responsáveis autorizados por processo, *drag and drop*, seletor acessível e sincronização em tempo real via **Server-Sent Events (SSE)**.
- **C.02 — Enviar documentos:** Portal isolado do cliente com solicitações pendentes (`SOLICITADO`), histórico de validação, verificação binária e estrutural de PDFs via **Apache PDFBox**, criptografia em repouso **AES-256-GCM** e notificação automática ao advogado responsável.

---

## 1. Stack Tecnológica

- **Linguagem:** Java 21 (LTS)
- **Gerenciamento de Build e Dependências:** Apache Maven
- **Persistência:** SQLite (`sqlite-jdbc`) com JDBC puro, `PreparedStatement`, chaves estrangeiras ativas (`PRAGMA foreign_keys = ON`) e padrão **DAO**
- **Camada Web MVC:** Javalin 6 + Thymeleaf 3 + HTML5, CSS3 e JavaScript puro (ES6+)
- **Segurança:** `jBCrypt` (hash de senhas), `AES/GCM/NoPadding` 256 bits (`javax.crypto`), sessões `HttpOnly` no servidor e proteção CSRF
- **Validação de PDF:** Apache PDFBox 3
- **Testes Automatizados:** JUnit 5
- **Modelagem UML:** PlantUML (`.puml` editáveis + exportações `.svg` e `.png`)

---

## 2. Pré-requisitos

- **JDK 21** instalado e configurado no `PATH` (`java -version`)
- **Apache Maven 3.9+** instalado e configurado no `PATH` (`mvn -version`)
- Compatível com **Windows** e **Linux**

---

## 3. Instruções de Instalação e Execução

### Clonar / Acessar o projeto e compilar
No terminal (PowerShell/CMD no Windows ou Bash no Linux), a partir da raiz do projeto (`onde está o pom.xml`):

```bash
mvn clean package
```

### Executar apenas os testes automatizados
```bash
mvn test
```

### Iniciar a aplicação (Windows e Linux)

**Opção 1 — Via Maven:**
```bash
mvn exec:java
```

**Opção 2 — Via JAR empacotado (após `mvn package`):**
```bash
java -jar target/lawhub-1.0.0-SPRINT4.jar
```

### Endereço local padrão
Abra no navegador:
- `http://localhost:7070`

Na primeira execução, o Lawhub cria automaticamente:
1. O banco SQLite em `data/lawhub.db` (preservando os dados nas reinicializações seguintes, sem sobrescrevê-los).
2. Uma chave local `AES-256` em `data/keys/aes-master.key` (ignorada pelo `.gitignore`).
3. Os arquivos PDF válidos, inválidos e corrompidos para demonstração da `C.02` em `docs/demonstracao/arquivos-teste/`.

---

## 4. Configuração Externa (Banco, DataJud, Criptografia e HTTPS)

Você pode configurar o sistema por **variáveis de ambiente** ou copiando `config/lawhub.properties.example` para `config/local.properties` (arquivo ignorado pelo Git):

### Banco de Dados SQLite
- Variável `LAWHUB_DB_PATH` ou propriedade `lawhub.db.path` (padrão: `data/lawhub.db`).
- Para reiniciar a base do zero em testes manuais, basta parar o servidor e remover o arquivo `data/lawhub.db`.

### Integração com a API do DataJud (A.01)
- `DATAJUD_MODO` (`lawhub.datajud.modo`):
  - `SIMULADO` *(padrão para avaliação acadêmica offline)*: executa o mesmo pipeline JSON do serviço real sobre cargas simuladas do CNJ, exibindo um selo explícito **"DataJud: Modo de Demonstração (Simulado)"** na interface.
  - `REAL`: realiza chamadas HTTP POST reais via `HttpClient` para `https://api-publica.datajud.cnj.jus.br/api_publica_{tribunal}/_search` utilizando a chave pública configurada em `DATAJUD_API_KEY` e timeout definido em `DATAJUD_TIMEOUT_SECONDS` (padrão: `5` segundos).
  - `INDISPONIVEL`: simula queda da API externa para demonstrar a preservação dos dados locais e o alerta de possível defasagem.

### Criptografia AES-256-GCM (C.02)
- `LAWHUB_AES_KEY`: chave de 32 bytes codificada em Base64 (opcional; caso omitida em ambiente local, utiliza/gera `data/keys/aes-master.key`, nunca versionada no repositório).
- `LAWHUB_STORAGE_DIR` (`lawhub.storage.dir`): diretório local protegido onde os arquivos `.pdf.enc` cifrados são gravados (padrão: `data/documentos_criptografados`).

### Diferença entre HTTP Local (Desenvolvimento) e HTTPS Seguro (Produção)
- **Execução local padrão:** por conveniência de avaliação local sem alertas de certificado autoassinado no navegador, a aplicação inicia em **HTTP** (`http://localhost:7070`). A tela de login identifica honestamente esse estado como `Ambiente Local (HTTP)`.
- **Execução com HTTPS nativo habilitado:** o servidor Jetty embarcado possui conector TLS (`TLSv1.3` / `TLSv1.2`), cookie `Secure` e cabeçalho `HSTS` prontos. Para testar HTTPS localmente:
  ```bash
  keytool -genkeypair -alias lawhub -keyalg RSA -keysize 2048 -storetype PKCS12 -keystore data/keys/lawhub-keystore.p12 -validity 365 -storepass SenhaLocal123 -dname "CN=localhost, OU=ES1, O=UFSCar, L=SaoCarlos, ST=SP, C=BR"
  ```
  E inicie definindo `LAWHUB_SSL_ENABLED=true`, `LAWHUB_SSL_PORT=7443`, `LAWHUB_KEYSTORE_PATH=data/keys/lawhub-keystore.p12` e `LAWHUB_KEYSTORE_PASSWORD=SenhaLocal123` (acessível em `https://localhost:7443`). Em produção real, recomenda-se certificado válido emitido por Autoridade Certificadora (ex.: Let's Encrypt) diretamente ou via *reverse proxy* TLS.

---

## 5. Credenciais Fictícias de Demonstração

> **Aviso importante:** Todas as contas, nomes, números OAB, CPFs/CNPJs e processos abaixo são **exclusivamente fictícios** para demonstração acadêmica. **Não são credenciais reais ou de produção.**

| Perfil | Usuário (`username`) | E-mail | Senha | Observação para Demonstração |
|---|---|---|---|---|
| **Advogado 1** | `mariana.almeida` | `mariana.almeida@lawhub.demo.br` | `Adv@2026` | Equipe Cível/Empresarial (3 processos em andamento + 1 arquivado + tarefas Kanban) |
| **Advogado 2** | `rafael.costa` | `rafael.costa@lawhub.demo.br` | `Adv@2026` | Equipe Trabalhista (vínculos distintos para testar restrição de acesso entre equipes) |
| **Advogado 3** | `camila.rocha` | `camila.rocha@lawhub.demo.br` | `Adv@2026` | Sem processos em andamento (demonstra o Fluxo Alternativo 1 da A.01) |
| **Estagiário 1** | `lucas.ferreira` | `lucas.ferreira@lawhub.demo.br` | `Estag@2026` | Vinculado a processos selecionados; visualiza e move suas tarefas em tempo real |
| **Estagiário 2** | `beatriz.santos` | `beatriz.santos@lawhub.demo.br` | `Estag@2026` | Vinculada apenas à equipe trabalhista |
| **Cliente 1** | `carlos.mendes` | `carlos.mendes@cliente.demo.br` | `Cliente@2026` | Portal do Cliente com solicitações `SOLICITADO` e histórico nos 3 status de validação |
| **Cliente 2** | `horizonte.ltda` | `contato@horizonte.demo.br` | `Cliente@2026` | Segundo cliente com processos próprios (demonstra isolamento de dados) |
| **Secretário** | `patricia.lima` | `patricia.lima@lawhub.demo.br` | `Sec@2026` | Redireciona para tela inicial da Secretaria |
| **Administrador** | `admin.lawhub` | `admin@lawhub.demo.br` | `Admin@2026` | Redireciona para tela inicial do Painel Administrativo |
| **Inativo** | `roberto.inativo` | `roberto.silva@lawhub.demo.br` | `Inativo@2026` | Conta inativada — demonstra bloqueio `U.01 RN-4` |
| **Bloqueado** | `fernanda.bloqueada` | `fernanda.souza@cliente.demo.br` | `Bloq@2026` | Conta bloqueada — demonstra bloqueio `U.01 RN-4` |

---

## 6. Organização da Arquitetura

```text
├── config/lawhub.properties.example     # Modelo de configuração externa sem segredos
├── docs/
│   ├── U01_DOCUMENTACAO.md              # Documentação técnica detalhada da U.01
│   ├── A01_DOCUMENTACAO.md              # Documentação técnica detalhada da A.01
│   ├── A04_DOCUMENTACAO.md              # Documentação técnica detalhada da A.04
│   ├── C02_DOCUMENTACAO.md              # Documentação técnica detalhada da C.02
│   ├── MATRIZ_RASTREABILIDADE.md        # Rastreabilidade Requisitos x Código x Testes
│   ├── demonstracao/arquivos-teste/     # PDFs válidos, falsos e corrompidos gerados para C.02
│   └── diagramas/                       # 9 diagramas PlantUML (.puml) + exportações .svg e .png
├── src/main/java/br/com/lawhub/
│   ├── config/                          # AppConfig, DatabaseManager, DatabaseInitializer
│   ├── model/ & model/enums/            # Entidades de domínio e enumerações
│   ├── dao/                             # Persistência SQLite via JDBC PreparedStatement
│   ├── service/                         # Segurança, DataJud, Criptografia/PDF e Notificações
│   ├── dto/                             # Objetos de transferência entre camadas
│   ├── security/                        # Filtro de sessão, autorização por perfil e CSRF
│   ├── controller/                      # Orquestração dos casos de uso (sem SQL e sem HTML)
│   ├── view/                            # Classes boundary HTTP/SSE acopladas aos templates
│   ├── LawhubApp.java                   # Composição por injeção de dependência via construtor
│   └── Main.java                        # Ponto de entrada da aplicação
├── src/main/resources/
│   ├── database/schema.sql              # Esquema relacional unificado SQLite
│   ├── templates/                       # Templates HTML5 Thymeleaf (pt-BR)
│   └── static/css/ & static/js/         # Folha de estilos e scripts de interface
└── src/test/java/br/com/lawhub/         # Suíte automatizada JUnit 5
```

---

## 7. Limitações Conhecidas do Protótipo

- **Escopo funcional focado na Sprint 4:** As estórias `AD.01`, `S.01`, `S.02`, `A.02`, `A.03`, `A.05` (fluxo completo de análise pelo advogado), `C.01` e `C.03` não fazem parte do escopo de implementação desta sprint; perfis como Secretário e Administrador possuem telas iniciais reais de consulta para demonstrar o redirecionamento da `U.01`, sem botões decorativos inoperantes.
- **Infraestrutura de produção não incluída:** Requisitos operacionais como disponibilidade mensal de 99% (`RNF-2`), rotina automatizada de backups diários com retenção de 30 dias (`RNF-8`), hospedagem em servidores remotos em nuvem (`RNF-10`) e auditoria formal completa de acessibilidade `WCAG 2.2 AA` (`RNF-5`) estão parcialmente atendidos ou fora do escopo verificável em ambiente acadêmico local, conforme detalhado em [`docs/MATRIZ_RASTREABILIDADE.md`](docs/MATRIZ_RASTREABILIDADE.md).
