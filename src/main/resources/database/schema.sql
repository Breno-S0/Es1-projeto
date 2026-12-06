-- Esquema SQLite unificado do Lawhub (Sprint 4)
PRAGMA foreign_keys = ON;

CREATE TABLE IF NOT EXISTS usuarios (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    username TEXT NOT NULL UNIQUE,
    nome TEXT NOT NULL,
    email TEXT NOT NULL UNIQUE,
    senha_hash TEXT NOT NULL,
    tipo_perfil TEXT NOT NULL CHECK (tipo_perfil IN ('ADMINISTRADOR', 'ADVOGADO', 'SECRETARIO', 'ESTAGIARIO', 'CLIENTE')),
    status_conta TEXT NOT NULL CHECK (status_conta IN ('ATIVO', 'INATIVO', 'BLOQUEADO')),
    cpf_cnpj TEXT,
    telefone TEXT,
    numero_oab TEXT,
    area_atuacao TEXT,
    carga_horaria_semanal INTEGER,
    criado_em TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS sessoes_acesso (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    usuario_id INTEGER NOT NULL,
    token TEXT NOT NULL UNIQUE,
    csrf_token TEXT NOT NULL,
    data_hora_login TEXT NOT NULL,
    data_hora_expiracao TEXT NOT NULL,
    ativa INTEGER NOT NULL DEFAULT 1 CHECK (ativa IN (0, 1)),
    FOREIGN KEY (usuario_id) REFERENCES usuarios(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS processos (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    numero_cnj TEXT NOT NULL UNIQUE,
    titulo TEXT NOT NULL,
    descricao TEXT,
    tribunal TEXT NOT NULL DEFAULT 'TJSP',
    classe_processual TEXT,
    fase_atual TEXT NOT NULL CHECK (fase_atual IN ('POSTULATORIA', 'INSTRUTORIA', 'DECISORIA', 'RECURSAL', 'EXECUCAO', 'ARQUIVADO')),
    status_ativo INTEGER NOT NULL DEFAULT 1 CHECK (status_ativo IN (0, 1)),
    data_abertura TEXT NOT NULL,
    ultima_atualizacao_datajud TEXT,
    cliente_id INTEGER,
    advogado_responsavel_id INTEGER,
    FOREIGN KEY (cliente_id) REFERENCES usuarios(id),
    FOREIGN KEY (advogado_responsavel_id) REFERENCES usuarios(id)
);

CREATE TABLE IF NOT EXISTS processo_usuarios (
    processo_id INTEGER NOT NULL,
    usuario_id INTEGER NOT NULL,
    papel_no_processo TEXT NOT NULL CHECK (papel_no_processo IN ('ADVOGADO_RESPONSAVEL', 'ADVOGADO_EQUIPE', 'ESTAGIARIO_EQUIPE', 'CLIENTE_PARTE')),
    PRIMARY KEY (processo_id, usuario_id),
    FOREIGN KEY (processo_id) REFERENCES processos(id) ON DELETE CASCADE,
    FOREIGN KEY (usuario_id) REFERENCES usuarios(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS movimentacoes_processuais (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    processo_id INTEGER NOT NULL,
    codigo_movimento INTEGER,
    data_hora TEXT NOT NULL,
    descricao TEXT NOT NULL,
    fase_associada TEXT NOT NULL CHECK (fase_associada IN ('POSTULATORIA', 'INSTRUTORIA', 'DECISORIA', 'RECURSAL', 'EXECUCAO', 'ARQUIVADO')),
    origem TEXT NOT NULL DEFAULT 'SISTEMA',
    UNIQUE (processo_id, data_hora, descricao),
    FOREIGN KEY (processo_id) REFERENCES processos(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS tarefas (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    titulo TEXT NOT NULL,
    descricao TEXT NOT NULL,
    processo_id INTEGER NOT NULL,
    status TEXT NOT NULL CHECK (status IN ('ATRIBUIDA', 'EM_ANDAMENTO', 'CONCLUIDA')),
    data_limite TEXT NOT NULL,
    criador_id INTEGER NOT NULL,
    responsavel_id INTEGER NOT NULL,
    criado_em TEXT NOT NULL,
    atualizado_em TEXT NOT NULL,
    FOREIGN KEY (processo_id) REFERENCES processos(id) ON DELETE CASCADE,
    FOREIGN KEY (criador_id) REFERENCES usuarios(id),
    FOREIGN KEY (responsavel_id) REFERENCES usuarios(id)
);

CREATE TABLE IF NOT EXISTS documentos (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    processo_id INTEGER NOT NULL,
    cliente_id INTEGER NOT NULL,
    solicitado_por_id INTEGER,
    titulo_solicitacao TEXT,
    nome_arquivo TEXT NOT NULL,
    formato TEXT NOT NULL DEFAULT 'PDF',
    tamanho_bytes INTEGER NOT NULL DEFAULT 0,
    caminho_criptografado TEXT,
    iv_base64 TEXT,
    hash_sha256 TEXT,
    data_envio TEXT,
    status TEXT NOT NULL CHECK (status IN ('SOLICITADO', 'AGUARDANDO_APROVACAO', 'APROVADO', 'REPROVADO')),
    motivo_reprovacao TEXT,
    FOREIGN KEY (processo_id) REFERENCES processos(id) ON DELETE CASCADE,
    FOREIGN KEY (cliente_id) REFERENCES usuarios(id),
    FOREIGN KEY (solicitado_por_id) REFERENCES usuarios(id)
);

CREATE TABLE IF NOT EXISTS notificacoes (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    usuario_destino_id INTEGER NOT NULL,
    titulo TEXT NOT NULL,
    mensagem TEXT NOT NULL,
    tipo TEXT NOT NULL,
    referencia_id INTEGER,
    data_hora_envio TEXT NOT NULL,
    lida INTEGER NOT NULL DEFAULT 0 CHECK (lida IN (0, 1)),
    FOREIGN KEY (usuario_destino_id) REFERENCES usuarios(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_sessoes_token ON sessoes_acesso(token);
CREATE INDEX IF NOT EXISTS idx_processo_usuarios_usr ON processo_usuarios(usuario_id);
CREATE INDEX IF NOT EXISTS idx_movimentacoes_proc ON movimentacoes_processuais(processo_id, data_hora DESC);
CREATE INDEX IF NOT EXISTS idx_tarefas_proc ON tarefas(processo_id);
CREATE INDEX IF NOT EXISTS idx_tarefas_resp ON tarefas(responsavel_id);
CREATE INDEX IF NOT EXISTS idx_documentos_cliente ON documentos(cliente_id);
CREATE INDEX IF NOT EXISTS idx_documentos_proc ON documentos(processo_id);
CREATE INDEX IF NOT EXISTS idx_notificacoes_usr ON notificacoes(usuario_destino_id, lida);
