# Orientações para agentes

- Leia `especificacao-codex-app-precificacao.md` antes de alterar o projeto.
- Não altere o schema legado e não adicione migrations.
- As únicas escritas permitidas no legado são, sempre pelo `ID` de `produtos`: `PRECO_UNITARIO` (alteração de preço) e `ESTOQUE_ATUAL` + `PRECO_CUSTO` + `DATA_ATUALIZACAO` e, somente quando o usuário informar, `DATA_VENCIMENTO` (entrada no estoque, seção 15 da especificação). Não utilize outras colunas sem autorização expressa.
- Cadastro e edição de usuário (seção 16 da especificação): são autorizados um `INSERT` em `usuarios`, somente nas colunas `NOME`, `SENHA` e `PERFIL` (`CODIGO` é gerado pelo banco), e um `UPDATE` em `usuarios` somente das colunas `SENHA` e `PERFIL`, sempre pelo `CODIGO` (o `NOME` nunca é alterado). A listagem lê somente `CODIGO`, `NOME` e `PERFIL`; `SENHA` nunca é lida para listagem nem devolvida. É autorizada a leitura de `perfil_acesso` (`ID`, `DESCRICAO`). Nenhum `DELETE` em `usuarios`.
- Auditoria (seção 17 da especificação): é autorizada a tabela **nova e exclusiva do app** `logs_alteracoes`, somente com `INSERT` e `SELECT` (nunca `UPDATE` nem `DELETE`). O DDL é o script manual `docs/sql/logs_alteracoes.sql`, executado pelo DBA; o app nunca cria a tabela (`ddl-auto: none`) e não há migrations. Toda alteração de preço e toda entrada no estoque bem-sucedidas gravam o log na mesma transação do `UPDATE`; os dois endpoints exigem as credenciais do usuário no corpo. A consulta geral dos logs é exclusiva do perfil 3; a única exceção é o histórico pessoal (`POST /api/logs-alteracoes/meu-historico`), em que qualquer usuário autenticado lê somente as próprias linhas (o filtro de usuário vem da autenticação, nunca da requisição).
- Licenciamento (seção 18 da especificação): a validade do teste e da licença é decidida somente pelo servidor de licenças (`servidor-licencas/`, Cloudflare Workers + D1 + Access), por meio de um token Ed25519. Nada de licença vai para o banco legado. O token fica em arquivo fora da pasta da API (`LICENCA_ARQUIVO`), a chave pública fica no código (`BeanConfiguration`) e nunca em variável de ambiente, e a chave privada nunca é versionada (é secret do Worker). Não use o relógio local como fonte de início ou término e não crie forma de desligar o bloqueio por configuração. A única chamada de saída para a internet do backend é a do servidor de licenças. Mudanças no formato do token exigem atualizar os dois lados do teste de contrato (`LicencaServiceContratoTest` e `servidor-licencas/test/api.test.ts`).
- Não utilize o banco real em testes.
- Preserve a arquitetura hexagonal moderada e mantenha domínio/aplicação sem Spring/JPA.
- Controllers devem possuir classe de swagger individuais.
- Regras de negócio apenas em UseCases e Services.

# 1. Arquitetura desejada

A estrutura principal deve ser:

src/main/java/br/com/mercado/precificacao/

├── adapter/
│   ├── config/
│   ├── exception/
│   ├── input/
│   └── output/
│
├── config/
│
├── core/
│   ├── exception/
│   ├── mapper/
│   ├── model/
│   ├── service/
│   └── usecase/
│
├── port/
│   ├── input/
│   └── output/
│
├── util/
│
└── Application.java

- Crie ou atualize testes para toda mudança de comportamento e execute-os.
- Atualize a documentação quando contratos ou operação mudarem.
- Não adicione dependências sem necessidade e justificativa.
- Nunca registre ou versione credenciais; use as variáveis descritas em `env.example`.

