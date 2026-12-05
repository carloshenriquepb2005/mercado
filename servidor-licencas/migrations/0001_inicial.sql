-- Banco próprio do servidor de licenças (Cloudflare D1). Não tem relação com o banco legado dos mercados.

CREATE TABLE instalacoes (
  id               INTEGER PRIMARY KEY AUTOINCREMENT,
  cnpj             TEXT    NOT NULL UNIQUE,
  -- Hash SHA-256 da identificação da máquina. NULL quando o painel libera a troca de máquina.
  fingerprint_hash TEXT    UNIQUE,
  email            TEXT    NOT NULL,
  nome_mercado     TEXT,
  tipo             TEXT    NOT NULL CHECK (tipo IN ('TESTE', 'PAGA')),
  situacao         TEXT    NOT NULL CHECK (situacao IN ('ATIVA', 'REVOGADA')),
  -- Horários em segundos desde a época (UTC), sempre do relógio do servidor de licenças.
  inicio_teste     INTEGER NOT NULL,
  expira_em        INTEGER,            -- NULL = licença sem data de término
  versao_app       TEXT,
  ultimo_contato   INTEGER,
  criado_em        INTEGER NOT NULL
);

-- Auditoria: tudo o que acontece com cada instalação (ativações, recusas e ações do painel).
CREATE TABLE eventos (
  id            INTEGER PRIMARY KEY AUTOINCREMENT,
  instalacao_id INTEGER,
  data_hora     INTEGER NOT NULL,
  autor         TEXT    NOT NULL,      -- 'mercado' ou o e-mail autenticado pelo Cloudflare Access
  acao          TEXT    NOT NULL,
  detalhe       TEXT
);

CREATE INDEX idx_eventos_instalacao ON eventos (instalacao_id, data_hora DESC);
