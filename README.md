# SisBac — App Satélite de Precificação

Aplicação interna com login, Home operacional, leitura de código de barras, consulta de produtos e alteração exclusiva do preço de venda no MySQL legado. O celular comunica-se com uma API Spring Boot pela rede Wi-Fi local; o aplicativo nunca acessa o banco diretamente.

## Estrutura

- `backend/`: API Java/Spring Boot em arquitetura hexagonal moderada.
- `mobile/`: Ionic + Angular standalone + Capacitor para Android.
- `servidor-licencas/`: servidor de licenças e painel online (Cloudflare Workers + D1 + Access). Controla o teste grátis de 30 dias e as licenças de cada mercado (seção 18 da especificação; veja `servidor-licencas/README.md`).
- `docs/`: arquitetura, contratos, implantação, requisitos e testes.
No backend, o código é dividido entre `adapter`, `config`, `core` e `port`. As portas possuem os sufixos `InputPort` e `OutputPort`, regras de negócio ficam em Use Cases e Services, e cada controller possui sua própria interface Swagger.

## Requisitos

- JDK 17 ou superior para o backend; JDK 21 ou superior para o build Android do Capacitor 8.
- Maven 3.9+.
- Node.js 22+ e npm 10+.
- Android Studio/JDK compatível para gerar o APK.
- Acesso de rede ao MySQL 5.5 somente a partir do servidor da API.

## Configuração

Copie `env.example` para `.env` e substitua os exemplos. O backend carrega automaticamente o `.env` da raiz. `DB_URL` é opcional e, quando omitida, é montada com `DB_HOST`, `DB_PORT` e `DB_DATABASE`.

O aplicativo móvel não recebe uma URL de API durante o build. Na primeira abertura, o operador informa o IPv4 do servidor, testa a comunicação com o banco legado por meio da API e salva a configuração no aparelho. A porta da API é `8080`.

O login consulta somente a tabela legada `usuarios`, usando os campos `codigo`, `nome`, `senha` e `perfil`. A senha é comparada em texto puro, conforme o requisito atual, e nunca é colocada no código do aplicativo. Os perfis 1 (usuário), 2 (gerencial) e 3 (administrador) possuem o mesmo acesso às funções de consulta e de estoque; somente o perfil 3 vê, na tela inicial (no lugar do antigo card "Configurações", que continua acessível pelo menu Menu), o card **Usuários**: uma tabela com todos os usuários e perfis e um formulário único para cadastrar (grava `nome`, `senha` e `perfil`) e editar (somente `senha` e `perfil`). Lê `perfil_acesso` e nunca lê nem devolve `senha` na listagem. A API revalida o administrador a cada listagem, cadastro e edição (veja `docs/api.md`). Como a API local usa HTTP, esse login é apropriado somente para a rede interna confiável; para acesso externo, utilize HTTPS e autenticação com sessão/token.

## Executar e validar

No Windows, a pasta `setup/` possui executáveis para iniciar backend e frontend, gerar o APK e executar as suítes de testes. Os arquivos devem permanecer nessa pasta para localizarem automaticamente os módulos do projeto. Consulte `setup/README.md` para os pré-requisitos e comandos executados.

```powershell
cd backend
mvn clean verify
mvn spring-boot:run
```

Swagger: desativado (a API fica na rede local do mercado); o contrato está em `docs/api.md`.  
Health check: `http://localhost:8080/actuator/health`

### Backend iniciando com o Windows (máquinas de produção)

Para instalar o backend em outros computadores, execute `deploy\windows\Gerar Pacote.bat`: ele compila o JAR e monta `dist\PrecificacaoAPI` (sem credenciais). Copie essa pasta para `C:\PrecificacaoAPI` em cada máquina e dê dois cliques em `1 - Instalar`. O instalador baixa o Java 21 se necessário, pede o preenchimento do `.env`, libera a porta no Firewall e registra uma tarefa agendada que sobe a API no boot e a reinicia se ela cair. Os arquivos `2 - Iniciar`, `3 - Parar`, `4 - Reiniciar`, `5 - Ver Status` e `6 - Desinstalar` são pensados para usuários leigos. Detalhes em `docs/implantacao.md` e `deploy/windows/pacote/LEIA-ME.txt`.

Na primeira abertura, configure e valide o servidor. Depois, faça login com o `nome` e a `senha` existentes na tabela `usuarios`. A Home mostra a conectividade e separa a consulta de estoque, a alteração de preço e a entrada no estoque. A consulta exibe código, descrição, preço unitário, NCM e estoque atual sem alterar dados. O menu Menu (último botão da barra inferior) permite reconfigurar o servidor após validar a senha do caixa. Na alteração de preço, digite apenas os números: o campo mantém duas casas decimais e desloca a vírgula automaticamente. Depois de salvar, a tela de Sucesso exibe produto, código, preço anterior e novo preço. Na entrada no estoque, escaneie o produto, informe a quantidade comprada, o novo preço de custo e, se quiser, a data de vencimento (em branco, o vencimento cadastrado não muda); a tela de Sucesso mostra estoque e custo anteriores e atuais.

```powershell
cd mobile
npm install
npm run lint
npm run test:ci
npm run build
npx cap sync android
```

## Executar em um celular Android físico

O computador e o celular precisam estar conectados à mesma rede Wi-Fi. O emulador pode funcionar mesmo quando o Firewall do Windows está bloqueando o acesso do celular físico.

### 1. Descobrir o IP do computador

No PowerShell:

```powershell
ipconfig
```

Localize o endereço IPv4 da interface Wi-Fi, por exemplo `192.168.18.200`. Não utilize `localhost` no APK.

### 2. Configurar o `.env`

Na raiz do projeto:

```powershell
Copy-Item env.example .env
notepad .env
```

Configure pelo menos:

```dotenv
SERVER_PORT=8080
SERVER_ADDRESS=0.0.0.0
CORS_ALLOWED_ORIGINS=http://localhost:4200,http://localhost:8100,http://localhost,capacitor://localhost
```

Substitua `192.168.18.200` pelo IPv4 real do computador e preencha também as variáveis `DB_*`.

### 3. Iniciar e testar o backend

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

No navegador do computador, confirme:

```text
http://localhost:8080/actuator/health
```

A resposta esperada é `{"status":"UP"}`.

### 4. Liberar a API no Firewall do Windows

Abra o PowerShell como **Administrador** e crie uma regra limitada à rede local:

```powershell
New-NetFirewallRule `
  -DisplayName "App Precificacao API (TCP 8080)" `
  -Description "Permite acesso à API somente pela rede local." `
  -Direction Inbound `
  -Action Allow `
  -Protocol TCP `
  -LocalPort 8080 `
  -RemoteAddress LocalSubnet `
  -Profile Public,Private
```

O Windows pode ter regras explícitas de bloqueio para o Java. Elas têm prioridade sobre a regra de liberação da porta. Para desativar **somente** os bloqueios do JDK que executa este backend:

```powershell
Get-NetFirewallRule `
  -Enabled True `
  -Direction Inbound `
  -Action Block |
ForEach-Object {
  $rule = $_
  $app = Get-NetFirewallApplicationFilter -AssociatedNetFirewallRule $rule

  if ($app.Program -ieq "C:\Program Files\Java\jdk-17\bin\java.exe") {
    $rule | Disable-NetFirewallRule
  }
}
```

Esse comando não altera as regras dos runtimes Java internos do VS Code.

### 5. Testar pelo próprio celular

Antes de instalar ou abrir o aplicativo, acesse no Chrome do Android:

```text
http://IP-DO-COMPUTADOR:8080/actuator/health
```

Somente prossiga quando o celular receber `{"status":"UP"}`. Se houver timeout, o problema ainda está na rede ou no Firewall; reinstalar o APK não resolverá.

### 6. Gerar e sincronizar o Android

```powershell
cd mobile
npm install
npm run build
npx cap sync android
npx cap open android
```

No Android Studio:

1. use JDK 21 ou superior como Gradle JDK;
2. selecione o celular físico, e não o emulador;
3. aceite a autorização de depuração USB no aparelho;
4. clique em **Run 'app'**.

O APK debug também pode ser encontrado em:

```text
mobile/android/app/build/outputs/apk/debug/app-debug.apk
```

Conceda a permissão permanente de câmera em **Configurações → Apps → SisBac → Permissões → Câmera → Permitir durante o uso**.

### 7. Diagnóstico rápido de “Servidor indisponível”

Verifique nesta ordem:

1. o backend continua aberto e sem erro;
2. `/actuator/health` retorna `UP` no computador;
3. o mesmo endereço abre no navegador do celular;
4. o IP salvo na tela de configuração corresponde ao IP atual do computador;
5. computador e celular estão na mesma rede;
6. a porta 8080 e o executável do JDK não estão bloqueados no Firewall.

## Limites e segurança do legado

Não há endpoints para criar, substituir ou excluir produtos ou usuários. A alteração de preço usa uma query explícita que modifica apenas `PRECO_UNITARIO` pelo `ID`, e a entrada no estoque usa um único `UPDATE` explícito pelo `ID` que soma `ESTOQUE_ATUAL` no banco e grava `PRECO_CUSTO`, `DATA_ATUALIZACAO` e, só quando informada, `DATA_VENCIMENTO`; os acessos a `usuarios` e `senha` são somente leitura. Hibernate está com `ddl-auto: none`; não há migrations. Senha, SQL interno e stack traces não são enviados ao aplicativo.

Consulte [arquitetura](docs/arquitetura.md), [API](docs/api.md), [implantação](docs/implantacao.md) e [testes](docs/testes.md).
