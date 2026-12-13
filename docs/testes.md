# Testes

Backend: `mvn clean verify` executa JUnit 5/Mockito, testes web com MockMvc e a verificação JaCoCo. O limite é de 100% das linhas consideradas pelo relatório, incluindo integralmente os Use Cases e Services. Classes puramente estruturais ou de infraestrutura, como configurações, entidades JPA, requests, responses e bootstrap, não entram no cálculo.

Os testes unitários seguem AAA (Arrange, Act, Assert). Casos de uso, serviços, mappers, controllers e adapters possuem testes sem acesso ao banco real. Repositórios, portas externas e infraestrutura são substituídos por mocks.

A auditoria (`logs_alteracoes`) é coberta sem banco real: `LogAlteracaoServiceTest` (linhas por ação, custo igual ou diferente, busca, período com hora e filtro pessoal), use cases de preço, entrada e consulta (credenciais, perfil 3, transação, falha do log), `LogAlteracaoPersistenceAdapterTest`, `TransacaoPersistenceAdapterTest` (commit e rollback) `ConsultarHistoricoPessoalUseCaseTest` (o filtro de usuário vem sempre da autenticação, inclusive para o perfil 3, combinado com busca, ação e período) e os testes MockMvc dos três controllers, incluindo `/meu-historico`. As consultas JPA e a `Specification` dos logs ficam fora do JaCoCo (pacote `repository`) e devem ser validadas em homologação, depois do DBA criar a tabela.

Concorrência e consistência (seção 19 da especificação) também são cobertas sem banco real: código ligado a mais de um produto (`BuscarProdutoPorCodigoUseCaseTest`, `409 PRODUTO_AMBIGUO` com candidatos e `produtoId` aceito só entre os candidatos), conferência do preço exibido (`AtualizarPrecoProdutoUseCaseTest` e `ProdutoServiceTest`, `409 PRECO_ALTERADO` sem gravar), comparação exata de senha (os testes dos adapters de usuário e da senha do caixa conferem que o SQL usa `BINARY` e não seleciona `SENHA`), renovação forçada simultânea feita uma vez só (`RenovarLicencaUseCaseTest`, `ConfirmarLicencaNoLoginUseCaseTest`), 40 gravações concorrentes do arquivo da licença (`ArquivoLicencaAdapterTest`) e os códigos `404/405/415/503` do `GlobalExceptionHandlerTest`. O tempo de espera por bloqueio (`innodb_lock_wait_timeout`) depende do MySQL e deve ser validado em homologação. No app, os specs cobrem a lista informativa (sem escolha) do código ambíguo e o título "Produto não encontrado" do 404, a recarga do preço em `PRECO_ALTERADO`, a confirmação de senha, a máscara de quantidade com 3 casas, o formato pt-BR do estoque e o retorno ao login em `401` da sessão.

A licença (seção 18) é coberta sem rede nem servidor real. Os testes geram um par Ed25519 próprio (`LicencaTestSupport`):
- `LicencaServiceTest`: assinatura adulterada, formatos inválidos, cada situação, relógio retroativo, aluguel vencido, dias restantes e CNPJ numérico e alfanumérico;
- os use cases de status, exigência, ativação e renovação;
- `ArquivoLicencaAdapterTest` (com `@TempDir`), `IdentificacaoMaquinaAdapterTest`, `ExecutorComandoTest` e `ServidorLicencaHttpAdapterTest` (com `MockRestServiceServer`);
- `RegistrarLoginUseCaseTest` e `ArquivoUsoAdapterTest` (com `@TempDir`): contagem de logins por dia de Brasília, retenção de 31 dias, linhas inválidas e falhas de arquivo que não interrompem o login;
- `LicencaControllerTest`, que inclui o interceptor respondendo `403 LICENCA_INVALIDA`.
- `ConfirmarLicencaNoLoginUseCaseTest` e `ConfirmacaoLicencaLoginInterceptorTest`: o login força a renovação, espera no máximo 5 segundos, segue com o token atual em falha ou sem resposta, ignora o preflight de CORS e já recusa com `403 LICENCA_INVALIDA` um bloqueio trazido pela confirmação.
- `GlobalExceptionHandlerTest`: a mensagem de `400 DADOS_INVALIDOS` é a da regra de negócio e nunca traz texto técnico do framework. Também captura o que o handler realmente escreve no log (`CapturaLog`) e prova que falhas de banco trazem rota, `SQLState` e código de erro sem o valor da mensagem do driver, e que o erro inesperado mantém o stack trace sem as mensagens.
- Logs claros para suporte (seção 40): `AcessoLogFilterTest` (linha de acesso com método, rota, status, tempo, `erro=` e `usuario=`; níveis `INFO`/`WARN`/`DEBUG`; `[LENTA]`; falha não tratada; sem query string, corpo nem cabeçalhos; `/actuator` fora; rota limitada); `CicloDeVidaLogConfigurationTest` (retrato da partida sem credenciais nem CNPJ, banco inacessível, licença inativa ou com falha, valores padrão, desligamento, aviso de execução anterior sem encerramento ou ainda viva, e partida que falhou sem apagar o marcador de outra instância); `MarcadorExecucaoTest` (marcador com PID e hora, leitura, remoção só pelo dono, marcador ilegível, log só no console e falha de gravação sem propagar); `DatabaseHealthIndicatorTest` (causa do banco sem a mensagem do driver); `UsuarioPersistenceAdapterTest` (só o `codigo` do usuário no contexto do log); `ArquivoLicencaAdapterTest`/`ArquivoUsoAdapterTest` (caminho e classe da falha, sem o conteúdo do arquivo).
- Logs sem dados sensíveis (seção 40): `LogSeguroTest` (causa, `SQLState`, pool, cadeia de classes, cópia sem mensagens, causa circular e `enderecoBanco`, que omite usuário, senha e query string da URL do banco); `ProdutoPersistenceAdapterTest` e `LogAlteracaoPersistenceAdapterTest` (o log leva `id`, ação e código do produto, nunca preço, quantidade, custo, data nem usuário); `LicencaAgendamentoConfigurationTest` (falha de renovação sem CNPJ nem token); `RequestIdFilterTest` (id de 8 caracteres, cabeçalho `X-Request-Id`, id enviado pelo cliente ignorado e MDC limpo mesmo com falha); `ConfiguracaoLogTest` (Hibernate sem SQL nem mensagem do driver, UTF-8, `requestId` no padrão, retenção, e perfis `dev`/`prod` sem SQL).

O teste de contrato `LicencaServiceContratoTest` verifica um token fixo assinado pelo Worker com a chave de teste, e `ChavePublicaLicencaTest` garante que a chave de produção embutida é válida.

Servidor de licenças: em `servidor-licencas/`, `npm test` roda o Vitest dentro do runtime do Workers, com D1 local e as migrations aplicadas. Cobre:
- as regras;
- `/trial` (novo, restaurado, recusado por CNPJ e por máquina, troca liberada, validações);
- `/renovar`;
- o JWT do Cloudflare Access, com uma chave RSA gerada no teste e as chaves do time simuladas;
- as páginas e ações do painel, incluindo a proteção contra CSRF;
- a logo do SisBac no cabeçalho do painel (`/painel/marca/*.png`, só com o login do Access) e a CSP sem scripts;
- exclusão imediata e agendada, restauração, token bloqueado, busca e filtros, contagem de logins recebida na renovação e os gráficos (`exclusao-uso.test.ts` e `painel.test.ts`);
- o mesmo token fixo do teste de contrato.

`npm run typecheck` confere os tipos.

Mobile: `npm run lint`, `npm run test:ci` e `npm run build`. A licença é coberta por:
- `LicenseApiService`;
- `licenseGuard` (ativa, inativa, servidor sem resposta);
- a máscara de CNPJ;
- o interceptor (redireciona para `/licenca` em `LICENCA_INVALIDA` e usa as mensagens do servidor nos códigos de licença e em `400 DADOS_INVALIDOS`);
- a tela de licença (ativação, recusa, "Verificar agora", erros e títulos);
- o aviso de fim do teste no Menu. A tela de logs (barra de pesquisa única com espera de 400 ms, filtros rápidos de ação, modal de filtros avançados com data e hora, período padrão do mês atual (com data fixa nos testes), ícone de funil, validação de hora sem data e de período invertido, cancelamento da consulta anterior, paginação, erros por status, novo login sem senha em memória), o item "Logs de alterações" exibido só para o perfil 3 (oculto para os demais), o componente compartilhado de filtros `app-log-filters` (barra de pesquisa, filtros rápidos, funil e modal), o histórico pessoal (filtros, recomeço da lista ao filtrar, descarte da consulta anterior, mensagens de vazio, agrupamento por operação, "Carregar mais", junção de operação dividida entre páginas, estado vazio e erros), o item "Meu histórico" liberado para todos os perfis, o botão inferior "Menu", o pedido da senha do caixa, o guard da rota (perfil 3 e senha do caixa de uso único) e o envio das credenciais nas chamadas de preço e estoque também são mockados. Login (incluindo a senha mantida só em memória), gestão de usuários (tabela, busca, filtros por perfil, paginação, formulário único de cadastro e edição, regras de auto-edição, validações, erros por status e acesso restrito ao perfil 3), configuração persistida da API, IPv4, timeout de conexão, modo interno de configuração, senha do caixa, scanner, HttpClient, navegação, tela de Sucesso, toasts e rota são mockados nos testes; a câmera e a primeira configuração devem ser validadas manualmente em um Android depois de `npx cap sync android`.

## Teste em emulador (Android 10 e telas pequenas)

Para reproduzir problemas de aparelhos antigos ou pequenos sem o aparelho físico, instale pelo Android Studio ou `sdkmanager` o `platforms;android-29` e o `system-images;android-29;google_apis_playstore;x86_64` e crie um AVD (ex.: Pixel 2 com 720×1280 e 320 dpi). `adb shell wm size 480x854` e `adb shell wm density 240` simulam 320×569 dp (use `wm size reset` e `wm density reset` ao terminar).

- A imagem do Android 10 traz o **WebView 74**, abaixo do piso do projeto (Chrome 80+; não tem `min()` nem `aspect-ratio`). Para rodar nela, gere o APK de teste com `BROWSERSLIST="chrome 74" npm run build` (sem alterar o `.browserslistrc`) e confira o visual em um WebView moderno (ex.: AVD Android 15) ou no aparelho.
- Nunca aponte o emulador para a API real: o app só aceita IPv4 na porta 8080. Rode uma API falsa em outra porta do PC e use `adb reverse tcp:8080 tcp:<porta>` com o IP `127.0.0.1` na configuração do app.
- Teclado: com o teclado aberto o WebView encolhe (`android:windowSoftInputMode="adjustResize"`). A Entrada no Estoque compacta o cabeçalho e os textos de ajuda abaixo de 520 px de altura, mostra o aviso de custo logo abaixo do campo e o leva à vista.
