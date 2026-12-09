# Implantação local

1. No computador de desenvolvimento, execute `deploy\windows\Gerar Pacote.bat`. Ele roda `mvnw package` (sem testes) e monta `dist\PrecificacaoAPI` com `app-precificacao-api.jar`, `env.example` e os scripts de `deploy/windows/pacote/`. O pacote não contém credenciais.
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

## Aparelhos Android antigos (tela branca ao abrir)

O app roda no Android System WebView do aparelho. Em aparelhos como o Samsung J7 (Android 10) o WebView pode estar desatualizado e não executar o JavaScript, deixando só o ícone e depois tela branca. O build mira Chrome 80+ (`mobile/.browserslistrc`) e carrega `mobile/src/polyfills-legacy.ts`. Ionic 8 recomenda WebView 89+; se ainda falhar, atualize **Android System WebView** e **Google Chrome** na Play Store. Para diagnosticar: `chrome://inspect` com o aparelho em depuração USB.

### Leitor de código de barras em APK instalado manualmente

O leitor usa o módulo *Google Code Scanner* do Google Play Services. Quando o app é instalado pela Play Store, o módulo vem junto; em APK instalado direto ele não existe. No primeiro uso o app baixa o módulo automaticamente (precisa de internet no celular e Play Store/Play Services funcionando). Se o download falhar, o app orienta a verificar a internet e a Play Store ou digitar o código manualmente.
