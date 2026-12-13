# Implantação local

1. No computador de desenvolvimento, execute `deploy\windows\Gerar Pacote.bat`. Ele roda `mvnw package` (sem testes) e monta `dist\PrecificacaoAPI` com `app-precificacao-api.jar`, `env.example` e os scripts de `deploy/windows/pacote/`. O pacote não contém credenciais. Ele inclui `VERSAO.txt` com a versão do JAR. **Incremente `<version>` em `backend/pom.xml` a cada release** (nunca reutilize um número já entregue): o app envia essa versão ao servidor de licenças, e o painel mostra na coluna *Versão* e marca com ⚠ os mercados com app anterior à contagem de logins (1.1.0; constante `VERSAO_COM_CONTAGEM_LOGINS` em `servidor-licencas/src/regras.ts`, que deve ser igual ao `pom.xml` da primeira release com contagem). A versão instalada também aparece em `VERSAO.txt` e na linha `API pronta: versao=…` do log.
2. Crie um usuário MySQL exclusivo. Conceda apenas `SELECT` em `produtos`, `produtos_similares`, `usuarios` e `senha`, além de `UPDATE (PRECO_UNITARIO)` em `produtos`. Revise os comandos com o administrador; o app não os executa.
   - **Auditoria (obrigatório antes de atualizar a API):** o DBA executa uma única vez `docs/sql/logs_alteracoes.sql` no banco do legado e concede ao usuário do app `GRANT SELECT, INSERT ON <banco>.logs_alteracoes` (nunca `UPDATE` nem `DELETE`). Sem a tabela e a permissão, as alterações de preço e as entradas no estoque retornam `503`, pois o log é gravado na mesma transação. A permissão de `UPDATE` em `produtos` para a entrada no estoque (`ESTOQUE_ATUAL`, `PRECO_CUSTO`, `DATA_ATUALIZACAO`, `DATA_VENCIMENTO`) segue a seção 15 da especificação.
   - Ao publicar esta versão, atualize API e APK juntos: os endpoints de preço e de entrada no estoque agora exigem `usuario` no corpo, e um APK antigo receberia `400`.
3. Em cada máquina servidora, copie a pasta `PrecificacaoAPI` para `C:\PrecificacaoAPI` (IP fixo recomendado) e dê dois cliques em `1 - Instalar` (pede permissão de administrador). O instalador:
   - localiza o Java 17+ ou o baixa (winget; se indisponível, MSI do Temurin 21 pela API da Adoptium);
   - cria o `.env` a partir de `env.example` e abre o Bloco de Notas para preencher as variáveis `DB_*`;
   - cria a regra de Firewall da porta (`SERVER_PORT`, padrão `8080`) restrita à sub-rede local;
   - registra a tarefa agendada `PrecificacaoAPI` (gatilho na inicialização do Windows com atraso de 30 s, conta `SYSTEM`, sem janela, reinício automático em falha) e a inicia.
4. Valide com `5 - Ver Status` ou `/actuator/health`. Operação: `2 - Iniciar`, `3 - Parar`, `4 - Reiniciar`, `6 - Desinstalar` (mantém `.env` e logs). Para atualizar a versão: `3 - Parar`, substitua o JAR (mesmo nome), confira no `.env` as linhas `LICENCA_SERVIDOR_URL=https://licencas.sisbac.workers.dev` e `LICENCA_ARQUIVO=C:/ProgramData/PrecificacaoAPI/licenca.dat` (acrescente se faltarem, sem mexer nas demais) e `2 - Iniciar`. O token da licença fica sempre fora da pasta da API; se o caminho mudou e o app mostrar "não ativada", um administrador ativa de novo com o mesmo CNPJ e o prazo é mantido.
5. Instale JDK 21+ e Android SDK 35, gere o build e execute `npx cap sync android`; o APK não recebe IP durante o build.
6. Abra o projeto Android, gere um APK assinado, instale nos aparelhos e conceda câmera.
7. Na primeira abertura, informe o IPv4 do servidor, teste a conexão e salve. Depois valide login para usuários dos perfis 1, 2 e 3, consulta principal, similar, 404, atualização, tela de Sucesso e reflexo no PDV. Confira também que uma alteração de preço e uma entrada no estoque geraram linhas em `logs_alteracoes` e que **Menu › Logs de alterações** só abre para o perfil 3 (com a senha do caixa) e que **Menu › Meu histórico** mostra a cada usuário somente as próprias alterações.

## Licença e período de teste

1. **Uma única vez (desenvolvedor):** publique o servidor de licenças seguindo `servidor-licencas/README.md` (Cloudflare Workers + D1 + Access, no plano gratuito) e anote o endereço `https://licencas.<conta>.workers.dev`.
2. **Em cada mercado:** preencha `LICENCA_SERVIDOR_URL` no `.env` com esse endereço. O computador da API precisa de **saída HTTPS (porta 443) para a internet**; nenhuma porta de entrada é aberta. O token fica em `C:\ProgramData\PrecificacaoAPI\licenca.dat`, fora da pasta da API e fora do banco legado; ao lado dele, o `uso.dat` guarda a contagem de logins por dia enviada ao painel (só números).
3. Depois de instalar, abra o app: sem licença, ele mostra a tela **Licença**. Um administrador informa o CNPJ do mercado, um e-mail de contato e as próprias credenciais e toca em **Ativar teste**. O teste de 30 dias começa nesse momento, contado pelo relógio do servidor de licenças.
4. Acompanhe o mercado no painel (`/painel`). Para contratar, estender, bloquear ou trocar de computador, use as ações do painel; a mudança chega ao mercado no próximo login, em até 6 horas, ou na hora, pelo botão **Verificar agora** (Menu › Licença).
5. **Troca de computador:** no painel, use **Liberar troca de máquina** e ative de novo no computador novo com o mesmo CNPJ; o prazo é mantido.

Sem internet, a API continua funcionando por até 7 dias desde a última confirmação. Depois disso, o app mostra "A licença precisa ser confirmada pela internet". Se o relógio do Windows for atrasado, o app mostra "A data e a hora do servidor estão incorretas".

O MySQL não deve ser exposto à rede dos celulares. Mantenha `ddl-auto: none`, faça backup do legado e monitore o arquivo definido por `LOG_FILE`.

**Logs da API.** O arquivo (`logs\app-precificacao.log`, em UTF-8) é rotacionado todo dia e ao passar de 10 MB, em `.gz`, e guarda no máximo 60 dias e 300 MB; nada é enviado para a internet. Ele não traz senha, nome de usuário nem SQL com valores: as falhas de banco aparecem com rota, `SQLState` e código de erro do MySQL. Cada linha de uma requisição leva um `requestId` entre colchetes, também devolvido no cabeçalho `X-Request-Id`; peça esse valor (ou o horário) ao usuário para achar o erro. Para ler um `.gz`: 7-Zip (*Extrair aqui*) ou, no Git Bash, `zcat arquivo.gz | less`. A pasta `backend/logs/` não é versionada.

**Como ler uma linha.** Exemplo:

```
2026-12-12T19:13:25.474-03:00  WARN 5480 --- [app-precificacao-api] [http-nio-8080-exec-2] [7a7a8874] ...AcessoLogFilter : Requisição PATCH /api/produtos/950 -> 403 em 11 ms erro=LICENCA_INVALIDA usuario=77
```

Data e hora, nível (`ERROR` e `WARN` primeiro), PID, thread, **`[requestId]`** (`[-]` fora de requisição), quem escreveu e a mensagem. Toda chamada da API gera uma linha `Requisição MÉTODO /rota -> status em N ms`, com `erro=` (o `code` que o app recebeu) e `usuario=` (o `codigo` em `usuarios`, nunca o nome). Para investigar, procure o `requestId` ou o horário: todas as linhas da mesma chamada o repetem.

| O que aparece | Nível | O que significa |
|---|---|---|
| `API pronta: versao=… porta=…` | INFO | A API iniciou. Várias no mesmo dia = reinícios; confira o que veio antes. |
| `Banco legado configurado em host:porta/base` | INFO | Para onde a API aponta (sem usuário nem senha). Confira com o `.env`. |
| `Banco legado: INACESSÍVEL na partida` | WARN | Sem conexão com o MySQL: rede, IP do `.env` ou computador do banco desligado. |
| `Banco legado indisponível` / `Falha de acesso ao banco legado … sqlState=… codigoErro=…` | WARN | `08S01` = sem conexão; `28000`/`1045` = usuário ou senha do `.env`; `1049` = base inexistente; `1205`/`40001` = produto bloqueado por outro sistema; `pool=[… waiting=N]` = conexões esgotadas. |
| `Licença NÃO está ativa: situacao=…` | WARN | A API responde `403 LICENCA_INVALIDA` até ativar/renovar a licença. |
| `Requisição … -> 401` / `-> 403` | WARN | Credenciais, perfil ou licença recusados (veja `erro=`). |
| `Requisição … [LENTA]` | WARN | Chamada com 2 s ou mais: rede, banco ou bloqueio. |
| `Requisição … -> 5xx` seguida de `Erro inesperado ao processar …` | WARN / ERROR | **Bug.** Envie o arquivo do dia e o `requestId`. |
| `Preço não atualizado` / `Entrada no estoque não aplicada … nenhuma linha afetada` | WARN | O produto sumiu ou o limite de estoque foi atingido no meio da operação. |
| `API encerrando` | INFO | O processo recebeu um pedido de desligamento normal (Ctrl+C). **Não aparece** quando o processo é finalizado à força, o que acontece no `3 - Parar` e no `4 - Reiniciar` do pacote (testado) e na queda de energia. Por isso uma `API pronta` sem `API encerrando` antes dela é o esperado após uma parada ou reinício pelo pacote, e não indica falha. |
| `A execução anterior (PID …, iniciada em …) terminou sem registrar encerramento` | INFO | Logo depois de um `API pronta`: a API anterior foi finalizada à força (`3 - Parar`/`4 - Reiniciar`), por queda de energia ou por falha do processo. Informativo: o horário de início ajuda a medir quanto tempo ela ficou no ar. Se isso aparecer sem ninguém ter parado ou reiniciado a API, investigue (queda de energia, antivírus, Windows reiniciando). |
| `O PID … da execução anterior … ainda existe` | WARN | O processo da execução anterior continua vivo: pode haver **duas instâncias** da API. Use `3 - Parar` e confira com `5 - Ver Status`. |

O arquivo `logs\api-em-execucao.marker` (ao lado do log) é o que permite esse aviso: é gravado quando a API fica pronta e apagado no desligamento normal. Pode ser apagado sem risco; só se perde o aviso da partida seguinte.

## Aparelhos Android antigos (tela branca ao abrir)

O app roda no Android System WebView do aparelho. Em aparelhos como o Samsung J7 (Android 10) o WebView pode estar desatualizado e não executar o JavaScript, deixando só o ícone e depois tela branca. O build mira Chrome 80+ (`mobile/.browserslistrc`) e carrega `mobile/src/polyfills-legacy.ts`. Ionic 8 recomenda WebView 89+; se ainda falhar, atualize **Android System WebView** e **Google Chrome** na Play Store. Para diagnosticar: `chrome://inspect` com o aparelho em depuração USB.

### Leitor de código de barras em APK instalado manualmente

O leitor usa o módulo *Google Code Scanner* do Google Play Services. Quando o app é instalado pela Play Store, o módulo vem junto; em APK instalado direto ele não existe. No primeiro uso o app baixa o módulo automaticamente (precisa de internet no celular e Play Store/Play Services funcionando). Se o download falhar, o app orienta a verificar a internet e a Play Store ou digitar o código manualmente.
