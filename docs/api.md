# API

## `POST /api/auth/login`

Corpo: `{ "username": "Carlos", "password": "senha" }`. Valida `username` contra `usuarios.nome` e `password` contra `usuarios.senha`, retornando `codigo`, `username`, `displayName` e `perfil`. Os perfis 1, 2 e 3 são aceitos no login sem distinção. Campos inválidos retornam `400`; credenciais incorretas retornam `401` com o código `CREDENCIAIS_INVALIDAS`.

O requisito atual usa comparação simples, sem hash. A senha não é devolvida pela API. Os únicos endpoints que gravam em `usuarios` são o cadastro (`POST /api/usuarios`) e a edição de senha e perfil (`PATCH /api/usuarios/{codigo}`), descritos abaixo; não existe endpoint para excluir usuários nem para alterar o nome.

## `POST /api/usuarios`

Cadastra um usuário. Corpo: `{ "nome": "Maria", "senha": "1234", "perfil": 2, "administrador": { "username": "Carlos", "password": "senha" } }`.

A API **revalida o administrador a cada chamada**: autentica `administrador` como no login (`401` com `CREDENCIAIS_INVALIDAS` se inválido) e exige `PERFIL = 3` (`403` com `ACESSO_NEGADO` caso contrário). Em seguida valida os dados (`400` com `DADOS_INVALIDOS`):

- `nome`: obrigatório, com `trim`, **sempre gravado em maiúsculas** (a resposta devolve o nome já em maiúsculas) e no máximo 15 caracteres, conferidos após a conversão;
- `senha`: obrigatória, sem `trim` e não só espaços, no máximo 10 caracteres;
- `nome` e `senha` somente com caracteres representáveis em latin1 (`windows-1252`), pois o schema legado é `latin1`;
- `perfil`: obrigatório e existente em `perfil_acesso`.

Nome já existente em `usuarios` (sem diferenciar maiúsculas de minúsculas) retorna `409` com `USUARIO_JA_EXISTE`. A verificação e o `INSERT` não são atômicos, pois não é permitido criar índice único. Retorna `201` com `{ "codigo": 60, "nome": "Maria", "perfil": 2 }`; a senha nunca é devolvida nem registrada em log. Banco indisponível retorna `503`.

Grava somente `NOME`, `SENHA` e `PERFIL` em um único `INSERT`; `CODIGO` é gerado pelo banco.

## `POST /api/usuarios/consulta`

Lista os usuários. Corpo: `{ "administrador": { "username": "Carlos", "password": "senha" } }`. É um `POST` apenas para levar as credenciais do administrador no **corpo** (nunca em URL ou cabeçalho), revalidadas a cada chamada: `401` com `CREDENCIAIS_INVALIDAS` se inválidas, `403` com `ACESSO_NEGADO` se não for perfil 3 e `400` se o corpo não trouxer o administrador.

Retorna `200` com `[ { "codigo": 7, "nome": "ANA", "perfil": 2 } ]`, ordenado por nome. A leitura usa uma projeção de `CODIGO`, `NOME` e `PERFIL`: **a coluna `SENHA` não é selecionada nem devolvida**. Banco indisponível retorna `503`.

## `PATCH /api/usuarios/{codigo}`

Edita senha e perfil de um usuário. Corpo: `{ "senha": "nova", "perfil": 2, "administrador": { "username": "Carlos", "password": "senha" } }`. `senha` omitida, nula ou vazia **mantém a senha atual**.

Ordem das regras: administrador autenticado (`401`) e com perfil 3 (`403`); usuário alvo existente (`404` com `USUARIO_NAO_ENCONTRADO`); `perfil` obrigatório e existente em `perfil_acesso` (`400`); o administrador **pode trocar a própria senha, mas não o próprio perfil** (`403` com `ACESSO_NEGADO`); senha, quando informada, com as mesmas regras do cadastro (`400`).

Grava somente `PERFIL` e, se informada, `SENHA`, em um único `UPDATE` pelo `CODIGO`; o `NOME` nunca é alterado e `SENHA` não aparece no `UPDATE` quando não foi informada. Retorna `200` com `{ "codigo": 7, "nome": "ANA", "perfil": 2 }`; a senha nunca é devolvida nem registrada em log (o log registra só `codigo`, `perfil` e `senhaAlterada`). Banco indisponível retorna `503`.

Se a senha ou o perfil de **outro** administrador for alterado, a sessão dele no app fica defasada: a próxima chamada recebe `401` ou `403` e o app pede novo login.

## `GET /api/usuarios/perfis-acesso`

Lista, somente para leitura, `ID` e `DESCRICAO` de `perfil_acesso`, ordenados por `ID`: `[ { "id": 1, "descricao": "..." } ]`. Alimenta a combobox do formulário de usuário e a descrição do perfil na tabela. Banco indisponível retorna `503`.

## `GET /api/configuracoes/conexao`

Valida a comunicação entre a API e o banco legado consultando internamente o usuário de referência. Retorna `204` quando a conexão estiver validada e `503` em caso de indisponibilidade, sem expor o registro consultado.

## `POST /api/configuracoes/validar-senha-caixa`

Corpo: `{ "senha": "1234" }`. Verifica somente para leitura se o valor existe em `senha.SENHA_CAIXA`. Retorna `204` quando válida, `400` para campo vazio ou maior que 10 caracteres e `401` com o código `SENHA_CAIXA_INVALIDA` quando não encontrada. A senha não é persistida nem devolvida.

## `GET /api/produtos/{ean}`

Retorna `200` com `id`, `codigoBarras`, `descricao`, `unidade`, `precoVenda`, `precoCusto`, `codigoNcm` e `estoqueAtual`. Os campos correspondem, respectivamente, a `ID`, `CODIGO_PRODUTO`, `DESCRICAO`, `UN`, `PRECO_UNITARIO`, `PRECO_CUSTO`, `CODIGO_NCM` e `ESTOQUE_ATUAL` da tabela legada `produtos`; `unidade`, `precoVenda`, `precoCusto`, `codigoNcm` e `estoqueAtual` podem ser nulos. A operação é somente leitura. Retorna `400` para código inválido e `404` quando principal/similar não forem encontrados.

## `PATCH /api/produtos/{id}`

Corpo: `{ "novoPreco": 10.50 }`. Atualiza apenas `PRECO_UNITARIO` pelo ID e retorna `204`. ID/preço inválidos retornam `400`; produto inexistente retorna `404`.

## `POST /api/produtos/{id}/entrada-estoque`

Corpo: `{ "quantidade": 12.500, "precoCusto": 7.35, "dataVencimento": "2027-03-15" }`. `dataVencimento` é opcional (`yyyy-MM-dd`); omitida, nula ou vazia significa "não informada" e a coluna não é alterada.

Em **uma única instrução `UPDATE`** pelo `ID`, soma `quantidade` a `ESTOQUE_ATUAL` (nulo conta como `0`), grava `PRECO_CUSTO` e `DATA_ATUALIZACAO` (data atual em `America/Sao_Paulo`) e, somente se informada, `DATA_VENCIMENTO`. Nenhuma outra coluna é alterada. A soma é feita no banco, portanto não sobrescreve vendas registradas ao mesmo tempo pelo sistema legado, e a instrução só altera a linha se o estoque resultante não passar de `9999999.999`.

Regras: `quantidade` obrigatória, maior que zero, até 3 casas decimais e no máximo `9999999.999`; `precoCusto` obrigatório, maior que zero, até 2 casas decimais e no máximo `99999999.99`.

Retorna `200` com `produtoId`, `estoqueAnterior`, `estoqueAtual`, `precoCustoAnterior` (pode ser nulo) e `precoCustoAtual`; `estoqueAtual` e `precoCustoAtual` são relidos do banco após a gravação. Dados inválidos (inclusive data inexistente ou estoque acima do limite) retornam `400` com `DADOS_INVALIDOS`; produto inexistente retorna `404`; banco indisponível retorna `503`. A data de vencimento e a de atualização não são devolvidas.

Erros seguem o contrato `timestamp`, `status`, `error`, `code`, `message` e `path`. Indisponibilidade de banco retorna `503`. A documentação interativa fica em `/swagger-ui.html`.
