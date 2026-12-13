# Implantação do backend no Windows

Este guia é para quem **gera** o pacote (desenvolvedor). Quem **instala** nas máquinas usa o `LEIA-ME.txt` que já vai dentro do pacote.

## O que roda onde

| Arquivo | Onde executar | Quem executa |
| --- | --- | --- |
| `Gerar Pacote.bat` | Somente no computador de desenvolvimento, na raiz do repositório | Desenvolvedor, a cada versão nova |
| `pacote/` (conteúdo) | Não é executado aqui: é o modelo copiado para `dist\PrecificacaoAPI` | — |
| `dist\PrecificacaoAPI\` (pasta gerada) | Copiada para `C:\PrecificacaoAPI` em cada máquina servidora | Operador, com `1 - Instalar` |

`servico.ps1` nunca é executado diretamente: os arquivos `.bat` do pacote o chamam.

## Passo a passo

**No PC de desenvolvimento** (sempre, em instalação e em atualização):

1. Execute `<repositório>\deploy\windows\Gerar Pacote.bat` (compila o JAR sem rodar os testes).
2. O resultado é a pasta `<repositório>\dist\PrecificacaoAPI`. Leve o **conteúdo** dela ao PC do cliente (pendrive ou rede).
3. **Antes de gerar uma versão nova, incremente `<version>` em `backend\pom.xml`** (ex.: 1.1.0 → 1.1.1). A versão vai no nome do JAR, no arquivo `VERSAO.txt` do pacote, no log `API pronta: versao=…` e na coluna *Versão* do painel de licenças — é assim que se sabe se um mercado ainda roda um JAR antigo. Nunca reutilize um número já entregue.

Para conferir a versão instalada no PC do cliente: `C:\PrecificacaoAPI\VERSAO.txt`, a linha `API pronta: versao=…` em `logs\app-precificacao.log` ou o painel (a versão aparece depois do primeiro contato com o servidor de licenças).

**No PC do cliente (servidor)** — todos os `.bat` ficam em `C:\PrecificacaoAPI\`:

| | Primeira instalação | Atualização de versão |
| --- | --- | --- |
| 1 | Copie o conteúdo do pacote para `C:\PrecificacaoAPI` | Dois cliques em `C:\PrecificacaoAPI\3 - Parar.bat` |
| 2 | Dois cliques em `C:\PrecificacaoAPI\1 - Instalar.bat` e preencha o `.env` | Copie o conteúdo do pacote para `C:\PrecificacaoAPI` e **substitua** os arquivos (não apague a pasta: o `.env` e `logs\` ficam) |
| 3 | Aguarde "API funcionando" | Compare `C:\PrecificacaoAPI\env.example` com `C:\PrecificacaoAPI\.env` e acrescente variáveis novas, se houver |
| 4 | — | Dois cliques em `C:\PrecificacaoAPI\2 - Iniciar.bat` e aguarde "API funcionando" |

Na atualização **não** se roda `1 - Instalar` (a tarefa agendada e o Firewall continuam valendo). Detalhes da instalação (Java, Firewall, inicialização automática): `LEIA-ME.txt` do pacote e `docs/implantacao.md`.

O pacote não contém credenciais: o `.env` é criado em cada máquina a partir do `env.example`. A pasta `dist/` está no `.gitignore`.

## Estrutura

```text
deploy/windows/
├── README.md             este guia (não vai no pacote)
├── Gerar Pacote.bat      gera dist\PrecificacaoAPI
└── pacote/               tudo que vai para as máquinas (exceto JAR e env.example, adicionados no build)
    ├── 1 - Instalar.bat ... 6 - Desinstalar.bat
    ├── servico.ps1
    └── LEIA-ME.txt       guia do operador leigo
```
