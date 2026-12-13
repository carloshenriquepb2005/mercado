# API

Erros seguem o formato `{ timestamp, status, error, code, message, path }`. Em `400` `DADOS_INVALIDOS`, a `message`
é exibida ao usuário pelo app e diz o que corrigir (ex.: "Informe um CNPJ válido."). Ela nunca traz texto técnico:
parâmetro de URL com tipo errado devolve "Os dados informados são inválidos." e violação de restrição devolve só a
mensagem da restrição, sem o caminho do parâmetro.

## `POST /api/auth/login`

Corpo: `{ "username": "Carlos", "password": "senha" }`. Valida `username` contra `usuarios.nome` e `password` contra `usuarios.senha`, retornando `codigo`, `username`, `displayName` e `perfil`. Os perfis 1, 2 e 3 são aceitos no login sem distinção. Campos inválidos retornam `400`; credenciais incorretas retornam `401` com o código `CREDENCIAIS_INVALIDAS`.

Antes de autenticar, o login confirma a licença no servidor de licenças (espera no máximo 5 segundos; sem resposta, vale a licença atual). Se a licença foi bloqueada ou não está ativa, o login retorna `403` com `LICENCA_INVALIDA` e a mensagem da situação.

O requisito atual usa comparação simples, sem hash. O `username` é comparado sem diferenciar maiúsculas de minúsculas (os nomes são gravados em maiúsculas), mas a **senha é comparada de forma exata** (`BINARY`): maiúsculas, minúsculas, acentos e espaços precisam ser iguais aos cadastrados. A consulta não seleciona a coluna `SENHA`. A senha não é devolvida pela API. Os únicos endpoints que gravam em `usuarios` são o cadastro (`POST /api/usuarios`) e a edição de senha e perfil (`PATCH /api/usuarios/{codigo}`), descritos abaixo; não existe endpoint para excluir usuários nem para alterar o nome.

## `POST /api/usuarios`

Cadastra um usuário. Corpo: `{ "nome": "Maria", "senha": "1234", "perfil": 2, "administrador": { "username": "Carlos", "password": "senha" } }`.

A API **revalida o administrador a cada chamada**: autentica `administrador` como no login (`401` com `CREDENCIAIS_INVALIDAS` se inválido) e exige `PERFIL = 3` (`403` com `ACESSO_NEGADO` caso contrário). Em seguida valida os dados (`400` com `DADOS_INVALIDOS`):

- `nome`: obrigatório, com `trim`, **sempre gravado em maiúsculas** (a resposta devolve o nome já em maiúsculas) e no máximo 15 caracteres, conferidos após a conversão;
- `senha`: obrigatória, sem `trim`, não só espaços, **sem espaço no começo nem no fim** (a coluna legada `SENHA` é `CHAR(10)` e descartaria o espaço final, impedindo o login), no máximo 10 caracteres;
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

## Licença (seção 18 da especificação)

Toda rota `/api/**` exige a licença ativa, com exceção de `/api/licenca/**` e `GET /api/configuracoes/conexao`. Sem ela, a resposta é `403` com `code` `LICENCA_INVALIDA` e uma mensagem pronta para o usuário (teste encerrado, licença bloqueada, relógio incorreto, etc.).

### `GET /api/licenca/status`

Retorna `200` com `{ "situacao", "ativa", "tipo", "cnpj", "expiraEm", "diasRestantes", "validoAte", "mensagem" }`. `situacao` é `ATIVA`, `NAO_ATIVADA`, `EXPIRADA`, `REVOGADA`, `RENOVACAO_PENDENTE`, `RELOGIO_INCONSISTENTE` ou `INVALIDA`. `tipo` é `TESTE`, `PAGA` ou `null`. Os horários vêm no fuso `-03:00`, e `diasRestantes` é `null` em licença sem término. Resposta sem cache.

### `POST /api/licenca/ativar-teste`

Corpo: `{ "cnpj": "11.222.333/0001-81", "email": "contato@mercado.com.br", "administrador": { "username": "Carlos", "password": "senha" } }`. O CNPJ pode ser numérico ou alfanumérico, com ou sem máscara. Exige um administrador (perfil 3). O backend envia ao servidor de licenças somente o CNPJ, o e-mail, o hash da máquina e a versão. Retorna `200` no formato do status.

Erros:
- `400`: CNPJ, e-mail ou credenciais ausentes ou inválidos;
- `401`: credenciais inválidas;
- `403` `ACESSO_NEGADO`: o usuário não é administrador;
- `409` `LICENCA_RECUSADA`: CNPJ ou máquina já usou o teste, com a mensagem do servidor de licenças;
- `503` `SERVIDOR_LICENCA_INDISPONIVEL`: sem internet ou servidor fora do ar.

Ativar de novo com o mesmo CNPJ na mesma máquina devolve o mesmo período, sem reiniciá-lo.

### `POST /api/licenca/sincronizar`

Sem corpo. Confirma a licença na hora com o servidor de licenças (normalmente isso acontece sozinho a cada 6 horas) e retorna `200` com o status. Use depois de um pagamento, extensão ou desbloqueio feito no painel. Erros: `409 LICENCA_RECUSADA` (máquina sem licença no servidor) e `503 SERVIDOR_LICENCA_INDISPONIVEL`.

## `GET /api/configuracoes/conexao`

Valida a comunicação entre a API e o banco legado consultando internamente o usuário de referência. Retorna `204` quando a conexão estiver validada e `503` em caso de indisponibilidade, sem expor o registro consultado.

## `POST /api/configuracoes/validar-senha-caixa`

Corpo: `{ "senha": "1234" }`. Verifica somente para leitura se o valor existe em `senha.SENHA_CAIXA`, com comparação exata (`BINARY`, diferencia maiúsculas de minúsculas). Retorna `204` quando válida, `400` para campo vazio ou maior que 10 caracteres e `401` com o código `SENHA_CAIXA_INVALIDA` quando não encontrada. A senha não é persistida nem devolvida.

## `GET /api/produtos/{ean}`

Retorna `200` com `id`, `codigoBarras`, `descricao`, `unidade`, `precoVenda`, `precoCusto`, `codigoNcm` e `estoqueAtual`. Os campos correspondem, respectivamente, a `ID`, `CODIGO_PRODUTO`, `DESCRICAO`, `UN`, `PRECO_UNITARIO`, `PRECO_CUSTO`, `CODIGO_NCM` e `ESTOQUE_ATUAL` da tabela legada `produtos`; `unidade`, `precoVenda`, `precoCusto`, `codigoNcm` e `estoqueAtual` podem ser nulos. A operação é somente leitura. Retorna `400` para código inválido e `404` (`PRODUTO_NAO_ENCONTRADO`) quando principal/similar não forem encontrados; o app mostra o título "Produto não encontrado" com a orientação "Verifique os dados e tente novamente.".

A busca procura primeiro em `produtos.CODIGO_PRODUTO`; sem resultado, procura em `produtos_similares` e carrega os produtos principais ligados ao código. Como nenhum dos dois índices é único, o código pode levar a **mais de um produto**: nesse caso a API retorna `409` com `PRODUTO_AMBIGUO` e a lista dos candidatos (ordenada por descrição) no campo `produtos`, no formato `{ timestamp, status, error, code, message, path, produtos: [ { id, codigoBarras, descricao, ... } ] }`. O app apenas **exibe** a lista (sem permitir escolher) com o aviso em vermelho "Avise o responsável pelo cadastro para corrigir este produto na retaguarda."; a correção é feita no sistema principal. O parâmetro opcional `?produtoId=<id>` continua aceito pela API, somente se o ID estiver entre os candidatos daquele código (caso contrário, `404`), mas o app não o usa para resolver a ambiguidade. ID fora do intervalo do legado (`int`) também retorna `404`.

## `PATCH /api/produtos/{id}`

Corpo: `{ "novoPreco": 10.50, "precoAnterior": 9.90, "usuario": { "username": "Maria", "password": "1234" } }`. Atualiza apenas `PRECO_UNITARIO` pelo ID e retorna `204`.

`precoAnterior` é opcional e é o preço que o atendente via na tela. Com ele, a API bloqueia a linha (`SELECT ... FOR UPDATE`) e, se o preço gravado for diferente (outra pessoa alterou enquanto ele editava), não grava nada e retorna `409` com `PRECO_ALTERADO`; o app recarrega o preço atual e mantém o valor digitado para nova confirmação. Sem `precoAnterior` (versões antigas do app), a conferência não é feita. `usuario` é obrigatório (qualquer perfil) e revalidado a cada chamada: credenciais inválidas retornam `401` com `CREDENCIAIS_INVALIDAS`; corpo sem `usuario`, ID ou preço inválidos retornam `400`; produto inexistente retorna `404`.

Na mesma transação do `UPDATE`, grava uma linha em `logs_alteracoes` (`ALTERACAO_PRECO_APP`, campo `PRECO_UNITARIO`, valores antigo e novo). Se o novo preço for igual ao atual, responde `204` mas não grava log. Se o log não puder ser gravado, a alteração é desfeita e a resposta é `503`. Ver `POST /api/logs-alteracoes/consulta`.

## `POST /api/produtos/{id}/entrada-estoque`

Corpo: `{ "quantidade": 12.500, "precoCusto": 7.35, "dataVencimento": "2027-03-15", "usuario": { "username": "Maria", "password": "1234" } }`. `dataVencimento` é opcional (`yyyy-MM-dd`); omitida, nula ou vazia significa "não informada" e a coluna não é alterada. Quando informada, não pode ser anterior à data atual em `America/Sao_Paulo` (hoje é aceito): caso contrário, `400` `DADOS_INVALIDOS` com a mensagem "A data de vencimento não pode ser anterior à data atual.". `usuario` é obrigatório (qualquer perfil) e revalidado a cada chamada: credenciais inválidas retornam `401` com `CREDENCIAIS_INVALIDAS`.

Em **uma única instrução `UPDATE`** pelo `ID`, soma `quantidade` a `ESTOQUE_ATUAL` (nulo conta como `0`), grava `PRECO_CUSTO` e `DATA_ATUALIZACAO` (data atual em `America/Sao_Paulo`) e, somente se informada, `DATA_VENCIMENTO`. Nenhuma outra coluna é alterada. A soma é feita no banco, portanto não sobrescreve vendas registradas ao mesmo tempo pelo sistema legado, e a instrução só altera a linha se o estoque resultante não passar de `9999999.999`.

Regras: `quantidade` obrigatória, maior que zero, até 3 casas decimais e no máximo `9999999.999`; `precoCusto` obrigatório, maior que zero, até 2 casas decimais e no máximo `99999999.99`.

Retorna `200` com `produtoId`, `estoqueAnterior`, `estoqueAtual`, `precoCustoAnterior` (pode ser nulo) e `precoCustoAtual`; `estoqueAtual` e `precoCustoAtual` são relidos do banco após a gravação. Dados inválidos (inclusive data inexistente ou estoque acima do limite) retornam `400` com `DADOS_INVALIDOS`; produto inexistente retorna `404`; banco indisponível retorna `503`. A data de vencimento e a de atualização não são devolvidas.

Na mesma transação do `UPDATE` (com leitura bloqueante do produto), grava em `logs_alteracoes` (`ENTRADA_ESTOQUE_APP`) uma linha para `ESTOQUE_ATUAL`, uma para `PRECO_CUSTO` somente se mudou e uma para `DATA_VENCIMENTO` somente se informada. Se o log não puder ser gravado, a entrada é desfeita e a resposta é `503`.

## `POST /api/logs-alteracoes/consulta`

Consulta paginada dos logs de alterações de preço e estoque. Corpo: `{ "administrador": { "username": "Carlos", "password": "senha" }, "busca": "maria", "acao": "ALTERACAO_PRECO_APP", "dataInicial": "2026-11-01", "horaInicial": "08:00", "dataFinal": "2026-11-30", "horaFinal": "18:30", "pagina": 0, "tamanho": 20 }`. Só `administrador` é obrigatório; os demais campos são filtros opcionais e se combinam. `busca` é um texto livre (até 60 caracteres) procurado de forma parcial e sem diferenciar maiúsculas no usuário, no código do produto e na descrição do produto; não há mais filtros separados de usuário e de código. As horas são `HH:mm` e exigem a data correspondente: sem `horaInicial` o período começa às 00:00, sem `horaFinal` vai até o fim do dia final, e com `horaFinal` o minuto informado é incluído. `acao` aceita `ALTERACAO_PRECO_APP` ou `ENTRADA_ESTOQUE_APP`. É um `POST` apenas para levar as credenciais no **corpo**, revalidadas a cada chamada: `401` com `CREDENCIAIS_INVALIDAS` se inválidas e `403` com `ACESSO_NEGADO` se não for perfil 3.

Retorna `200` com `{ "itens": [ { "id", "dataHora", "usuario", "tabela", "codigoProduto", "descricaoProduto", "acao", "campo", "valorAntigo", "valorNovo" } ], "pagina", "tamanho", "totalElementos", "totalPaginas" }`, ordenado por `DATA_HORA` e `ID` decrescentes. Página começa em `0`; `tamanho` padrão `20`, máximo `50`. Busca com mais de 60 caracteres, hora sem data, início do período posterior ao fim, página negativa, tamanho fora de 1–50, `acao` desconhecida, hora em formato inválido ou corpo sem `administrador` retornam `400`. Somente leitura de `logs_alteracoes`. Banco indisponível retorna `503`.

## `POST /api/logs-alteracoes/meu-historico`

Histórico pessoal: devolve somente as alterações feitas pelo próprio usuário. Corpo: `{ "usuario": { "username": "Maria", "password": "1234" }, "busca": "refri", "acao": "ENTRADA_ESTOQUE_APP", "dataInicial": "2026-11-01", "horaInicial": "08:00", "dataFinal": "2026-11-30", "horaFinal": "18:30", "pagina": 0, "tamanho": 20 }`; só `usuario` é obrigatório. Os filtros são os mesmos de `POST /api/logs-alteracoes/consulta`, com as mesmas regras (busca parcial de até 60 caracteres, hora `HH:mm` só junto com a data, minuto final incluído) e os mesmos erros `400`. Qualquer perfil (1, 2 ou 3) pode consultar, desde que as credenciais sejam válidas (revalidadas a cada chamada). **Não existe filtro por usuário**: o nome vem da autenticação, nunca da requisição, então ninguém lê o histórico de outro, nem o administrador por este endpoint.

Retorna `200` no mesmo formato de `POST /api/logs-alteracoes/consulta`, ordenado por `DATA_HORA` e `ID` decrescentes (página a partir de `0`; `tamanho` padrão `20`, máximo `50`). Corpo sem `usuario`, filtros inválidos, página negativa ou tamanho fora de 1–50 retornam `400`; credenciais inválidas retornam `401` com `CREDENCIAIS_INVALIDAS`; banco indisponível retorna `503`. Somente leitura de `logs_alteracoes`.

Erros seguem o contrato `timestamp`, `status`, `error`, `code`, `message` e `path`. Indisponibilidade de banco (inclusive falha ao abrir a transação ou pool de conexões esgotado) retorna `503` com `BANCO_INDISPONIVEL`. Se o produto estiver bloqueado por outra gravação por mais de 5 segundos (`innodb_lock_wait_timeout` da sessão), a resposta é `503` com `REGISTRO_EM_USO`. Rota inexistente retorna `404` `RECURSO_NAO_ENCONTRADO`, método HTTP não suportado retorna `405` `METODO_NAO_SUPORTADO` e corpo em formato não suportado retorna `415` `TIPO_NAO_SUPORTADO` (nunca `500`). A documentação interativa (Swagger UI e `/v3/api-docs`) está **desativada** na API, que roda na rede local do mercado: `/swagger-ui.html` e `/v3/api-docs` respondem `404`. Este arquivo é a referência do contrato.
