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

1. Execute `Gerar Pacote.bat` (compila o JAR sem rodar os testes e monta `dist\PrecificacaoAPI`).
2. Copie `dist\PrecificacaoAPI` para `C:\PrecificacaoAPI` em cada máquina (pendrive ou rede).
3. Em cada máquina, dê dois cliques em `1 - Instalar`. O restante (Java, `.env`, Firewall, inicialização automática) está descrito no `LEIA-ME.txt` do pacote e em `docs/implantacao.md`.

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
