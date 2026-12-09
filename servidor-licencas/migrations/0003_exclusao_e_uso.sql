-- Soft delete: NULL = ativo; no passado = excluído; no futuro = desativação agendada. A linha nunca é
-- apagada, para o CNPJ e a máquina não ganharem um novo teste grátis.
ALTER TABLE instalacoes ADD COLUMN excluido_em INTEGER;

-- Logins por dia informados pelo app de cada mercado (somente contagens, sem usuários).
CREATE TABLE uso_diario (
  instalacao_id INTEGER NOT NULL,
  dia           TEXT    NOT NULL,      -- 'AAAA-MM-DD' no horário de Brasília
  logins        INTEGER NOT NULL,
  PRIMARY KEY (instalacao_id, dia)
);

CREATE INDEX idx_uso_diario_dia ON uso_diario (dia);
