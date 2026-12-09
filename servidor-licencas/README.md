# Servidor de licenças

Controla o teste grátis de 30 dias e as licenças de cada mercado (seção 18 da especificação). Roda na
Cloudflare, no plano gratuito, sem depender do computador do desenvolvedor:

- **Workers**: API (`POST /trial`, `POST /renovar`) e painel (`/painel`);
- **D1**: banco próprio com as instalações e os eventos (não tem relação com o banco legado);
- **Access**: login do painel (código por e-mail ou conta Google), liberado só para o seu e-mail.

O backend de cada mercado chama este servidor por HTTPS de saída a cada 6 horas e em cada login. O servidor nunca acessa a
rede dos mercados.

## Publicar pela primeira vez

Pré-requisitos: Node.js 22+ e uma conta gratuita na Cloudflare.

```powershell
cd servidor-licencas
npm install
npx wrangler login
```

### 1. Chaves de assinatura

O par de chaves Ed25519 já foi gerado. A chave privada está em
`%USERPROFILE%\.precificacao-licencas\chave-privada-ed25519.txt`, e a pública já está em
`BeanConfiguration.CHAVE_PUBLICA_LICENCA`, no backend. **Guarde uma cópia da chave privada fora do computador
(pendrive).** Se ela se perder, será preciso gerar outra, trocar a chave pública no backend e reativar todos os
mercados.

Para gerar um par novo: `node scripts/gerar-chaves.mjs`. O script nunca sobrescreve uma chave existente.

### 2. Banco D1

```powershell
npx wrangler d1 create licencas
```

Copie o `database_id` exibido para `wrangler.jsonc`. Depois aplique as tabelas:

```powershell
npm run migrar:remoto
```

### 3. Chave privada como secret

```powershell
Get-Content "$env:USERPROFILE\.precificacao-licencas\chave-privada-ed25519.txt" | npx wrangler secret put LICENCA_CHAVE_PRIVADA
```

### 4. Publicar

```powershell
npm run deploy
```

O Wrangler mostra o endereço, no formato `https://licencas.<seu-subdominio>.workers.dev`. Coloque esse endereço em
`LICENCA_SERVIDOR_URL` no `env.example` da raiz do projeto. Assim, os próximos pacotes (`Gerar Pacote.bat`) já saem
configurados.

### 5. Proteger o painel com o Cloudflare Access

Enquanto este passo não for feito, `/painel` responde `503` (fica fechado).

1. No painel da Cloudflare, abra **Zero Trust**. Na primeira vez, escolha o nome do time e o plano **Free**.
   A Cloudflare pode pedir um meio de pagamento mesmo no plano gratuito (US$ 0).
2. Em **Access › Applications › Add an application › Self-hosted**:
   - Domínio: `licencas.<seu-subdominio>.workers.dev`, caminho `painel`;
   - Política: **Allow**, *Include › Emails*: o seu e-mail;
   - Login: *One-time PIN* (código por e-mail) e, se quiser, Google.
3. Copie o **Application Audience (AUD) Tag** da aplicação e o domínio do time (*Settings › Custom Pages*, no
   formato `<time>.cloudflareaccess.com`).
4. Preencha `ACCESS_AUD` e `ACCESS_TEAM_DOMAIN` em `wrangler.jsonc` e rode `npm run deploy` de novo.

Abra `https://licencas.<seu-subdominio>.workers.dev/painel`, faça o login e confira a lista de mercados.

## Uso do painel

- A busca aceita nome, CNPJ (com ou sem máscara) ou e-mail, com filtro de situação; ela vale para a tabela e para os
  gráficos.
- Os gráficos mostram os **logins** por dia, semana ou mês, no total e por mercado. Quem informa é o app de cada
  mercado, na confirmação da licença (atraso de até 6 h). Mercados com uma versão anterior à contagem aparecem como
  "sem dados". O histórico começa na publicação desta versão.
- **Exclusão**: "Excluir ou agendar desativação" abre uma página de confirmação. Sem data, o mercado sai da lista e é
  bloqueado na próxima confirmação; com data, usa até o fim do dia escolhido. Nada é apagado: no filtro "Excluídos",
  "Restaurar mercado" desfaz; um agendamento pode ser cancelado. O CNPJ não ganha um novo teste grátis.
- A lista mostra situação, prazo, último contato e versão de cada mercado. O último contato fica em vermelho
  quando passa de 24 horas.
- Na página de cada mercado: renomear, estender o prazo, marcar como paga (com data ou sem término), bloquear e
  desbloquear.
- **Teste grátis**: "Definir teste até" coloca o mercado em teste até o fim do dia escolhido (também converte uma
  licença paga de volta em teste); "Reiniciar teste" dá um novo período de 30 dias a partir de agora.
- **Máquina**: "Liberar troca de máquina" abre uma página de confirmação com as consequências (o computador atual é
  desvinculado e bloqueia ao fim da última confirmação, em até 7 dias; a próxima ativação com o CNPJ fica com a
  licença). Enquanto nenhum computador novo for vinculado, "Reverter liberação" devolve a licença ao computador
  anterior. Não é possível liberar duas vezes seguidas.
- As mudanças chegam ao mercado no próximo login de qualquer usuário, na próxima confirmação (até 6 h) ou na hora,
  pelo botão "Verificar agora" do app.
- Toda ação fica no histórico do mercado, com data e autor. O histórico mostra 20 eventos por página e pode ser
  filtrado por período (datas no horário de Brasília).

### Visual do painel

O painel usa a identidade do SisBac: a logo no cabeçalho e as cores, raios e sombras do app
(`mobile/src/theme/variables.scss`). As animações seguem a escala de movimento do transitions.dev (entrada em
cascata das seções, aviso de resultado com entrada suave e tremida nos erros, seta dos links ao passar o mouse) e
respeitam o "reduzir movimento" do sistema. A página não tem JavaScript: a CSP continua sem `script-src`, e a única
liberação nova é `img-src 'self'`, para a logo.

A logo é servida pelo próprio Worker em `/painel/marca/simbolo.png` e `/painel/marca/nome.png` (atrás do Access,
como o resto do painel), a partir de `src/marca.ts`. Esse arquivo é gerado a partir dos originais do app
(`mobile/src/assets`), recortados e reduzidos. Se a logo mudar, gere de novo no Windows:

```powershell
powershell -ExecutionPolicy Bypass -File scripts/gerar-marca.ps1
```

## Atualizar o servidor publicado

Depois de mudar o código, rode os testes, aplique as migrations novas (se houver) e publique:

```powershell
cd servidor-licencas
npm test
npm run typecheck
npm run migrar:remoto   # aplica só as migrations ainda não aplicadas no D1 da Cloudflare
npm run deploy
```

Aplique as migrations **antes** do deploy: o código novo pode depender das colunas novas.

## Desenvolvimento

```powershell
npm test            # Vitest dentro do runtime do Workers, com D1 local
npm run typecheck
npm run migrar:local
npm run dev         # para o painel local, defina ACCESS_* em .dev.vars
```

Os testes usam uma chave privada **exclusiva de teste** (em `vitest.config.ts`). O mesmo token fixo é conferido
pelo backend Java (`LicencaServiceContratoTest`). Se o formato do token mudar, atualize os dois lados.

### Dependências (somente de desenvolvimento)

- `wrangler`: publicar e rodar localmente.
- `vitest` e `@cloudflare/vitest-plugin`: testes dentro do runtime real do Workers, com D1 local.
- `typescript` e `@cloudflare/workers-types`: tipos.

O Worker publicado não tem dependências de runtime.

## Backup

```powershell
npx wrangler d1 export licencas --remote --output backup-licencas.sql
```
