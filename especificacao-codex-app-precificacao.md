# Especificação de Implementação — App Satélite de Precificação

A solução será composta por:

- backend em Java com Spring Boot;
- aplicativo móvel em Angular, Ionic e Capacitor;
- integração com banco legado MySQL 5.5;
- comunicação exclusivamente pela rede local da loja, com uma única exceção: o backend faz chamadas HTTPS de saída ao servidor de licenças (seção 18).

---

# 2. Contexto do sistema

O mercado já possui um sistema legado desenvolvido em VB.NET.

Esse sistema utiliza um banco de dados MySQL 5.5 instalado localmente na máquina ou servidor do estabelecimento.

Ele funcionará como uma extensão móvel especializada em consulta de produtos, alteração de preços e entrada no estoque.

O aplicativo móvel nunca deve acessar diretamente o banco de dados.

---

# 4. Stack tecnológica

## 4.1 Backend

- Java 21 recomendado.
- Spring Boot 3.x.
- Maven.
- Spring Web.
- Spring Data JPA.
- Hibernate.
- MySQL JDBC Driver compatível com o banco legado.
- Jakarta Bean Validation.
- Spring Boot Actuator.
- JUnit 5.
- Mockito.
- Springdoc OpenAPI (somente as anotações dos controllers; a UI e o `/v3/api-docs` ficam **desativados** em execução, porque a API é acessível na rede local do mercado).
- JaCoCo para cobertura de testes.

## 4.2 Aplicativo móvel

- Angular com componentes standalone.
- TypeScript.
- Ionic Framework.
- Capacitor.
- SCSS.
- Reactive Forms.
- Angular Signals para estado local.
- HttpClient.
- Plugin de leitura de código de barras compatível com a versão adotada do Capacitor.
- Android como plataforma inicial.
- Jasmine/Karma ou Vitest, conforme o padrão oficial da versão adotada do Angular.
- ESLint.
- Prettier opcional.

Antes de instalar o plugin de scanner, verificar qual pacote possui suporte ativo e compatibilidade com a versão do Capacitor utilizada.

---

# 5. Estrutura geral do repositório

```text
app-precificacao/
├── backend/
├── mobile/
├── docs/
├── .editorconfig
├── .gitignore
├── README.md
└── AGENTS.md
```

## 5.1 Pasta `backend`

Contém a API Spring Boot.

## 5.2 Pasta `mobile`

Contém o aplicativo Ionic/Angular.



# 7. Estrutura de pastas do backend

Usar a seguinte estrutura:

```text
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
```

---

# 14. Mapeamento do banco legado

## 14.1 Tabela `produtos`

```text
ID                int(10) unsigned, PK, auto increment
CODIGO_PRODUTO    varchar(13), not null, index não único (Index_2)
DESCRICAO         varchar(60), not null (Index_3)
UN                varchar(3), nulo permitido
PRECO_UNITARIO    decimal(10,2), nulo permitido
PRECO_CUSTO       decimal(10,2), nulo permitido
CODIGO_NCM        varchar(8), nulo permitido
ESTOQUE_ATUAL     decimal(10,3), nulo permitido (quantidade atual em estoque)
DATA_ATUALIZACAO  date, nulo permitido (somente escrita, seção 15)
DATA_VENCIMENTO   date, nulo permitido (somente escrita, opcional, seção 15)
```

Schema real validado (`SHOW CREATE TABLE produtos`, MySQL 5.5, `InnoDB`, `latin1`). O índice de `CODIGO_PRODUTO` **não é único**: a unicidade não deve ser presumida sem validação.

Colunas do schema real que o app **não utiliza** e que **não devem ser mapeadas, lidas nem gravadas**:

```text
ID_GRUPO, ESTOQUE_MIN, ALIQUOTA, ALIQUOTA_IBPT, DATA_ULTIMA_COMPRA,
CODIGO_BAIXA, QTDE_BAIXA, PRODUTO_PADARIA,
ATACADO_QTDE, ATACADO_VALOR, ATACADO_HABILITA
```

Colunas lidas pelo app: `ID`, `CODIGO_PRODUTO`, `DESCRICAO`, `UN`, `PRECO_UNITARIO`, `PRECO_CUSTO`, `CODIGO_NCM` e `ESTOQUE_ATUAL`. `DATA_ATUALIZACAO` e `DATA_VENCIMENTO` são **somente escritas** (não são lidas, não entram em entidade JPA de leitura, no modelo de domínio nem em respostas da API). Qualquer outra coluna só pode ser utilizada com autorização expressa e registro nesta especificação.

Escritas autorizadas no legado (sempre pelo `ID`, por `UPDATE` explícito):

- alteração de preço: somente `PRECO_UNITARIO`;
- entrada no estoque (seção 15): somente `ESTOQUE_ATUAL`, `PRECO_CUSTO` e `DATA_ATUALIZACAO`, mais `DATA_VENCIMENTO` **apenas quando informada pelo usuário**, tudo no mesmo `UPDATE`.

## 14.2 Tabela `produtos_similares`

```text
CODIGO_SIMILAR    varchar(13)
CODIGO_PRODUTO    varchar(13)
```

A busca por código (`GET /api/produtos/{ean}`) procura primeiro em `produtos.CODIGO_PRODUTO` e, sem resultado, nos códigos principais ligados ao código em `produtos_similares`. Como nenhum dos índices é único, um mesmo código pode levar a **mais de um produto** (ex.: um código similar ligado a dois principais). O app **nunca escolhe sozinho nem deixa o atendente escolher**: a API retorna `409` `PRODUTO_AMBIGUO` com a lista dos candidatos (ordenada por descrição e ID, sem repetição) e o app apenas a **exibe** (sem itens clicáveis), com o texto "O código informado <código> está cadastrado como produto similar, mas ligado a dois produtos principais diferentes. Veja os produtos cadastrados:" e o aviso em vermelho forte com animação "Avise o responsável pelo cadastro para corrigir este produto na retaguarda.". Nenhuma operação (consulta, preço ou entrada) prossegue nesse caso. O parâmetro `?produtoId=` segue aceito pela API (somente se o ID estiver entre os candidatos do código), mas o app não o usa para escolher. A correção do cadastro é feita no sistema principal.

---

# 15. Feature — Entrada no Estoque

## 15.1 Fluxo

1. Na Home, o atendente toca no card **Entrada no Estoque**, que substitui o card "Etiquetas" e fica ativo.
2. O app abre o scanner no modo `entrada` (câmera ou digitação manual do código, como nos demais modos).
3. O app exibe `CODIGO_PRODUTO`, `DESCRICAO`, `UN`, `PRECO_UNITARIO`, `PRECO_CUSTO` e `ESTOQUE_ATUAL` do produto. Valores nulos são exibidos como "—".
4. O atendente informa a **quantidade comprada**, o **novo preço de custo** e, opcionalmente, a **data de vencimento**.
5. Ao confirmar, a API grava `ESTOQUE_ATUAL = ESTOQUE_ATUAL + quantidade`, `PRECO_CUSTO = novo preço de custo` e `DATA_ATUALIZACAO = data atual`; grava `DATA_VENCIMENTO` somente se a data foi informada.
6. O app exibe o sucesso da operação com os valores anteriores e atuais devolvidos pela API.

## 15.2 Escrita no legado

- Uma única instrução `UPDATE` explícita em `produtos`, pelo `ID`, alterando **somente** `ESTOQUE_ATUAL`, `PRECO_CUSTO`, `DATA_ATUALIZACAO` e, condicionalmente, `DATA_VENCIMENTO`.
- `DATA_ATUALIZACAO` é gravada em toda entrada bem-sucedida, com a data atual no fuso `America/Sao_Paulo`, obtida pelo UseCase por `Clock` injetável (testável) e repassada ao port de saída.
- `DATA_VENCIMENTO` só entra no `SET` quando o usuário informou a data. Sem input, a coluna **não aparece no `UPDATE`** e mantém o valor atual (inclusive `NULL`). Nunca gravar `NULL` por omissão. Como não há opção de limpar a data, o app não envia `null` explícito.
- Implementação: duas instruções explícitas (com e sem `DATA_VENCIMENTO`), escolhidas pelo adapter conforme o dado recebido, para evitar o `COALESCE` com parâmetro nulo (inferência de tipo). Como `DATA_ATUALIZACAO` e `DATA_VENCIMENTO` não devem ser lidas nem mapeadas na entidade, as duas instruções são `@Query(nativeQuery = true)`.
- O incremento do estoque deve ser feito no banco (`ESTOQUE_ATUAL = COALESCE(ESTOQUE_ATUAL, 0) + :quantidade`), nunca por "ler, somar em memória e gravar", pois o sistema legado também altera `ESTOQUE_ATUAL` (vendas).
- Estoque e custo são alterados na mesma instrução: ou ambos, ou nenhum.
- Não alterar `PRECO_UNITARIO` nem qualquer outra coluna nesta operação. Em especial, **não** atualizar `DATA_ULTIMA_COMPRA`. A alteração de preço (fluxo existente) continua gravando somente `PRECO_UNITARIO`, sem `DATA_ATUALIZACAO`.
- Proibido em `produtos`: `INSERT`, `DELETE`, alteração de schema e migrations. A única outra escrita da operação é o registro de auditoria em `logs_alteracoes`, na **mesma transação** do `UPDATE` (seção 17).

## 15.3 Regras de negócio (somente em UseCase e Service)

- `quantidade`: obrigatória, maior que zero, no máximo 3 casas decimais e no máximo `9999999.999` (`decimal(10,3)`). No app, o campo usa máscara com **3 casas decimais para todos os produtos**, independentemente da unidade (ex.: digitar `12500` resulta em `12,500`). Estoques e quantidades são exibidos no formato pt-BR (vírgula decimal, de 0 a 3 casas).
- `precoCusto`: obrigatório, maior que zero, no máximo 2 casas decimais e no máximo `99999999.99` (`decimal(10,2)`).
- `dataVencimento`: opcional. Se informada, deve ser uma data válida no formato `yyyy-MM-dd` e **não pode ser anterior à data atual** (no fuso `America/Sao_Paulo`, pelo mesmo `Clock` da `DATA_ATUALIZACAO`); a própria data de hoje é aceita e não há limite para datas futuras. Texto vazio é tratado como "não informada". Data anterior a hoje retorna `400` com a mensagem "A data de vencimento não pode ser anterior à data atual.". No app, o calendário não oferece datas anteriores a hoje (data do aparelho) e o formulário mostra a mesma mensagem.
- `ESTOQUE_ATUAL` nulo é tratado como `0` no incremento.
- O estoque resultante não pode exceder `9999999.999`. A condição é verificada no próprio `UPDATE` (cláusula `WHERE`) para ser atômica; sem linha afetada, o UseCase distingue produto inexistente de limite excedido.
- Produto inexistente retorna `404`; dados inválidos retornam `400`; banco indisponível retorna `503`.
- Valores monetários e quantidades usam `BigDecimal` (nunca `double`).
- Se `PRECO_CUSTO` informado for maior que `PRECO_UNITARIO` (e `PRECO_UNITARIO` não for nulo), o app exibe apenas um **aviso** em destaque (card vermelho com ícone), sem bloquear.

## 15.4 Contrato da API

```text
POST /api/produtos/{id}/entrada-estoque
Body: { "quantidade": 12.500, "precoCusto": 7.35, "dataVencimento": "2027-03-15",
        "usuario": { "username": "Maria", "password": "1234" } }
      ("dataVencimento" é opcional; omitido ou nulo = coluna não alterada;
       "usuario" é obrigatório e vale qualquer perfil — ver seção 17)

200: { "produtoId": 150,
       "estoqueAnterior": 18.500, "estoqueAtual": 31.000,
       "precoCustoAnterior": 6.90, "precoCustoAtual": 7.35 }
400 DADOS_INVALIDOS | 401 CREDENCIAIS_INVALIDAS | 404 PRODUTO_NAO_ENCONTRADO | 503 BANCO_INDISPONIVEL
```

`GET /api/produtos/{ean}` passa a retornar também `precoCusto`, mapeado de `PRECO_CUSTO`.

## 15.5 Proteção contra duplicidade

Não existe tabela de idempotência e não é permitido criá-la. Para evitar somar a mesma entrada duas vezes:

- o botão de salvar fica desabilitado durante o envio;
- após erro **sem resposta HTTP de sucesso** (rede, timeout, `503`, `500`), o app **recarrega o produto** com as informações atualizadas, exibe o estoque e o custo atuais, limpa o campo de quantidade e exige nova confirmação do atendente antes de permitir novo envio. Enquanto a recarga não acontece, o app avisa: "Não foi possível confirmar se a entrada foi registrada. Confira o estoque atual antes de registrar novamente."; quando a recarga dá certo, a mensagem de erro é retirada;
- o app nunca reenvia automaticamente.

## 15.6 Fora de escopo desta feature

- O registro de auditoria do sucesso da entrada é a feature da seção 17.
- Cadastro/exclusão de produtos, alteração de `PRECO_UNITARIO` neste fluxo, cache offline.

---

# 16. Feature — Cadastro e Edição de Usuário

## 16.1 Fluxo

1. Na **Home**, usuários logados com `PERFIL = 3` veem o card **Usuários**, que substitui o antigo card "Configurações" (a reconfiguração do servidor continua no **Menu**, pelo botão inferior). Para os demais perfis o card não aparece e a rota `/usuarios` redireciona para `/home`.
2. Ao tocar no card, o app pede a **senha do caixa** (mesmo modal da Configuração do servidor) e abre `/usuarios`.
3. A tela mostra, de cima para baixo: o botão **"Novo usuário"** (destacado, na largura da tela), a busca por nome, **filtros rápidos por perfil** ("Todos" e um chip por perfil de `perfil_acesso`, com a quantidade; tocar no chip ativo remove o filtro) e a **tabela** com todos os usuários (nome e perfil), ordenada por nome. A tabela é **paginada de 20 em 20 quando o filtro atual tem mais de 20 usuários**; busca e filtro voltam à primeira página. O usuário logado aparece com "(você)". O selo de perfil tem cor própria para o gerencial (`PERFIL = 2`, azul intermediário) e o administrador (`PERFIL = 3`, azul-escuro); os demais usam cinza.
4. **"Novo usuário"** abre uma folha inferior com o formulário em modo cadastro: **nome**, **senha**, **confirmar senha** e **perfil** (combobox preenchida com `perfil_acesso`), todos obrigatórios.
5. **Tocar numa linha** abre a **mesma folha** em modo edição: nome somente leitura, **senha** opcional (vazia mantém a atual) e **perfil**. Quando uma nova senha é digitada, aparece o campo **confirmar nova senha**. O botão só habilita quando algo mudou. Na própria linha do administrador, o perfil fica desabilitado.
6. A senha e a confirmação precisam ser **idênticas** (inclusive maiúsculas e minúsculas); caso contrário o app mostra "As senhas não conferem." e não deixa salvar. A conferência é feita no app; a API recebe somente a senha.
7. Ao salvar, a folha fecha, a lista é recarregada da API e o app exibe o aviso de sucesso. Depois de um **cadastro**, a lista vai para a página do novo usuário (limpando busca e filtro se o esconderem). Erros aparecem dentro da folha e somem quando o formulário é alterado.

## 16.2 Mapeamento do banco legado

Tabela `usuarios` (schema real, `InnoDB`, `latin1`):

```text
CODIGO   int(10) unsigned, PK, auto increment
NOME     varchar(15), not null
SENHA    char(10), not null (texto puro, requisito atual)
PERFIL   int(10) unsigned, not null (referencia perfil_acesso.ID)
```

Tabela `perfil_acesso` (somente leitura):

```text
ID         int(10) unsigned, PK, auto increment
DESCRICAO  varchar(45), not null
```

Escritas autorizadas em `usuarios`:

- **cadastro:** um `INSERT` (`NOME`, `SENHA`, `PERFIL`; `CODIGO` é gerado pelo banco);
- **edição:** um `UPDATE` explícito pelo `CODIGO`, alterando **somente** `SENHA` e `PERFIL`. `SENHA` só entra no `SET` quando o usuário informou uma senha nova; sem input, a coluna **não aparece no `UPDATE`** e mantém o valor atual. O `NOME` nunca é alterado.

Leitura: a listagem lê somente `CODIGO`, `NOME` e `PERFIL` (projeção que **não seleciona `SENHA`**). A senha nunca é devolvida pela API.

Proibido: `DELETE` em `usuarios`, qualquer escrita em `perfil_acesso`, alteração de schema e migrations.

## 16.3 Contrato da API

```text
POST /api/usuarios
Body: { "nome": "Maria", "senha": "1234", "perfil": 2,
        "administrador": { "username": "Carlos", "password": "***" } }
201: { "codigo": 60, "nome": "Maria", "perfil": 2 }      (a senha nunca é devolvida)
400 DADOS_INVALIDOS | 401 CREDENCIAIS_INVALIDAS | 403 ACESSO_NEGADO
409 USUARIO_JA_EXISTE | 503 BANCO_INDISPONIVEL

GET /api/usuarios/perfis-acesso
200: [ { "id": 1, "descricao": "..." }, ... ]            (ordenado por ID)

POST /api/usuarios/consulta                               (POST para levar as credenciais no corpo)
Body: { "administrador": { "username": "Carlos", "password": "***" } }
200: [ { "codigo": 7, "nome": "ANA", "perfil": 2 }, ... ] (ordenado por nome; sem senha)
401 CREDENCIAIS_INVALIDAS | 403 ACESSO_NEGADO | 503 BANCO_INDISPONIVEL

PATCH /api/usuarios/{codigo}
Body: { "senha": "nova", "perfil": 2,
        "administrador": { "username": "Carlos", "password": "***" } }
      ("senha" omitida, nula ou vazia = manter a senha atual)
200: { "codigo": 7, "nome": "ANA", "perfil": 2 }
400 DADOS_INVALIDOS | 401 CREDENCIAIS_INVALIDAS | 403 ACESSO_NEGADO
404 USUARIO_NAO_ENCONTRADO | 503 BANCO_INDISPONIVEL
```

## 16.4 Regras de negócio (somente em UseCase e Service)

**Listagem:** autentica o administrador (`401`), exige `PERFIL = 3` (`403`) e lista os usuários por nome.

**Edição**, ordem de verificação no UseCase:

1. Autentica o administrador (`401`) e exige `PERFIL = 3` (`403`).
2. O usuário alvo (`codigo`) deve existir. Falha: `404`.
3. `perfil`: obrigatório e existente em `perfil_acesso`. Falha: `400`.
4. **Auto-edição:** o administrador pode trocar a própria senha, mas **não o próprio perfil**. Se o alvo é o próprio administrador e o perfil informado difere do atual: `403`.
5. `senha`: nula ou vazia significa manter. Se informada, vale a mesma regra do cadastro (não só espaços, no máximo 10 caracteres, só latin1). Falha: `400`.
6. Grava `PERFIL` (e `SENHA`, se informada) e devolve `codigo`, `nome` e `perfil`.

**Cadastro**, ordem de verificação no UseCase:

1. Autentica o administrador (`administrador.username` + `administrador.password`) como no login. Falha: `401`.
2. O administrador deve ter `PERFIL = 3`. Caso contrário: `403`.
3. `nome`: obrigatório, com `trim` e **sempre convertido para maiúsculas** (antes das demais checagens, pois a conversão pode alterar o tamanho, como `ß` → `SS`, ou sair do latin1), no máximo 15 caracteres. `senha`: obrigatória (não pode ser só espaços), sem `trim`, **sem espaço no começo nem no fim** (a coluna `SENHA` é `CHAR(10)` e o banco descarta o espaço final ao gravar, o que impediria o login), no máximo 10 caracteres. Ambos somente com caracteres representáveis em latin1 (`windows-1252`). Falha: `400`.
4. `perfil` deve existir em `perfil_acesso`. Falha: `400`.
5. O `nome` não pode existir em `usuarios`, sem diferenciar maiúsculas de minúsculas. Falha: `409`. A checagem e o `INSERT` não são atômicos porque não é permitido criar índice único; o risco é aceito.
6. Grava o usuário e devolve `codigo`, `nome` e `perfil`.

## 16.5 Segurança e logs

- A senha do administrador fica **somente em memória** no app (nunca em `sessionStorage`/`localStorage`) e é descartada no logout. Sessão restaurada sem a senha em memória exige novo login.
- A senha continua em texto puro (requisito atual) e a API continua sem token; a API revalida o administrador a cada cadastro, edição e listagem.
- A **senha é comparada de forma exata** no login, na revalidação das credenciais e na senha do caixa (`BINARY`, diferencia maiúsculas, minúsculas e acentos). O **nome** do usuário continua sem diferenciar maiúsculas de minúsculas, pois é gravado sempre em maiúsculas. A consulta de autenticação não seleciona a coluna `SENHA`.
- Se o administrador troca a própria senha, o app atualiza a senha mantida em memória. Se a senha ou o perfil de **outro** administrador for alterado, a sessão dele fica defasada: a próxima chamada recebe `401`/`403` e o app pede novo login. Qualquer `401` numa chamada feita com as credenciais da sessão (alteração de preço, entrada no estoque, logs, usuários) encerra a sessão e leva à tela de login com o aviso "Sua sessão expirou ou sua senha foi alterada. Entre novamente.".
- Log em `info` apenas de `codigo`, `perfil` (e, na edição, `senhaAlterada=true|false`). Nunca registrar senha (própria ou do administrador).
- O mesmo modelo de credenciais no corpo, revalidadas a cada chamada, vale para a alteração de preço, a entrada no estoque e a consulta de logs (seção 17).

---

# 17. Feature — Auditoria de alterações de preço e estoque

## 17.1 Objetivo

Registrar, em tabela própria do app, **somente as alterações bem-sucedidas** de preço (`PATCH /api/produtos/{id}`) e de entrada no estoque (`POST /api/produtos/{id}/entrada-estoque`), com quem fez, quando, em qual produto e os valores antigo e novo. O administrador (`PERFIL = 3`) consulta esses registros em **Menu › Logs de alterações**, e cada usuário vê as próprias alterações em **Menu › Meu histórico** (seção 17.7).

## 17.2 Tabela `logs_alteracoes` (nova, exclusiva do app)

Não é tabela legada: foi criada para o app por exceção autorizada às restrições da seção 50. O DDL fica em `docs/sql/logs_alteracoes.sql` e é executado **manualmente** pelo DBA (sem migrations; `ddl-auto: none`). MySQL 5.5, `InnoDB`, `latin1`.

| Coluna | Tipo | Conteúdo |
|---|---|---|
| `ID` | `int(10) unsigned` PK, auto_increment | gerado pelo banco |
| `DATA_HORA` | `datetime` NOT NULL | gravada pelo app (`Clock`, `America/Sao_Paulo`); igual em todas as linhas de uma operação |
| `USUARIO` | `varchar(15)` NOT NULL | `usuarios.NOME` autenticado na requisição |
| `TABELA` | `varchar(50)` NOT NULL | `produtos` |
| `CODIGO_PRODUTO` | `varchar(13)` NOT NULL | cópia de `produtos.CODIGO_PRODUTO` |
| `DESCRICAO_PRODUTO` | `varchar(60)` NOT NULL | cópia de `produtos.DESCRICAO` |
| `ACAO` | `varchar(30)` NOT NULL | enum `AcaoLog`: `ALTERACAO_PRECO_APP` ou `ENTRADA_ESTOQUE_APP` (sufixo `_APP` identifica os registros do app) |
| `CAMPO` | `varchar(30)` NOT NULL | coluna alterada: `PRECO_UNITARIO`, `ESTOQUE_ATUAL`, `PRECO_CUSTO` ou `DATA_VENCIMENTO` |
| `VALOR_ANTIGO` / `VALOR_NOVO` | `varchar(255)` NULL | texto: preços com 2 casas (`9.50`), estoque com 3 (`31.000`), data `yyyy-MM-dd` |

Sem chave estrangeira para tabelas legadas. Índices: `DATA_HORA`, (`CODIGO_PRODUTO`, `DATA_HORA`) e (`USUARIO`, `DATA_HORA`). O usuário do banco recebe `GRANT SELECT, INSERT` na tabela; **nunca** `UPDATE` ou `DELETE`.

## 17.3 O que é gravado

Uma linha por **campo que de fato mudou**, todas com o mesmo `DATA_HORA`:

- **Alteração de preço:** uma linha `PRECO_UNITARIO`. Se o novo preço for numericamente igual ao atual, a API responde `204` como antes e **nenhuma linha é gravada**. O app evita esse caso na origem: ao digitar o mesmo preço, a tela exibe o aviso "o novo preço é igual ao preço atual" e mantém o botão de salvar desabilitado (a API segue tolerante a clientes que enviem o mesmo valor). Preço antigo nulo grava `VALOR_ANTIGO = NULL`.
- **Entrada no estoque:** `ESTOQUE_ATUAL` sempre (a quantidade é maior que zero, então há ao menos uma linha); `PRECO_CUSTO` somente se mudou; `DATA_VENCIMENTO` somente se informada, com `VALOR_ANTIGO = NULL` porque a coluna é somente de escrita no legado. Estoque nulo conta como `0.000`.
- Operações que falham (credenciais, dados inválidos, produto inexistente, limite de estoque, banco) **não** geram log.

## 17.4 Identidade e transação

- Os dois endpoints passam a exigir `"usuario": { "username", "password" }` no corpo (qualquer perfil). A API autentica como no login (`401` `CREDENCIAIS_INVALIDAS`) e grava o `NOME` confirmado. A senha nunca é registrada. Corpo sem `usuario` retorna `400`.
- Na API, o caso de uso executa tudo em **uma transação** (`ExecutarEmTransacaoOutputPort`): leitura do produto com bloqueio (`SELECT ... FOR UPDATE`, para o valor antigo ser exato), `UPDATE` em `produtos` e `INSERT` do log. Se o log falhar, a alteração é desfeita (`503`). Todo sucesso tem log.
- A hora e as linhas são montadas pelo `LogAlteracaoService`; os adapters apenas persistem.

## 17.5 Consulta (somente perfil 3)

```text
POST /api/logs-alteracoes/consulta
Body: { "administrador": { "username": "Carlos", "password": "senha" },
        "busca": "maria", "acao": "ALTERACAO_PRECO_APP",
        "dataInicial": "2026-11-01", "horaInicial": "08:00",
        "dataFinal": "2026-11-30", "horaFinal": "18:30",
        "pagina": 0, "tamanho": 20 }
      (todos os filtros são opcionais)

200: { "itens": [ { "id", "dataHora", "usuario", "tabela", "codigoProduto", "descricaoProduto",
                    "acao", "campo", "valorAntigo", "valorNovo" } ],
       "pagina": 0, "tamanho": 20, "totalElementos": 41, "totalPaginas": 3 }
400 DADOS_INVALIDOS | 401 CREDENCIAIS_INVALIDAS | 403 ACESSO_NEGADO | 503 BANCO_INDISPONIVEL
```

Ordenação `DATA_HORA` e `ID` decrescentes. Paginação no servidor: página a partir de 0, tamanho padrão 20 e máximo 50. Somente leitura.

Regras de filtro (somente em `LogAlteracaoService`):

- **`busca`:** texto livre único, com `trim` e no máximo 60 caracteres. Procura, de forma **parcial e sem diferenciar maiúsculas**, em `USUARIO`, `CODIGO_PRODUTO` e `DESCRICAO_PRODUTO` (basta casar em um dos três). `%`, `_` e `\` digitados valem como texto comum. Não existem mais filtros separados de usuário e de código do produto.
- **Período com hora (`HH:mm`):** a hora exige a data correspondente (`horaInicial` sem `dataInicial`, ou `horaFinal` sem `dataFinal`, retorna `400`). Sem `horaInicial` o período começa às 00:00; sem `horaFinal` ele vai até o fim do dia final; com `horaFinal`, o **minuto informado é incluído** (segundos são descartados).
- **`400`** para: busca maior que 60 caracteres, hora sem data, início do período posterior ao fim, página negativa e tamanho fora de 1–50.
- O filtro por nome exato de usuário existe apenas internamente, para o histórico pessoal (seção 17.7); a requisição do administrador não o aceita.

## 17.6 App

- No **Menu** (botão inferior, com ícone de menu), o item "Logs de alterações" **só é exibido para `perfil === 3`**; os demais perfis não o veem na tela, e a rota `/menu/logs` também os devolve ao Menu. Ao tocar no item, o app pede a **senha do caixa** (validada em `senha.SENHA_CAIXA`, de uso único, como na gestão de usuários) e só então abre `/menu/logs`. A rota é protegida por guard: exige perfil 3 **e** a senha do caixa recém-validada; sem uma das duas, volta ao Menu (recarregar a tela exige a senha de novo).
- A tela da consulta tem, de cima para baixo: (1) uma **barra de pesquisa única** ("Buscar por usuário, código ou produto"), aplicada sozinha 400 ms depois de parar de digitar ou na hora com Enter; (2) uma linha com os **filtros rápidos de ação** ("Todas", "Alteração de preço" e "Entrada no estoque", aplicados ao tocar) e o **ícone de funil** (`funnel-outline`), que abre o modal de **filtros avançados**. **Por padrão o período é o mês atual**, do primeiro ao último dia (data do aparelho), aplicado já na primeira consulta; a linha "Período: 01/11/2026 a 30/11/2026" mostra o que está filtrado. O modal tem o período com **data e hora** de início ("De") e de fim ("Até"), o atalho "Usar o mês atual" (preenche o rascunho) e os botões "Aplicar" e "Todas as datas" (remove o período e mostra registros de qualquer data); fechar sem aplicar descarta o rascunho. O funil mostra uma bolinha com a quantidade de datas ativas (inicial e final) Abaixo ficam os cartões com data/hora, ação, produto, campo e valores antigo → novo, e a paginação de 20 em 20 feita pela API. Busca, ação e período se combinam.
- Validação no modal (e na API): hora só com a data correspondente e início do período não posterior ao fim. Uma nova consulta cancela a anterior, para uma resposta antiga não sobrescrever a mais recente.
- As telas de alteração de preço e de entrada no estoque enviam as credenciais do usuário logado (mantidas só em memória). Sem a senha em memória a ação falha com "Sua sessão expirou" e a tela de logs pede novo login. Na entrada no estoque, `401` é tratado como "nada foi gravado" (não dispara a recarga do produto).

## 17.7 Histórico pessoal ("Meu histórico")

Qualquer usuário (perfis 1, 2 e 3) vê **somente as próprias** alterações, no **Menu › Meu histórico**, sem senha do caixa (é o histórico do próprio usuário e a API revalida a senha dele a cada consulta). Não altera a tabela nem o `GRANT`: é o mesmo `SELECT` da seção 17.5, filtrado pelo usuário autenticado.

```text
POST /api/logs-alteracoes/meu-historico
Body: { "usuario": { "username": "Maria", "password": "1234" },
        "busca": "refri", "acao": "ENTRADA_ESTOQUE_APP",
        "dataInicial": "2026-11-01", "horaInicial": "08:00",
        "dataFinal": "2026-11-30", "horaFinal": "18:30",
        "pagina": 0, "tamanho": 20 }
      (todos os campos, exceto "usuario", são opcionais; não existe campo de filtro por usuário)

200: o mesmo formato da seção 17.5 ({ "itens": [...], "pagina", "tamanho", "totalElementos", "totalPaginas" })
400 DADOS_INVALIDOS | 401 CREDENCIAIS_INVALIDAS | 503 BANCO_INDISPONIVEL
```

- **Segurança:** o corpo não tem campo de filtro por usuário. O caso de uso autentica e **sempre** restringe a consulta ao `usuarios.NOME` do usuário autenticado; ninguém consulta o histórico de outro, nem o perfil 3 por este endpoint. Não há `403`.
- **Filtros:** os mesmos da seção 17.5 e com as mesmas regras e erros `400` (`LogAlteracaoService.montarFiltroPessoal` reaproveita as regras de `montarFiltro`): `busca` (parcial, sem diferenciar maiúsculas; no histórico pessoal o útil é o código ou o nome do produto), `acao` e período com data e hora. Ordenação `DATA_HORA` e `ID` decrescentes; página a partir de 0, tamanho padrão 20 e máximo 50.
- **Tela:** acima da lista ficam os **mesmos filtros da tela de logs** (componente compartilhado `app-log-filters`): barra de pesquisa ("Buscar por código ou produto"), filtros rápidos de ação e funil com o modal de período (data e hora). **Por padrão o período é o mês atual.** Cada mudança de filtro recomeça a lista na primeira página e descarta uma consulta em andamento. Cada operação é um cartão com data/hora, produto (descrição e código), rótulo da ação e **somente os campos que mudaram** ("Campo: antigo → novo"). As linhas de uma operação (até 3 numa entrada no estoque) chegam contíguas e o app as agrupa por (`dataHora`, `codigoProduto`); como os filtros valem para a operação inteira (mesmo produto e mesma data/hora), um cartão nunca aparece pela metade. A lista usa "Carregar mais" e, se uma operação ficar dividida entre duas páginas, o app a junta ao anexar a página seguinte. Sem registros: "Nenhuma alteração encontrada para os filtros escolhidos." (ou "Você ainda não fez alterações.", sem nenhum filtro). Sem a senha em memória, o app pede novo login.
- A rota `/menu/historico` exige apenas sessão e servidor configurados (sem guard de perfil nem de senha do caixa).

---

# 18. Licenciamento e período de teste

## 18.1 Objetivo e ameaça

Cada instalação ganha **30 dias de teste grátis**, uma única vez por CNPJ e por computador. Depois disso, a API fica bloqueada até a licença ser contratada. O cliente controla o banco legado, o disco, o `.env`, o relógio do Windows e os dados do APK. Por isso, **nenhuma dessas fontes decide se a licença é válida**:

- a data de início e a de término do teste são registradas e calculadas somente no **servidor de licenças** (`servidor-licencas/`: Cloudflare Workers + D1 + Access);
- o servidor de licenças assina um token com **Ed25519**. A chave privada existe apenas como secret do Worker; a chave pública fica embutida no código do backend (`BeanConfiguration.CHAVE_PUBLICA_LICENCA`), nunca em variável de ambiente;
- nada da licença é gravado no banco legado. Não há tabela nova nem migration.

## 18.2 Token

```text
token   = base64url(payload) + "." + base64url(Ed25519(ASCII da primeira parte))
payload = v1|cnpj|tipo|situacao|inicioTeste|expiraEm|emitidoEm|validoAte|fingerprintHash
```

- `tipo`: `TESTE` ou `PAGA`; `situacao`: `ATIVA` ou `REVOGADA`.
- Horários em segundos desde a época, sempre do relógio do servidor de licenças. `expiraEm` vazio significa licença sem término.
- `validoAte` = `emitidoEm` + **7 dias** (aluguel): é a tolerância a quedas de internet.
- `fingerprintHash` = SHA-256 de `precificacao:maquina:v1:` + identificação da máquina: `MachineGuid` do Windows e números de série da BIOS e da placa-mãe (em outros sistemas, `/etc/machine-id`). O valor bruto nunca sai da máquina.
- O contrato é coberto pelos dois lados com o mesmo token fixo: `LicencaServiceContratoTest` (Java) e `servidor-licencas/test/api.test.ts`.

## 18.3 Avaliação (somente em `LicencaService`)

O token fica em `C:\ProgramData\PrecificacaoAPI\licenca.dat` (`LICENCA_ARQUIVO`), junto com o maior `emitidoEm` já visto. A cada requisição, a situação é avaliada nesta ordem:

| Situação | Quando |
|---|---|
| `NAO_ATIVADA` | não há arquivo de licença (ou ele está ilegível) |
| `INVALIDA` | assinatura ou formato inválidos, ou token de outra máquina |
| `REVOGADA` | bloqueada no painel |
| `RELOGIO_INCONSISTENTE` | relógio local mais de 5 minutos antes do maior `emitidoEm` já visto |
| `EXPIRADA` | agora ≥ `expiraEm` |
| `RENOVACAO_PENDENTE` | agora > `validoAte` (mais de 7 dias sem confirmar pela internet) |
| `ATIVA` | nenhuma das anteriores |

`diasRestantes` arredonda para cima. O backend renova o token a cada 6 horas: um agendador roda de hora em hora e o caso de uso só chama o servidor de licenças quando a última emissão tem 6 horas ou mais. A renovação é também o sinal de vida que aparece no painel.

**Contagem de logins:** cada login bem-sucedido (`POST /api/auth/login`) soma 1 ao dia, no horário de Brasília (`RegistrarLoginUseCase`), em `uso.dat`, ao lado do `licenca.dat`, com os últimos 31 dias. A renovação envia esses totais no campo opcional `logins` (`{ "AAAA-MM-DD": total }`); reenviar é inofensivo, porque o servidor fica com o maior total de cada dia. Só números saem do mercado, sem nomes de usuário. A falha ao gravar ou ler o arquivo nunca impede o login nem a renovação. É estatística: o relógio local não interfere na validade da licença.

**Confirmação no login:** todo `POST /api/auth/login` força a renovação antes da avaliação local (`ConfirmarLicencaNoLoginUseCase`, chamado pelo `ConfirmacaoLicencaLoginInterceptor`, registrado só no login e antes do `LicencaInterceptor`). Assim, um bloqueio feito no painel já recusa esse login com `403 LICENCA_INVALIDA`. O login espera no máximo 5 segundos: sem resposta a tempo, com o servidor indisponível ou com recusa, segue com o token atual (a renovação que passou do tempo termina em segundo plano). O preflight de CORS não dispara a confirmação.

## 18.4 Bloqueio

`LicencaInterceptor` (registrado em `LicencaWebConfiguration`) chama `ExigirLicencaAtivaUseCase` em toda rota `/api/**`. As exceções são `/api/licenca/**` e `/api/configuracoes/conexao`; o `/actuator/health` fica fora de `/api`. Fora de `ATIVA`, a resposta é **`403 LICENCA_INVALIDA`**, com a mensagem da situação, e o app abre a tela de licença.

## 18.5 Contrato da API

```text
GET  /api/licenca/status       → 200 { situacao, ativa, tipo, cnpj, expiraEm, diasRestantes, validoAte, mensagem }
POST /api/licenca/ativar-teste → Body: { "cnpj": "11.222.333/0001-81", "email": "contato@mercado.com.br",
                                         "administrador": { "username": "Carlos", "password": "senha" } }
                                 200 (mesmo formato do status) | 400 DADOS_INVALIDOS | 401 CREDENCIAIS_INVALIDAS
                                 403 ACESSO_NEGADO | 409 LICENCA_RECUSADA | 503 SERVIDOR_LICENCA_INDISPONIVEL
POST /api/licenca/sincronizar  → força a renovação agora; 200 (status) | 409 LICENCA_RECUSADA | 503 SERVIDOR_LICENCA_INDISPONIVEL
```

- A ativação exige um administrador (perfil 3), revalidado como nos demais endpoints. O CNPJ pode ser numérico ou alfanumérico (novo formato de julho de 2026), com ou sem máscara, e é validado pelos dígitos verificadores.
- Ativar de novo na **mesma máquina com o mesmo CNPJ** devolve o mesmo período, sem reiniciá-lo. Um CNPJ que já usou o teste em outra máquina, ou uma máquina já usada por outro CNPJ, recebe `409`.

## 18.6 Servidor de licenças e painel

- `POST /trial` e `POST /renovar` são públicos; o backend só envia CNPJ, e-mail, `fingerprintHash`, versão e, na renovação, a contagem de logins por dia (seção 18.3). O servidor aceita somente datas dos últimos 35 dias (até amanhã) e inteiros de 1 a 100000; o resto é ignorado sem falhar a renovação.
- `/painel` fica protegido pelo Cloudflare Access (login por e-mail ou Google) e confere também o JWT `Cf-Access-Jwt-Assertion`. Mostra os mercados com situação, prazo, último contato (destacado após 24 h) e versão.
- Busca por nome (sem diferenciar acentos), CNPJ (com ou sem máscara) ou e-mail, com filtro de situação (`?q=&situacao=`). A busca vale para a tabela e para os gráficos; os contadores do topo são gerais e não incluem excluídos.
- Gráficos de logins por dia (30), semana (12, de segunda a domingo) ou mês (12), com total, ranking por mercado e tabela equivalente; o detalhe do mercado tem o mesmo gráfico no tempo. São gerados no servidor em HTML e CSS, sem JavaScript. "Sem dados" indica um mercado que nunca enviou logins.
- **Exclusão (soft delete):** a coluna `instalacoes.excluido_em` (migration `0003` do D1) guarda o instante da exclusão; nada é apagado. Passa por página de confirmação (`confirmar=sim`), é imediata ou agendada para o fim de um dia (nunca no passado). Excluído, o mercado sai da lista (aparece no filtro "Excluídos"), recebe token `REVOGADA` e não ganha novo teste. Com agendamento, o token continua `ATIVA`, mas `validoAte` não passa da data, para valer mesmo sem internet. "Restaurar" desfaz a exclusão ou cancela o agendamento e mantém o bloqueio que já existia. Mercado excluído não aceita outras ações.
- Ações do painel: renomear, estender o prazo, marcar como paga (com ou sem término), bloquear e desbloquear, e liberar a troca de máquina (a próxima ativação com o mesmo CNPJ vincula o novo computador, mantendo o prazo). Toda ação fica na tabela `eventos`.
- Teste grátis: "Definir teste até" (tipo `TESTE`, término no fim do dia escolhido, também a partir de uma licença paga) e "Reiniciar teste" (novo período de 30 dias a partir de agora; `inicio_teste` passa a ser agora).
- A liberação da troca de máquina passa por uma página de confirmação com as consequências e só é aceita com `confirmar=sim`. A máquina desvinculada fica em `instalacoes.fingerprint_anterior` (migration `0002` do D1 do servidor de licenças, sem relação com o banco legado), o que permite **reverter** a liberação enquanto nenhum computador novo for vinculado e o anterior não pertencer a outro mercado. A vinculação de um computador novo limpa `fingerprint_anterior`. Liberar uma instalação já liberada é recusado.
- Histórico do mercado: 20 eventos por página, do mais recente ao mais antigo, com filtro opcional por período (`?de=AAAA-MM-DD&ate=AAAA-MM-DD`, dias inteiros no horário de Brasília).
- As mudanças chegam ao mercado no próximo login de qualquer usuário, na renovação seguinte (até 6 h) ou na hora, pelo botão "Verificar agora" do app. Quem já está logado só é bloqueado na renovação seguinte ou no "Verificar agora".
- A configuração está em `servidor-licencas/README.md`.

## 18.7 App

- Rota `/licenca`, protegida somente por `configurationGuard`. Mostra a situação, os dias restantes, o CNPJ e o término; o formulário de ativação (CNPJ com máscara, e-mail e credenciais do administrador) aparece em `NAO_ATIVADA` e `INVALIDA`. Tem também os botões "Verificar agora" e "Continuar".
- `licenseGuard` na rota `login` abre a tela de licença quando ela não está ativa; se o servidor não responder, segue para o login.
- `appErrorInterceptor`: `403 LICENCA_INVALIDA` leva para `/licenca`. As mensagens de `LICENCA_*`, `SERVIDOR_LICENCA_INDISPONIVEL` e `DADOS_INVALIDOS` (`400`, ex.: "Informe um CNPJ válido.") vêm do servidor; sem mensagem, vale o texto genérico do status. A API nunca devolve texto técnico do framework em `DADOS_INVALIDOS`.
- Menu: item **Licença** e aviso "Teste: faltam N dias" quando faltam 7 dias ou menos.

## 18.8 Limites conhecidos

- O JAR e o APK não são ofuscados. Quem altera o JAR consegue pular a verificação. As medidas acima fecham as fraudes por banco, arquivo, relógio e reinstalação.
- Com a internet desligada e o relógio "congelado" entre a última emissão e o término, o aluguel de 7 dias não expira. Mitigações futuras: ofuscação, hash do JAR conferido na renovação e consulta do CNPJ na Receita antes de conceder o teste.

---

# 19. Concorrência e consistência

O app é usado ao mesmo tempo por até cerca de 20 pessoas, além do sistema legado. Regras:

- **Alteração de preço com conferência:** o app envia `precoAnterior` (o preço que o atendente via). Dentro da transação, com a linha bloqueada (`SELECT ... FOR UPDATE`), se `PRECO_UNITARIO` for diferente do preço exibido, nada é gravado e a API retorna `409` `PRECO_ALTERADO`. O app recarrega o preço atual, mantém o valor digitado e exige nova confirmação. Sem `precoAnterior` (versões antigas do app), a conferência não acontece. A comparação é numérica (`9.5` = `9.50`).
- **Entrada no estoque:** incremento atômico no banco (seção 15.2), seguro com vendas e entradas simultâneas.
- **Bloqueios:** cada conexão define `innodb_lock_wait_timeout = 5` (sessão). Se a linha do produto ficar bloqueada por mais tempo, a API responde `503` `REGISTRO_EM_USO` ("Este produto está sendo alterado em outro terminal. Tente novamente em instantes."), sem gravar nada.
- **Pool de conexões:** Hikari com no máximo 10 conexões. Falha ao obter conexão ou abrir a transação responde `503` `BANCO_INDISPONIVEL`.
- **Licença:** a renovação forçada (login e `POST /api/licenca/sincronizar`) é feita uma vez só quando chega ao mesmo tempo; quem chega depois aguarda o resultado da renovação em andamento. A gravação do arquivo da licença usa arquivo temporário exclusivo e troca atômica.
- **Erros HTTP:** rota inexistente `404` `RECURSO_NAO_ENCONTRADO`, método não suportado `405` `METODO_NAO_SUPORTADO`, corpo em formato não suportado `415` `TIPO_NAO_SUPORTADO`; nunca `500` nesses casos.

---

# 35. Conectividade

Criar `ConnectivityService`.

Responsabilidades:

- consultar `/actuator/health`;
- expor estado da API;
- permitir nova tentativa;
- diferenciar erro de rede de produto não encontrado.

Não implementar cache offline.

---

# 39. Padrões de qualidade

- usar nomes claros com sufixo do pacote pertencente a classe, exceto model. Ex para ports: NomeOutputPort;
- não expor entidades JPA;
- não versionar secrets;
- manter métodos coesos.

---

# 40. Logs

Registrar:

- inicialização;
- indisponibilidade do banco;
- tentativas de atualização;
- atualizações do banco concluídas com sucesso;
- quantidade de linhas de auditoria gravadas (seção 17), com a ação e o código do produto, sem credenciais;
- tentativa e conclusão de entrada no estoque, com o `id` do produto (nunca quantidade, custo ou data);
- operações sem linha afetada (produto inexistente ou limite de estoque), em `WARN`;
- falhas de banco com método, rota, classe da exceção, causa raiz, `SQLState` e código de erro do MySQL, e os
  contadores do pool de conexões quando ele se esgota;
- erros inesperados com método, rota e stack trace;
- uma linha de acesso por chamada da API, no fim dela (`AcessoLogFilter`): método, rota (sem query string), status,
  `erro=<code>` devolvido pela API, tempo em ms e `usuario=<codigo>`; ex.:
  `Requisição PATCH /api/produtos/950 -> 409 em 18 ms erro=PRECO_ALTERADO usuario=77`. Fica em `WARN` nas respostas
  5xx, 401 e 403 e nas chamadas a partir de `app.log.requisicao-lenta-ms` (2000), marcadas com `[LENTA]`; o
  `/actuator` não é registrado e o pré-voo do CORS fica em `DEBUG`;
- a partida (`CicloDeVidaLogConfiguration`): versão, Java, porta, perfis, arquivo de log, endereço do banco
  (`host:porta/base`), se o banco respondeu e a situação da licença (`WARN` com orientação se o banco estiver
  inacessível ou a licença inativa), e o desligamento normal. A linha de desligamento **não** é escrita quando o
  processo é finalizado à força (`3 - Parar`/`4 - Reiniciar` do pacote e queda de energia); só é garantida em
  desligamento educado (Ctrl+C). Para tornar essas paradas visíveis, a API grava o marcador
  `api-em-execucao.marker` (PID e hora de início) ao lado do arquivo de log quando fica pronta e o apaga no
  desligamento normal (`MarcadorExecucao`). Se na próxima partida ele ainda existir, registra em `INFO` que a execução
  anterior terminou sem registrar encerramento, ou em `WARN` se o PID dela ainda existir (possível segunda
  instância). Só uma instância que ficou pronta apaga o marcador, e só o seu: uma partida que falha (porta ocupada)
  não o toca. Sem `logging.file.name` não há marcador.

Não registrar:

- senha;
- credenciais;
- nome de usuário (somente `codigo` e `perfil`);
- query string, corpo e cabeçalhos das requisições;
- usuário, senha ou query string da URL do banco (`LogSeguro.enderecoBanco` mostra só `host:porta/base` e omite
  tudo o que não tiver cara de endereço), CNPJ e token da licença;
- SQL, parâmetros ou valores de colunas;
- mensagens de exceção do driver ou do framework, que podem trazer valores (ex.: `Duplicate entry 'x' for key`);
- tokens;
- stack trace em resposta HTTP.

Regras de implementação:

- Falhas são registradas por `LogSeguro` (`util/`): `detalhesBanco` (causa, `SQLState`, código de erro e a mensagem do
  pool), `resumo` (cadeia de classes e, em erro de arquivo, o caminho) e `semMensagens` (stack trace sem o texto
  das mensagens). Nunca registrar `exception.getMessage()` direto.
- `org.hibernate.engine.jdbc.spi.SqlExceptionHelper` fica em `OFF` (ele imprime a mensagem do driver);
  `org.hibernate.SQL` fica em `WARN`. Os perfis `dev` e `prod` não ligam SQL nem parâmetros.
- Cada requisição recebe um `requestId` de 8 caracteres (`RequestIdFilter`), gerado no servidor, escrito entre
  colchetes em todas as linhas dela (`[-]` fora de requisição) e devolvido no cabeçalho `X-Request-Id`; um valor
  enviado pelo cliente é ignorado. O `UsuarioPersistenceAdapter` guarda só o `codigo` de quem se autenticou no MDC
  (`ContextoLog.USUARIO_CODIGO`) e o `RequestIdFilter` o limpa ao fim da requisição.
- O `GlobalExceptionHandler` deixa o `code` do erro no atributo `ContextoLog.CODIGO_ERRO` da requisição, e o
  `AcessoLogFilter` o escreve na linha de acesso.
- Os logs INFO da partida do Hibernate, Tomcat, Spring Data e afins ficam em `WARN` (`application.yml`), para o que
  importa não se perder; o `/actuator/health` usa só o indicador `legacyDatabase` (`management.health.db` desligado).
- O arquivo é gravado em UTF-8, com rotação diária e por tamanho (`.gz`), retenção de 60 dias, 10 MB por arquivo e
  300 MB no total, e a limpeza também roda ao iniciar. `backend/logs/` não é versionado.

---

# 42. Build do backend

```bash
./mvnw clean test
./mvnw clean verify
./mvnw clean package
```

O build deve falhar se os testes falharem.

---

# 43. Build do aplicativo

```bash
npm install
npm run lint
npm test
ionic build
npx cap sync android
npx cap open android
```

Gerar APK assinado.

---

# 50. Restrições

Não se deve:

- alterar tabelas legadas;
- criar migrations (a tabela `logs_alteracoes` é criada somente pelo script manual `docs/sql/logs_alteracoes.sql`, executado pelo DBA);
- gravar em `logs_alteracoes` além de `INSERT`, ou executar `UPDATE`/`DELETE` nela (seção 17);
- cadastrar produtos;
- excluir produtos;
- gravar em `usuarios` além do `INSERT` de `NOME`/`SENHA`/`PERFIL` e do `UPDATE` de `SENHA`/`PERFIL` pelo `CODIGO` (seção 16), alterar o `NOME` de um usuário, excluir usuários, ler ou devolver `SENHA` na listagem, ou gravar em `perfil_acesso`;
- alterar preço de custo fora do fluxo de Entrada no Estoque (seção 15);
- gravar em colunas diferentes de `PRECO_UNITARIO` (alteração de preço) e de `ESTOQUE_ATUAL`/`PRECO_CUSTO`/`DATA_ATUALIZACAO`/`DATA_VENCIMENTO` (entrada no estoque);
- gravar `DATA_VENCIMENTO` quando o usuário não informou a data (a coluna deve permanecer inalterada);
- mapear, ler ou gravar colunas do legado não autorizadas na seção 14;
- somar estoque em memória e gravar o resultado (o incremento deve ser atômico no banco);
- acessar banco diretamente pelo app;
- usar `ddl-auto=update`, `create` ou `create-drop`;
- usar produção em testes;
- usar `double` para preço;
- guardar dados de licença no banco legado, usar o relógio local como fonte da data de início ou de término do teste, ler a chave pública de licença de variável de ambiente, versionar a chave privada ou criar forma de desligar o bloqueio por configuração (seção 18);
- acoplar domínio a Spring ou JPA;
- adicionar NgRx;
- inventar colunas;
- presumir unicidade sem validar;
- ignorar testes falhos.

Em divergência com o schema real:

1. preservar o legado;
2. não alterar automaticamente;
3. documentar;
4. adaptar o mapeamento;
5. solicitar decisão humana quando a regra mudar.

---
