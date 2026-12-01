-- Auditoria do app de precificação (especificação, seção 17).
--
-- Script MANUAL: o app nunca cria nem altera tabelas (spring.jpa.hibernate.ddl-auto=none).
-- Execute uma única vez, como administrador do MySQL, no mesmo banco do legado (DB_DATABASE).
-- Compatível com MySQL 5.5: DATETIME sem fração, sem JSON, índices de até 767 bytes por coluna.
-- Charset latin1, como as tabelas legadas `produtos` e `usuarios`.

CREATE TABLE IF NOT EXISTS logs_alteracoes (
  ID                int(10) unsigned NOT NULL AUTO_INCREMENT,
  -- Gravada pelo app (fuso America/Sao_Paulo). É igual em todas as linhas de uma mesma operação.
  DATA_HORA         datetime         NOT NULL,
  -- usuarios.NOME de quem fez a alteração (o NOME nunca é alterado).
  USUARIO           varchar(15)      NOT NULL,
  TABELA            varchar(50)      NOT NULL,
  -- Cópias de produtos.CODIGO_PRODUTO e produtos.DESCRICAO no momento da alteração.
  CODIGO_PRODUTO    varchar(13)      NOT NULL,
  DESCRICAO_PRODUTO varchar(60)      NOT NULL,
  -- ALTERACAO_PRECO_APP | ENTRADA_ESTOQUE_APP (sufixo _APP identifica registros gerados pelo app).
  ACAO              varchar(30)      NOT NULL,
  -- Coluna alterada: PRECO_UNITARIO | ESTOQUE_ATUAL | PRECO_CUSTO | DATA_VENCIMENTO.
  CAMPO             varchar(30)      NOT NULL,
  VALOR_ANTIGO      varchar(255)     DEFAULT NULL,
  VALOR_NOVO        varchar(255)     DEFAULT NULL,
  PRIMARY KEY (ID),
  KEY IDX_LOG_DATA (DATA_HORA),
  KEY IDX_LOG_PRODUTO (CODIGO_PRODUTO, DATA_HORA),
  KEY IDX_LOG_USUARIO (USUARIO, DATA_HORA)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- Permissões do usuário do app (DB_USERNAME). Somente leitura e inserção: nunca UPDATE nem DELETE.
-- Ajuste o nome do usuário, o host e o banco conforme o ambiente e revise com o administrador.
-- GRANT SELECT, INSERT ON mercado.logs_alteracoes TO 'precificacao_app'@'localhost';
-- FLUSH PRIVILEGES;
