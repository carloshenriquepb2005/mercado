import {
  graficoRanking, graficoTempo, intervalos, lerPeriodo, logins, PERIODOS, somarPorIntervalo, type Periodo
} from './graficos';
import { NOME_PNG, SIMBOLO_PNG } from './marca';
import { Repositorio } from './repositorio';
import {
  correspondeBusca, dataExclusao, DIA, DIAS_ALUGUEL, DIAS_TESTE, diaBrasilia, ErroNegocio, estenderAte,
  EVENTOS_POR_PAGINA, excluida, filtroHistorico, filtroSituacao, fimDoDia, formatarCnpj, liberarMaquina,
  reiniciarTeste, resumir, reverterLiberacao, SITUACOES_FILTRO, terminoTeste, type FiltroHistorico,
  type FiltroSituacao, type Resumo, versaoSemContagemLogins
} from './regras';
import type { Env, Evento, Instalacao } from './tipos';

const DATA_HORA = new Intl.DateTimeFormat('pt-BR', {
  timeZone: 'America/Sao_Paulo', dateStyle: 'short', timeStyle: 'short'
});
const DATA = new Intl.DateTimeFormat('pt-BR', { timeZone: 'America/Sao_Paulo', dateStyle: 'short' });

const ROTULOS_EVENTO: Readonly<Record<string, string>> = {
  TESTE_INICIADO: 'Teste iniciado',
  LICENCA_RESTAURADA: 'Licença restaurada (reativação na mesma máquina)',
  MAQUINA_VINCULADA: 'Nova máquina vinculada',
  TESTE_JA_UTILIZADO: 'Novo teste recusado: CNPJ já utilizou o teste',
  MAQUINA_JA_UTILIZADA: 'Novo teste recusado: máquina já utilizada por outro CNPJ',
  NOME_ALTERADO: 'Nome do mercado alterado',
  TESTE_ESTENDIDO: 'Prazo estendido',
  LICENCA_PAGA: 'Convertida em licença paga',
  BLOQUEADA: 'Licença bloqueada',
  DESBLOQUEADA: 'Licença desbloqueada',
  MAQUINA_LIBERADA: 'Troca de máquina liberada',
  LIBERACAO_REVERTIDA: 'Liberação da troca de máquina revertida',
  TESTE_DEFINIDO: 'Teste grátis definido',
  TESTE_REINICIADO: 'Teste grátis reiniciado',
  EXCLUIDA: 'Mercado excluído',
  EXCLUSAO_AGENDADA: 'Desativação agendada',
  CADASTRO_RESTAURADO: 'Mercado restaurado',
  EXCLUSAO_CANCELADA: 'Desativação agendada cancelada'
};

export function escapar(valor: unknown): string {
  return String(valor ?? '').replace(/[&<>"']/g, (caractere) => `&#${caractere.charCodeAt(0)};`);
}

function dataHora(segundos: number | null): string {
  return segundos === null ? '—' : DATA_HORA.format(segundos * 1000);
}

function relativo(segundos: number | null, agora: number): string {
  if (segundos === null) return 'nunca';
  const diferenca = Math.max(0, agora - segundos);
  if (diferenca < 3600) return `há ${Math.max(1, Math.floor(diferenca / 60))} min`;
  if (diferenca < 86_400) return `há ${Math.floor(diferenca / 3600)} h`;
  const dias = Math.floor(diferenca / 86_400);
  return `há ${dias} ${dias === 1 ? 'dia' : 'dias'}`;
}

function prazo(resumo: Resumo, instalacao: Instalacao): string {
  if (instalacao.expira_em === null) return 'Sem término';
  if (resumo.diasRestantes === 0) return `Venceu em ${DATA.format(instalacao.expira_em * 1000)}`;
  return `${resumo.diasRestantes} ${resumo.diasRestantes === 1 ? 'dia' : 'dias'} · até ${DATA.format(instalacao.expira_em * 1000)}`;
}

/*
 * Visual do painel: tokens da marca SisBac (os mesmos de mobile/src/theme/variables.scss) e a escala de
 * movimento da skill transitions.dev. A CSP não permite scripts, então todas as transições são CSS puro:
 * as que a skill dispara por classe (texts reveal, toast, error shake) foram adaptadas para @keyframes
 * que tocam uma vez ao carregar a página, com os mesmos tokens de duração, distância, desfoque e easing.
 */
const ESTILO = `
:root{color-scheme:light;
--marca:#0080fc;--marca-escura:#0050d0;--marca-tinta:#0b1b4d;--marca-suave:#e8f3ff;--marca-mais-suave:#f3f8ff;
--marca-gradiente:linear-gradient(100deg,#0a8bff,#0058da);
--marca-gradiente-vivo:linear-gradient(135deg,#2eb8ff -20%,#0080fc 38%,#0050d0 100%);
--fundo:#f4f7fb;--cartao:#fff;--superficie-baixa:#eef3fa;--superficie-alta:#e2ebf8;--texto:#0f1b3d;--suave:#4a5876;
--contorno:#7a879e;--borda:#dbe4f0;--linha:rgb(15 27 61/8%);
--ok:#075d4b;--ok-fundo:#e9f8f3;--ok-borda:#9ddcc9;--ok-ponto:#11826b;
--alerta:#6b4d00;--alerta-fundo:#fff6dc;--alerta-borda:#f3dc98;--alerta-ponto:#d99a00;
--erro:#861d1d;--erro-fundo:#fdecec;--erro-borda:#f4c1c1;--erro-ponto:#c42b2b;
--raio-xs:8px;--raio-sm:10px;--raio-md:14px;--raio-lg:20px;--raio-pilula:999px;
--sombra-xs:0 1px 2px rgb(15 27 61/6%);--sombra-sm:0 1px 2px rgb(15 27 61/5%),0 4px 14px rgb(15 27 61/6%);
--sombra-md:0 2px 4px rgb(15 27 61/4%),0 12px 30px rgb(15 27 61/8%);
--sombra-marca-sm:0 6px 14px rgb(0 104 230/22%);--sombra-marca:0 10px 24px rgb(0 104 230/28%);
--anel-foco:0 0 0 4px rgb(0 128 252/16%);
--duration-stagger:40ms;--duration-micro:80ms;--duration-quick:150ms;--duration-fast:250ms;
--ease-smooth-out:cubic-bezier(0.22,1,0.36,1);--ease-out:ease-out;
--stagger-dur:500ms;--stagger-distance:12px;--stagger-stagger:40ms;--stagger-blur:3px;
--stagger-ease:cubic-bezier(0.22,1,0.36,1);
--toast-open:350ms;--toast-distance:16px;--toast-blur:2px;--toast-scale:0.97;--toast-ease:cubic-bezier(0.22,1,0.36,1);
--shake-distance:6px;--shake-overshoot:4px;--shake-dur-a:80ms;--shake-dur-b:60ms;
--shake-ease:cubic-bezier(0.22,1,0.36,1);
--learn-shift:2px;--learn-spread:8deg;--learn-in:350ms;--learn-out:350ms;--learn-ease:cubic-bezier(0.22,1,0.36,1)}
*{box-sizing:border-box}
html{scroll-behavior:smooth;scroll-padding-top:84px}
body{margin:0;min-height:100vh;display:flex;flex-direction:column;color:var(--texto);
background:radial-gradient(1100px 380px at 50% -160px,var(--marca-suave),transparent 70%) no-repeat,var(--fundo);
font:15px/1.55 Inter,"Segoe UI Variable Text","Segoe UI",system-ui,-apple-system,Roboto,sans-serif;
-webkit-font-smoothing:antialiased}
a{color:var(--marca);text-decoration:none}a:hover{color:var(--marca-escura)}
:focus-visible{outline:2px solid var(--marca);outline-offset:2px}
svg.icone{width:18px;height:18px;flex:none;fill:none;stroke:currentColor;stroke-width:2;stroke-linecap:round;
stroke-linejoin:round}

.topo{position:sticky;top:0;z-index:10;background:rgb(255 255 255/86%);backdrop-filter:saturate(1.6) blur(12px);
-webkit-backdrop-filter:saturate(1.6) blur(12px);border-bottom:1px solid var(--linha)}
.topo::before{content:"";display:block;height:3px;background:var(--marca-gradiente-vivo)}
.topo-interno{max-width:1120px;margin:0 auto;padding:10px 24px;display:flex;align-items:center;gap:14px}
.marca{display:flex;align-items:center;gap:10px}
.marca-simbolo{height:34px;width:auto;display:block;transition:transform var(--duration-fast) var(--ease-smooth-out)}
.marca:hover .marca-simbolo{transform:rotate(-6deg) scale(1.04)}
.marca-nome{height:20px;width:auto;display:block}
.topo-divisor{width:1px;height:22px;background:var(--borda)}
.topo-rotulo{color:var(--suave);font-size:13px;font-weight:600;letter-spacing:.02em}
.topo-selo{margin-left:auto;display:inline-flex;align-items:center;gap:6px;padding:4px 10px;border-radius:var(--raio-pilula);
background:var(--marca-mais-suave);border:1px solid var(--marca-suave);color:var(--marca-escura);font-size:12px;font-weight:600}
.topo-selo svg.icone{width:14px;height:14px}

main{width:100%;max-width:1120px;margin:0 auto;padding:28px 24px 40px;flex:1}
h1{font-size:28px;line-height:1.2;letter-spacing:-.02em;margin:0 0 6px;color:var(--marca-tinta);
display:flex;flex-wrap:wrap;align-items:center;gap:10px 12px}
h2{font-size:16px;margin:0;color:var(--marca-tinta);display:flex;align-items:center;gap:8px}
h2 svg.icone{color:var(--marca)}
h3{font-size:13px;margin:0 0 10px;color:var(--suave);font-weight:600}
.sub{color:var(--suave);margin:0 0 24px;max-width:76ch}
.rodape{text-align:center;color:var(--contorno);font-size:12px;padding:20px 24px 28px}

.indicadores{display:grid;grid-template-columns:repeat(auto-fit,minmax(150px,1fr));gap:14px;margin-bottom:24px}
.indicador{background:var(--cartao);border:1px solid var(--borda);border-radius:var(--raio-md);padding:16px;
box-shadow:var(--sombra-xs);display:grid;grid-template-columns:1fr auto;grid-template-rows:auto 1fr;align-items:start;
gap:4px 12px}
.indicador-rotulo{color:var(--suave);font-size:13px;font-weight:500;grid-column:1}
.indicador-valor{font-size:30px;line-height:1.1;font-weight:650;letter-spacing:-.02em;color:var(--texto);grid-column:1;
align-self:end;margin-top:6px}
.indicador-icone{grid-column:2;grid-row:1/span 2;width:38px;height:38px;border-radius:var(--raio-sm);
display:grid;place-items:center;background:var(--marca-suave);color:var(--marca)}
.indicador.alerta .indicador-icone{background:var(--alerta-fundo);color:var(--alerta)}
.indicador.erro .indicador-icone{background:var(--erro-fundo);color:var(--erro-ponto)}
.indicador.alerta{border-color:var(--alerta-borda)}.indicador.erro{border-color:var(--erro-borda)}

.bloco{background:var(--cartao);border:1px solid var(--borda);border-radius:var(--raio-lg);padding:20px 22px;
margin-bottom:18px;box-shadow:var(--sombra-sm)}
.bloco-topo{display:flex;flex-wrap:wrap;align-items:center;justify-content:space-between;gap:12px;margin-bottom:16px}
.vazio-estado{text-align:center;padding:44px 22px}.vazio-estado img{height:56px;width:auto;opacity:.9;margin-bottom:12px}
.vazio-estado p{margin:0;color:var(--suave)}

.bloco-tabela{margin-bottom:18px}.bloco-tabela th,.bloco-tabela td{padding-left:13px;padding-right:13px}
.tabela{overflow-x:auto;background:var(--cartao);border:1px solid var(--borda);border-radius:var(--raio-lg);
box-shadow:var(--sombra-sm)}
table{width:100%;border-collapse:collapse}
th,td{padding:13px 16px;text-align:left;border-bottom:1px solid var(--linha);white-space:nowrap}
th{font-size:12px;font-weight:600;color:var(--suave);background:var(--marca-mais-suave);letter-spacing:.02em}
tbody tr{transition:background-color var(--duration-quick) var(--ease-out)}
tbody tr:hover{background:var(--marca-mais-suave)}tr:last-child td{border-bottom:0}
td.numero,.numero{font-variant-numeric:tabular-nums}td.suave{color:var(--suave)}
td a{font-weight:600;color:var(--marca-tinta)}tbody tr:hover td a{color:var(--marca)}

.selo{display:inline-flex;align-items:center;gap:6px;padding:3px 10px 3px 8px;border-radius:var(--raio-pilula);
font-size:12px;font-weight:650;letter-spacing:.01em;border:1px solid transparent;vertical-align:middle}
.selo::before{content:"";width:7px;height:7px;border-radius:50%;background:currentColor}
.selo.ok{background:var(--ok-fundo);color:var(--ok);border-color:var(--ok-borda)}.selo.ok::before{background:var(--ok-ponto)}
.selo.alerta{background:var(--alerta-fundo);color:var(--alerta);border-color:var(--alerta-borda)}
.selo.alerta::before{background:var(--alerta-ponto)}
.selo.erro{background:var(--erro-fundo);color:var(--erro);border-color:var(--erro-borda)}.selo.erro::before{background:var(--erro-ponto)}
h1 .selo{font-size:13px}
td .selo+.selo{display:flex;width:max-content;margin-top:4px}
.sem-contato{color:var(--erro-ponto);font-weight:650}
.sem-contato::after{content:"sem contato";margin-left:8px;padding:1px 7px;border-radius:var(--raio-pilula);
background:var(--erro-fundo);border:1px solid var(--erro-borda);color:var(--erro);font-size:11px;font-weight:650}

.dados{display:grid;grid-template-columns:repeat(auto-fit,minmax(200px,1fr));gap:10px;margin:0}
.dados>div{background:var(--superficie-baixa);border-radius:var(--raio-sm);padding:10px 14px;min-width:0}
dt{color:var(--suave);font-size:12px;font-weight:500}dd{margin:2px 0 0;font-weight:600;overflow-wrap:anywhere}

.acoes{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:12px}
.acao{border:1px solid var(--borda);border-radius:var(--raio-md);padding:14px 16px;background:var(--cartao);
transition:border-color var(--duration-quick) var(--ease-out),box-shadow var(--duration-quick) var(--ease-out)}
.acao:hover,.acao:focus-within{border-color:#b9d7fb;box-shadow:var(--sombra-xs)}
.acao.perigo{background:linear-gradient(var(--erro-fundo),var(--cartao) 70%);border-color:var(--erro-borda)}

form{display:flex;flex-wrap:wrap;gap:8px;align-items:center;margin:0}
input{height:40px;padding:0 12px;border:1px solid var(--borda);border-radius:var(--raio-xs);background:var(--cartao);
color:var(--texto);font:inherit;min-width:0;flex:1;
transition:border-color var(--duration-quick) var(--ease-out),box-shadow var(--duration-quick) var(--ease-out)}
input:hover{border-color:#b9c7da}input:focus{outline:0;border-color:var(--marca);box-shadow:var(--anel-foco)}
select{height:40px;padding:0 10px;border:1px solid var(--borda);border-radius:var(--raio-xs);background:var(--cartao);
color:var(--texto);font:inherit}
input[type=date]{flex:0 1 170px}input[type=number]{flex:0 1 110px}
button,a.botao{display:inline-flex;align-items:center;justify-content:center;gap:8px;height:40px;padding:0 16px;
border:0;border-radius:var(--raio-xs);background:var(--marca-gradiente);color:#fff;font:inherit;font-weight:600;
cursor:pointer;box-shadow:var(--sombra-marca-sm);
transition:transform var(--duration-quick) var(--ease-smooth-out),box-shadow var(--duration-quick) var(--ease-smooth-out),
filter var(--duration-quick) var(--ease-out)}
button:hover,a.botao:hover{transform:translateY(-1px);box-shadow:var(--sombra-marca);filter:brightness(1.05);color:#fff}
button:active,a.botao:active{transform:translateY(0) scale(.98);box-shadow:var(--sombra-marca-sm)}
button.neutro,a.botao{background:var(--cartao);color:var(--marca-tinta);border:1px solid var(--borda);box-shadow:var(--sombra-xs)}
button.neutro:hover,a.botao:hover{color:var(--marca-tinta);border-color:#b9c7da;box-shadow:var(--sombra-sm);filter:none}
button.perigo{background:linear-gradient(100deg,#d23a3a,#a82424);box-shadow:0 6px 14px rgb(196 43 43/22%)}
button.perigo:hover{box-shadow:0 10px 24px rgb(196 43 43/28%)}
a.cancelar{color:var(--suave);font-weight:600;padding:0 8px}a.cancelar:hover{color:var(--marca-tinta)}

.filtro{display:flex;flex-wrap:wrap;gap:8px 10px;align-items:center}
.filtro label{display:inline-flex;align-items:center;gap:8px;color:var(--suave);font-size:13px;font-weight:500}
.paginacao{display:flex;justify-content:space-between;align-items:center;gap:12px;margin-top:16px;padding-top:14px;
border-top:1px solid var(--linha);font-size:14px;color:var(--suave)}
.paginacao a{font-weight:600;padding:6px 10px;border-radius:var(--raio-xs);
transition:background-color var(--duration-quick) var(--ease-out)}
.paginacao a:hover{background:var(--marca-suave)}.paginacao .vazio{visibility:hidden}

.busca{margin-bottom:14px}.busca input[type=search]{flex:1 1 260px}
.periodos{display:inline-flex;gap:2px;padding:3px;border-radius:var(--raio-sm);background:var(--superficie-baixa)}
.periodos a{padding:4px 12px;border-radius:var(--raio-xs);color:var(--suave);font-size:13px;font-weight:600}
.periodos a[aria-current]{background:var(--cartao);color:var(--marca-tinta);box-shadow:var(--sombra-xs)}
.total{margin:0 0 12px;color:var(--suave);font-size:13px}
.total strong{font-size:24px;color:var(--texto);font-weight:650;margin-right:8px}
.grafico{display:flex;gap:8px;--plot:160px}
.eixo-y{display:flex;flex-direction:column;justify-content:space-between;height:calc(var(--plot) + 14px);margin-top:15px;
text-align:right;color:var(--suave);font-size:11px;line-height:14px;font-variant-numeric:tabular-nums}
.colunas{flex:1;min-width:0;display:flex;list-style:none;margin:0;padding:22px 0 0;
background:linear-gradient(var(--linha),var(--linha)) 0 22px/100% 1px no-repeat,
linear-gradient(var(--linha),var(--linha)) 0 calc(22px + var(--plot) / 2)/100% 1px no-repeat}
.coluna{flex:1;min-width:0;display:flex;flex-direction:column}
.area{position:relative;display:flex;align-items:flex-end;justify-content:center;height:var(--plot);padding:0 1px;
border-bottom:1px solid var(--borda)}
.barra{width:100%;max-width:24px;height:var(--altura);min-height:2px;border-radius:4px 4px 0 0;background:var(--marca)}
.coluna:hover .barra,.coluna:focus-visible .barra{background:var(--marca-escura)}
.coluna:hover .area,.coluna:focus-visible .area{background:var(--marca-mais-suave)}
.pico{position:absolute;bottom:calc(var(--altura) + 2px);left:50%;transform:translateX(-50%);font-size:11px;
font-weight:650;color:var(--texto);line-height:1.2}
.balao{position:absolute;bottom:calc(var(--altura) + 20px);left:50%;transform:translateX(-50%);z-index:2;
padding:4px 8px;border-radius:var(--raio-xs);background:var(--marca-tinta);color:#fff;font-size:12px;white-space:nowrap;
pointer-events:none;visibility:hidden}
.coluna:nth-child(-n+3) .balao{left:0;transform:none}
.coluna:nth-last-child(-n+3) .balao{left:auto;right:0;transform:none}
.coluna:hover .balao,.coluna:focus-visible .balao{visibility:visible}
.eixo-x{height:20px;display:flex;justify-content:center;color:var(--suave);font-size:11px;white-space:nowrap}
.coluna:last-child .eixo-x{justify-content:flex-end}
.dados-grafico{margin-top:8px;font-size:13px}.dados-grafico summary{cursor:pointer;color:var(--suave);font-weight:600}
.dados-grafico table{margin-top:8px;max-width:360px}.dados-grafico th,.dados-grafico td{padding:5px 12px}
h3.subtitulo{margin-top:22px}
.ranking{list-style:none;margin:0;padding:0}
.ranking li{display:grid;grid-template-columns:minmax(90px,220px) 1fr 76px;align-items:center;gap:12px;padding:5px 0}
.ranking-nome{min-width:0;overflow-wrap:anywhere;font-weight:600}
.ranking-nome a{color:var(--marca-tinta)}
.ranking-trilho{display:block;height:14px;border-left:1px solid var(--borda)}
.ranking-barra{display:block;height:100%;min-width:2px;border-radius:0 4px 4px 0;background:var(--marca)}
.ranking-valor{text-align:right;font-variant-numeric:tabular-nums}.ranking-valor.vazio{color:var(--suave);font-size:12px}

.dica{color:var(--suave);font-size:13px;margin:8px 0 0}
code{font:13px/1.4 ui-monospace,"Cascadia Code",Consolas,monospace;background:var(--superficie-baixa);
border:1px solid var(--borda);border-radius:6px;padding:1px 6px}
.maquina{display:flex;align-items:center;gap:12px;margin:0 0 12px}
.maquina-icone{width:40px;height:40px;border-radius:var(--raio-sm);display:grid;place-items:center;
background:var(--marca-suave);color:var(--marca);flex:none}

.aviso{display:flex;align-items:center;gap:10px;padding:12px 16px;border-radius:var(--raio-md);margin-bottom:18px;
border:1px solid;font-weight:500}
.aviso.erro{background:var(--erro-fundo);color:var(--erro);border-color:var(--erro-borda)}
.aviso.ok{background:var(--ok-fundo);color:var(--ok);border-color:var(--ok-borda)}

.atencao{background:var(--alerta-fundo);border-color:var(--alerta-borda)}
.atencao h2,.atencao h2 svg.icone{color:var(--alerta)}
.atencao ul{margin:14px 0 0;padding:0;list-style:none}
.atencao li{position:relative;margin:10px 0;padding-left:22px}
.atencao li::before{content:"";position:absolute;left:4px;top:.6em;width:7px;height:7px;border-radius:50%;
background:var(--alerta-ponto)}
.confirmar{display:flex;flex-wrap:wrap;align-items:center;gap:8px}

ul.eventos{list-style:none;margin:16px 0 0;padding:0;position:relative}
ul.eventos::before{content:"";position:absolute;left:5px;top:8px;bottom:8px;width:2px;border-radius:2px;
background:var(--borda)}
ul.eventos li{position:relative;padding:0 0 14px 26px}ul.eventos li:last-child{padding-bottom:0}
ul.eventos li::before{content:"";position:absolute;left:0;top:.45em;width:12px;height:12px;border-radius:50%;
background:var(--cartao);border:3px solid var(--marca);box-sizing:border-box}
ul.eventos li:first-child::before{background:var(--marca);box-shadow:var(--anel-foco)}
.evento-titulo{margin:0}ul.eventos small{color:var(--suave);font-size:12.5px}

.t-learn{display:inline-flex;align-items:center;gap:4px}
.t-learn-chevron svg{width:16px;height:16px;fill:none;stroke:currentColor;stroke-width:2;stroke-linecap:round}
.t-learn--voltar{font-weight:600;font-size:14px;margin-bottom:14px;color:var(--suave)}
.t-learn--voltar:hover{color:var(--marca)}
.t-learn--voltar .t-learn-chevron svg{transform:scaleX(-1)}
.t-learn--voltar{--learn-shift:-2px}

/* transitions-dev · 24 Learn more hover (pure CSS, verbatim + hover pela linha da tabela) */
.t-learn-chevron {
  display: inline-flex;
  transform: translateX(0);
  transition: transform var(--learn-out) var(--learn-ease);
}
.t-learn-arm {
  transform-box: view-box;
  transform-origin: 10px 8px;
  vector-effect: non-scaling-stroke;
  transition: transform var(--learn-out) var(--learn-ease);
}
.t-learn:hover .t-learn-chevron, tbody tr:hover .t-learn-chevron { transform: translateX(var(--learn-shift)); transition-duration: var(--learn-in); }
.t-learn:hover .t-learn-arm, tbody tr:hover .t-learn-arm { transition-duration: var(--learn-in); }
.t-learn:hover .t-learn-arm-top, tbody tr:hover .t-learn-arm-top { transform: rotate(var(--learn-spread)); }
.t-learn:hover .t-learn-arm-bot, tbody tr:hover .t-learn-arm-bot { transform: rotate(calc(var(--learn-spread) * -1)); }

/* transitions-dev · 18 Texts reveal, adaptado para @keyframes: cada filho direto de <main> sobe com
   desfoque, defasado por --stagger-stagger; o total fica em 6 x 40ms = 240ms (abaixo de 300ms). */
@keyframes t-stagger-in {
  from { opacity: 0; transform: translateY(var(--stagger-distance)); filter: blur(var(--stagger-blur)); }
}
.t-stagger > * { animation: t-stagger-in var(--stagger-dur) var(--stagger-ease) backwards; }
.t-stagger > :nth-child(2) { animation-delay: calc(var(--stagger-stagger) * 1); }
.t-stagger > :nth-child(3) { animation-delay: calc(var(--stagger-stagger) * 2); }
.t-stagger > :nth-child(4) { animation-delay: calc(var(--stagger-stagger) * 3); }
.t-stagger > :nth-child(5) { animation-delay: calc(var(--stagger-stagger) * 4); }
.t-stagger > :nth-child(6) { animation-delay: calc(var(--stagger-stagger) * 5); }
.t-stagger > :nth-child(n+7) { animation-delay: calc(var(--stagger-stagger) * 6); }

/* transitions-dev · 22 Toast (entrada) para o aviso do resultado de uma ação; o aviso de erro emenda o
   12 Error state shake depois da entrada. */
@keyframes t-toast-in {
  from { opacity: 0; transform: translateY(var(--toast-distance)) scale(var(--toast-scale)); filter: blur(var(--toast-blur)); }
}
@keyframes t-input-shake {
  0%      { transform: translateX(0);                                 animation-timing-function: var(--shake-ease); }
  28.57%  { transform: translateX(var(--shake-distance));             animation-timing-function: var(--shake-ease); }
  57.14%  { transform: translateX(calc(var(--shake-distance) * -1)); animation-timing-function: var(--shake-ease); }
  78.57%  { transform: translateX(var(--shake-overshoot));            animation-timing-function: var(--shake-ease); }
  100%    { transform: translateX(0); }
}
.t-stagger > .aviso { animation: t-toast-in var(--toast-open) var(--toast-ease) backwards; }
.t-stagger > .aviso.erro {
  animation:
    t-toast-in var(--toast-open) var(--toast-ease) backwards,
    t-input-shake calc(var(--shake-dur-a) * 2 + var(--shake-dur-b) * 2) linear var(--toast-open);
}

@media (max-width:760px){.acoes{grid-template-columns:minmax(0,1fr)}}
@media (max-width:640px){
  .topo-interno{padding:10px 16px}.topo-rotulo,.topo-divisor{display:none}.topo-selo{font-size:0;gap:0;padding:6px}
  main{padding:20px 16px 32px}.grafico{--plot:130px}.ranking li{grid-template-columns:minmax(0,45%) 1fr auto;gap:8px}h1{font-size:23px}.dados{grid-template-columns:repeat(2,minmax(0,1fr))}.bloco{padding:16px;border-radius:var(--raio-md)}
}
@media (prefers-reduced-motion: reduce) {
  html{scroll-behavior:auto}
  .t-stagger > *, .t-stagger > .aviso, .t-stagger > .aviso.erro { animation: none !important; }
  .t-learn-chevron, .t-learn-arm { transition: none !important; }
  .marca-simbolo, tbody tr, .acao, input, button, a.botao, .paginacao a { transition: none !important; }
}
`;

const ICONES: Readonly<Record<string, string>> = {
  loja: '<path d="M3 9.5 4.6 4h14.8L21 9.5"/><path d="M4.5 9.5V20h15V9.5"/><path d="M3 9.5h18"/><path d="M9.5 20v-5.5h5V20"/>',
  relogio: '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>',
  alerta: '<path d="M10.3 4 2.6 17.5A2 2 0 0 0 4.3 20.5h15.4a2 2 0 0 0 1.7-3L13.7 4a2 2 0 0 0-3.4 0z"/><path d="M12 9.5v4"/><path d="M12 17h.01"/>',
  pago: '<circle cx="12" cy="12" r="9"/><path d="m8.5 12.2 2.4 2.4 4.6-5"/>',
  semSinal: '<path d="M2 8.8a15 15 0 0 1 4.2-2.6"/><path d="M10.6 5.1A15 15 0 0 1 22 8.8"/><path d="M5.5 12.4a10 10 0 0 1 3.4-2"/><path d="M15.2 10.6a10 10 0 0 1 3.3 1.8"/><path d="M9 15.9a5 5 0 0 1 6 0"/><path d="M12 19.5h.01"/><path d="m3 3 18 18"/>',
  documento: '<rect x="4.5" y="3" width="15" height="18" rx="2"/><path d="M8.5 8h7M8.5 12h7M8.5 16h4"/>',
  ajustes: '<path d="M4 7h10M18 7h2M4 17h2M10 17h10"/><circle cx="16" cy="7" r="2"/><circle cx="8" cy="17" r="2"/>',
  maquina: '<rect x="3" y="4" width="18" height="12" rx="2"/><path d="M8 20h8M12 16v4"/>',
  historico: '<path d="M3.5 12a8.5 8.5 0 1 0 2.6-6.1L3.5 8.5"/><path d="M3.5 3.5v5h5"/><path d="M12 7.5V12l3 2"/>',
  grafico: '<path d="M4 20h16"/><path d="M7 20v-7M12 20V6M17 20v-10"/>',
  escudo: '<path d="M12 3 4.5 6v5.5c0 4.4 3.2 8.2 7.5 9.5 4.3-1.3 7.5-5.1 7.5-9.5V6L12 3z"/><path d="m9 12 2 2 4-4"/>',
  ok: '<circle cx="12" cy="12" r="9"/><path d="m8.5 12.2 2.4 2.4 4.6-5"/>',
  erro: '<circle cx="12" cy="12" r="9"/><path d="M12 7.5v5.5"/><path d="M12 16.5h.01"/>'
};

function icone(nome: keyof typeof ICONES): string {
  return `<svg class="icone" viewBox="0 0 24 24" aria-hidden="true">${ICONES[nome]}</svg>`;
}

const CHEVRON = '<span class="t-learn-chevron" aria-hidden="true"><svg viewBox="0 0 16 16">'
  + '<path class="t-learn-arm t-learn-arm-top" d="M6 4L10 8"/><path class="t-learn-arm t-learn-arm-bot" d="M10 8L6 12"/>'
  + '</svg></span>';

function voltar(href: string, texto: string): string {
  return `<a class="t-learn t-learn--voltar" href="${href}">${CHEVRON}${texto}</a>`;
}

const IMAGENS_MARCA: ReadonlyMap<string, string> = new Map([['simbolo.png', SIMBOLO_PNG], ['nome.png', NOME_PNG]]);

/** Serve a logo do SisBac (símbolo e nome) embutida no Worker, para o cabeçalho e o ícone da aba. */
export function imagemMarca(arquivo: string): Response {
  const base64 = IMAGENS_MARCA.get(arquivo);
  if (base64 === undefined) return new Response('Imagem não encontrada.', { status: 404 });
  return new Response(Uint8Array.from(atob(base64), (caractere) => caractere.charCodeAt(0)), {
    headers: {
      'Content-Type': 'image/png',
      'Cache-Control': 'private, max-age=86400',
      'X-Content-Type-Options': 'nosniff'
    }
  });
}

function pagina(titulo: string, corpo: string): Response {
  const html = `<!DOCTYPE html><html lang="pt-BR"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1"><meta name="robots" content="noindex">
<meta name="theme-color" content="#0080fc"><link rel="icon" type="image/png" href="/painel/marca/simbolo.png">
<title>${escapar(titulo)} · SisBac Licenças</title><style>${ESTILO}</style></head>
<body><header class="topo"><div class="topo-interno">
<a class="marca" href="/painel" aria-label="SisBac · Painel de licenças">
<img class="marca-simbolo" src="/painel/marca/simbolo.png" alt="" width="111" height="128">
<img class="marca-nome" src="/painel/marca/nome.png" alt="SisBac" width="261" height="64"></a>
<span class="topo-divisor" aria-hidden="true"></span><span class="topo-rotulo">Painel de licenças</span>
<span class="topo-selo">${icone('escudo')}Acesso protegido</span>
</div></header><main class="t-stagger">${corpo}</main>
<footer class="rodape">SisBac · Painel de licenças · horários de Brasília</footer></body></html>`;
  return new Response(html, {
    headers: {
      'Content-Type': 'text/html; charset=utf-8',
      'Cache-Control': 'no-store',
      'Content-Security-Policy': "default-src 'none'; style-src 'unsafe-inline'; img-src 'self'; form-action 'self'",
      'X-Frame-Options': 'DENY'
    }
  });
}

function selo(resumo: Resumo): string {
  return `<span class="selo ${resumo.classe}">${escapar(resumo.rotulo)}</span>`;
}

function indicador(rotulo: string, valor: number, nomeIcone: keyof typeof ICONES, status = ''): string {
  return `<div class="indicador${valor > 0 && status ? ` ${status}` : ''}"><span class="indicador-rotulo">${rotulo}</span>
<strong class="indicador-valor">${valor}</strong><span class="indicador-icone">${icone(nomeIcone)}</span></div>`;
}

function seloExclusao(resumo: Resumo): string {
  return resumo.exclusaoAgendada === null ? ''
    : ` <span class="selo alerta">Desativa em ${DATA.format(resumo.exclusaoAgendada * 1000)}</span>`;
}

function seletorPeriodo(atual: Periodo, link: (periodo: Periodo) => string): string {
  return `<nav class="periodos" aria-label="Agrupar o uso por">${(Object.keys(PERIODOS) as Periodo[]).map((periodo) =>
    `<a href="${escapar(link(periodo))}"${periodo === atual ? ' aria-current="true"' : ''}>${PERIODOS[periodo].rotulo}</a>`)
    .join('')}</nav>`;
}

/** Endereço da lista preservando busca e filtros. */
function linkLista(busca: string, situacao: FiltroSituacao, periodo: Periodo): string {
  const parametros = new URLSearchParams();
  if (busca) parametros.set('q', busca);
  if (situacao) parametros.set('situacao', situacao);
  if (periodo !== 'dia') parametros.set('periodo', periodo);
  const consulta = parametros.toString();
  return `/painel${consulta ? `?${consulta}` : ''}`;
}

export async function paginaLista(env: Env, agora: number,
  parametros: URLSearchParams = new URLSearchParams()): Promise<Response> {
  const repositorio = new Repositorio(env.DB);
  const todos = (await repositorio.listar())
    .map((instalacao) => ({ instalacao, resumo: resumir(instalacao, agora) }));
  // Os contadores são gerais (sem os excluídos); a busca filtra a tabela e os gráficos.
  const ativos = todos.filter(({ instalacao }) => !excluida(instalacao, agora));
  const contar = (filtro: (resumo: Resumo) => boolean): number => ativos.filter(({ resumo }) => filtro(resumo)).length;

  const busca = (parametros.get('q') ?? '').trim().slice(0, 100);
  const situacao = filtroSituacao(parametros.get('situacao'));
  const periodo = lerPeriodo(parametros.get('periodo'));
  const encontrados = todos.filter(({ instalacao, resumo }) => correspondeBusca(instalacao, resumo, busca, situacao));
  const filtrado = busca !== '' || situacao !== '';

  const nome = (instalacao: Instalacao): string => `<a class="t-learn" href="/painel/instalacao/${instalacao.id}">${
    escapar(instalacao.nome_mercado ?? 'Sem nome')}${CHEVRON}</a>`;
  const linhas = encontrados.map(({ instalacao, resumo }) => `<tr>
<td>${nome(instalacao)}</td>
<td class="numero suave">${escapar(formatarCnpj(instalacao.cnpj))}</td><td>${selo(resumo)}${seloExclusao(resumo)}</td>
<td class="numero">${escapar(prazo(resumo, instalacao))}</td>
<td${resumo.semContato ? ' class="sem-contato"' : ''}>${escapar(relativo(instalacao.ultimo_contato, agora))}</td>
<td class="numero suave">${escapar(instalacao.versao_app ?? '—')}${
  versaoSemContagemLogins(instalacao.versao_app) ? ' <span title="Esta versão do app não conta logins">⚠</span>' : ''}</td></tr>`).join('');

  const opcoes = Object.entries(SITUACOES_FILTRO).map(([valor, rotulo]) =>
    `<option value="${valor}"${valor === situacao ? ' selected' : ''}>${rotulo}</option>`).join('');
  const formularioBusca = `<form class="filtro busca" method="get" action="/painel" role="search">
<input type="search" name="q" value="${escapar(busca)}" maxlength="100" placeholder="Nome, CNPJ ou e-mail" aria-label="Buscar mercado">
<select name="situacao" aria-label="Situação"><option value="">Todos os mercados</option>${opcoes}</select>
${periodo === 'dia' ? '' : `<input type="hidden" name="periodo" value="${periodo}">`}
<button type="submit">Buscar</button>
${filtrado ? `<a class="cancelar" href="${linkLista('', '', periodo)}">Limpar</a>` : ''}</form>`;

  const vazio = (texto: string): string => `<div class="bloco vazio-estado">
<img src="/painel/marca/simbolo.png" alt="" width="111" height="128"><p>${texto}</p></div>`;
  const tabela = todos.length === 0
    ? vazio('Nenhum mercado ativou o teste ainda.')
    : encontrados.length === 0
      ? vazio(filtrado ? 'Nenhum mercado encontrado.' : 'Todos os mercados estão excluídos.')
      : `<div class="tabela bloco-tabela"><table><thead><tr><th>Mercado</th><th>CNPJ</th><th>Situação</th><th>Prazo</th>
<th>Último contato</th><th>Versão</th></tr></thead><tbody>${linhas}</tbody></table></div>`;

  let uso = '';
  if (encontrados.length > 0) {
    const faixas = intervalos(periodo, diaBrasilia(agora));
    const ultimoDia = faixas[faixas.length - 1].fim;
    const ids = new Set(encontrados.map(({ instalacao }) => instalacao.id));
    const usos = (await repositorio.usoDesde(faixas[0].inicio))
      .filter((linha) => ids.has(linha.instalacao_id) && linha.dia <= ultimoDia);
    const comUso = await repositorio.instalacoesComUso();
    const valores = somarPorIntervalo(faixas, usos);
    const porMercado = new Map<number, number>();
    for (const linha of usos) {
      porMercado.set(linha.instalacao_id, (porMercado.get(linha.instalacao_id) ?? 0) + linha.logins);
    }
    uso = `<section class="bloco" id="uso"><div class="bloco-topo">
<h2>${icone('grafico')}Logins · ${PERIODOS[periodo].resumo}</h2>
${seletorPeriodo(periodo, (outro) => `${linkLista(busca, situacao, outro)}#uso`)}</div>
<p class="total"><strong>${logins(valores.reduce((soma, valor) => soma + valor, 0))}</strong>${
      filtrado ? 'nos mercados da busca' : 'em todos os mercados'}</p>
${graficoTempo(periodo, faixas, valores)}
<h3 class="subtitulo">Logins por mercado</h3>
${graficoRanking(encontrados.map(({ instalacao }) => ({
      nome: nome(instalacao),
      total: comUso.has(instalacao.id) ? porMercado.get(instalacao.id) ?? 0 : null
    })))}
<p class="dica">Informado pelo app de cada mercado, com atraso de até 6 h. "Sem dados": o app ainda não enviou nenhum
login (versão anterior ou sem uso desde a atualização). ⚠ na coluna Versão: o app é anterior à contagem de logins e
precisa ser atualizado.</p></section>`;
  }

  return pagina('Mercados', `<h1>Mercados</h1>
<p class="sub">Cada mercado confirma a licença a cada 6 horas e em cada login. Mudanças feitas aqui chegam ao
mercado no próximo login, nessa confirmação, ou na hora se alguém tocar em "Verificar agora" na tela de licença do app.</p>
<section class="indicadores" aria-label="Resumo das instalações">
${indicador('Instalações', ativos.length, 'loja')}
${indicador('Em teste', contar((r) => r.rotulo === 'Teste ativo'), 'relogio')}
${indicador('Teste acabando (≤ 7 dias)', contar((r) => r.rotulo === 'Teste ativo' && r.classe === 'alerta'), 'alerta', 'alerta')}
${indicador('Pagos', contar((r) => r.rotulo === 'Pago'), 'pago')}
${indicador('Sem contato há mais de 24 h', contar((r) => r.semContato), 'semSinal', 'erro')}
</section>
${todos.length === 0 ? '' : formularioBusca}
${tabela}
${uso}`);
}

function evento(item: Evento): string {
  return `<li><p class="evento-titulo"><strong>${escapar(ROTULOS_EVENTO[item.acao] ?? item.acao)}</strong>${item.detalhe ? ` · ${escapar(item.detalhe)}` : ''}
</p><small class="numero">${escapar(dataHora(item.data_hora))} · ${escapar(item.autor)}</small></li>`;
}

function formulario(id: number, acao: string, conteudo: string, botao: string, classe = ''): string {
  return `<form method="post" action="/painel/instalacao/${id}/${acao}">${conteudo}
<button type="submit"${classe ? ` class="${classe}"` : ''}>${botao}</button></form>`;
}

type Aviso = { tipo: 'ok' | 'erro'; texto: string };

const SEM_FILTRO: FiltroHistorico = { deTexto: '', ateTexto: '', de: null, ate: null, pagina: 1 };

function linkHistorico(id: number, filtro: FiltroHistorico, pagina: number, periodo: Periodo): string {
  const parametros = new URLSearchParams();
  if (periodo !== 'dia') parametros.set('periodo', periodo);
  if (filtro.deTexto) parametros.set('de', filtro.deTexto);
  if (filtro.ateTexto) parametros.set('ate', filtro.ateTexto);
  if (pagina > 1) parametros.set('pagina', String(pagina));
  const consulta = parametros.toString();
  return escapar(`/painel/instalacao/${id}${consulta ? `?${consulta}` : ''}#historico`);
}

async function historico(repositorio: Repositorio, id: number, filtro: FiltroHistorico,
  periodo: Periodo): Promise<string> {
  const buscar = (pagina: number) =>
    repositorio.historico(id, filtro.de, filtro.ate, EVENTOS_POR_PAGINA, (pagina - 1) * EVENTOS_POR_PAGINA);
  let pagina = filtro.pagina;
  let { eventos, total } = await buscar(pagina);
  const totalPaginas = Math.max(1, Math.ceil(total / EVENTOS_POR_PAGINA));
  if (pagina > totalPaginas) {
    pagina = totalPaginas;
    ({ eventos, total } = await buscar(pagina));
  }
  const filtrado = filtro.de !== null || filtro.ate !== null;

  const formularioFiltro = `<form class="filtro" method="get" action="/painel/instalacao/${id}">
${periodo === 'dia' ? '' : `<input type="hidden" name="periodo" value="${periodo}">`}
<label>De <input type="date" name="de" value="${escapar(filtro.deTexto)}"></label>
<label>Até <input type="date" name="ate" value="${escapar(filtro.ateTexto)}"></label>
<button type="submit" class="neutro">Filtrar</button>
${filtrado ? `<a class="cancelar" href="/painel/instalacao/${id}${periodo === 'dia' ? '' : `?periodo=${periodo}`}#historico">Limpar filtro</a>` : ''}</form>`;

  const lista = eventos.length === 0
    ? `<p class="dica">${filtrado ? 'Nenhum evento no período.' : 'Sem eventos.'}</p>`
    : `<ul class="eventos">${eventos.map(evento).join('')}</ul>`;

  const anterior = pagina > 1
    ? `<a href="${linkHistorico(id, filtro, pagina - 1, periodo)}">← Mais recentes</a>` : '<span class="vazio">←</span>';
  const proxima = pagina < totalPaginas
    ? `<a href="${linkHistorico(id, filtro, pagina + 1, periodo)}">Mais antigos →</a>` : '<span class="vazio">→</span>';
  const paginacao = total === 0 ? '' : `<nav class="paginacao" aria-label="Páginas do histórico">${anterior}
<span>Página ${pagina} de ${totalPaginas} · ${total} ${total === 1 ? 'evento' : 'eventos'}</span>${proxima}</nav>`;

  return `<section class="bloco" id="historico"><div class="bloco-topo"><h2>${icone('historico')}Histórico</h2>
${formularioFiltro}</div>${lista}${paginacao}</section>`;
}

function blocoMaquina(id: number, instalacao: Instalacao): string {
  if (instalacao.fingerprint_hash !== null) {
    return `<p class="maquina"><span class="maquina-icone">${icone('maquina')}</span><span>Vinculada ao computador
<code>${escapar(instalacao.fingerprint_hash.slice(0, 16))}…</code></span></p>
<a class="botao" href="/painel/instalacao/${id}/liberar-maquina">Liberar troca de máquina…</a>
<p class="dica">Use somente quando o mercado trocar de computador ou formatar o Windows. Antes de liberar, você verá
as consequências.</p>`;
  }
  const liberada = `<p class="maquina"><span class="maquina-icone">${icone('maquina')}</span><span>Liberada para vincular
uma nova máquina. A próxima ativação com este CNPJ fica com a licença.</span></p>`;
  if (instalacao.fingerprint_anterior !== null) {
    return `${liberada}
${formulario(id, 'reverter-liberacao', '', 'Reverter liberação', 'neutro')}
<p class="dica">Devolve a licença ao computador anterior (<code>${escapar(instalacao.fingerprint_anterior.slice(0, 16))}…</code>).
Disponível até um computador novo ser vinculado. Depois de reverter, o mercado toca em "Verificar agora" no app.</p>`;
  }
  return `${liberada}
<p class="dica">Não há computador anterior registrado para reverter: ative a licença no computador do mercado.</p>`;
}

export async function paginaDetalhe(env: Env, id: number, agora: number, aviso?: Aviso,
  parametros: URLSearchParams = new URLSearchParams()): Promise<Response> {
  const repositorio = new Repositorio(env.DB);
  const instalacao = await repositorio.porId(id);
  if (!instalacao) return new Response('Instalação não encontrada.', { status: 404 });
  const resumo = resumir(instalacao, agora);
  const titulo = instalacao.nome_mercado ?? formatarCnpj(instalacao.cnpj);

  let filtro = SEM_FILTRO;
  try {
    filtro = filtroHistorico(parametros);
  } catch (exception) {
    if (!(exception instanceof ErroNegocio)) throw exception;
    aviso ??= { tipo: 'erro', texto: `Filtro do histórico: ${exception.message}` };
  }

  const periodo = lerPeriodo(parametros.get('periodo'));
  const faixas = intervalos(periodo, diaBrasilia(agora));
  const valores = somarPorIntervalo(faixas, await repositorio.usoDesde(faixas[0].inicio, id));
  const semDados = !(await repositorio.instalacoesComUso()).has(id);
  const linkPeriodo = (outro: Periodo): string => {
    const consulta = new URLSearchParams(parametros);
    consulta.delete('periodo');
    if (outro !== 'dia') consulta.set('periodo', outro);
    const texto = consulta.toString();
    return `/painel/instalacao/${id}${texto ? `?${texto}` : ''}#uso`;
  };
  const blocoUso = `<section class="bloco" id="uso"><div class="bloco-topo">
<h2>${icone('grafico')}Logins · ${PERIODOS[periodo].resumo}</h2>
${seletorPeriodo(periodo, linkPeriodo)}</div>${semDados
    ? `<p class="dica">${versaoSemContagemLogins(instalacao.versao_app)
      ? 'Versão sem contagem de logins: atualize o app deste mercado para a versão mais recente.'
      : 'Sem dados: o app deste mercado ainda não enviou nenhum login.'}</p>`
    : `<p class="total"><strong>${logins(valores.reduce((soma, valor) => soma + valor, 0))}</strong>no período</p>
${graficoTempo(periodo, faixas, valores)}`}</section>`;

  const cabecalho = `${voltar('/painel', 'Todos os mercados')}
<h1>${escapar(titulo)} ${selo(resumo)}${seloExclusao(resumo)}</h1><p class="sub numero">CNPJ ${escapar(formatarCnpj(instalacao.cnpj))}</p>
${aviso ? `<div class="aviso ${aviso.tipo}" role="${aviso.tipo === 'erro' ? 'alert' : 'status'}">${icone(aviso.tipo)}${escapar(aviso.texto)}</div>` : ''}`;
  const blocoLicenca = `<section class="bloco"><div class="bloco-topo"><h2>${icone('documento')}Licença</h2></div><dl class="dados">
<div><dt>Tipo</dt><dd>${instalacao.tipo === 'TESTE' ? 'Teste grátis' : 'Licença paga'}</dd></div>
<div><dt>Prazo</dt><dd class="numero">${escapar(prazo(resumo, instalacao))}</dd></div>
<div><dt>Início do teste</dt><dd class="numero">${escapar(dataHora(instalacao.inicio_teste))}</dd></div>
<div><dt>Último contato</dt><dd${resumo.semContato ? ' class="sem-contato"' : ''}>${escapar(relativo(instalacao.ultimo_contato, agora))} (${escapar(dataHora(instalacao.ultimo_contato))})</dd></div>
<div><dt>Versão do app</dt><dd class="numero">${escapar(instalacao.versao_app ?? '—')}</dd></div>
<div><dt>E-mail</dt><dd>${escapar(instalacao.email)}</dd></div>
</dl></section>`;

  // Excluído: só dá para restaurar; as demais ações voltam depois da restauração.
  if (excluida(instalacao, agora)) {
    return pagina(titulo, `${cabecalho}
<section class="bloco atencao"><h2>${icone('alerta')}Mercado excluído</h2>
<p>Excluído em ${escapar(dataHora(instalacao.excluido_em))}. O app do mercado fica bloqueado a partir da próxima
confirmação, e o CNPJ não ganha um novo teste grátis.</p>
${formulario(id, 'restaurar', '', 'Restaurar mercado')}
<p class="dica">Volta para a lista na situação em que estava.</p></section>
${blocoLicenca}${blocoUso}
${await historico(repositorio, id, filtro, periodo)}`);
  }

  const bloqueada = instalacao.situacao === 'REVOGADA';
  const blocoExclusao = resumo.exclusaoAgendada === null
    ? `<a class="botao" href="/painel/instalacao/${id}/excluir">Excluir ou agendar desativação…</a>
<p class="dica">Tira o mercado da lista e bloqueia o app. Pode ser desfeito.</p>`
    : `<p>O mercado será excluído em <strong>${escapar(dataHora(resumo.exclusaoAgendada))}</strong>.</p>
<div class="confirmar">${formulario(id, 'restaurar', '', 'Cancelar agendamento', 'neutro')}
<a class="botao" href="/painel/instalacao/${id}/excluir">Mudar a data ou excluir agora…</a></div>`;
  return pagina(titulo, `${cabecalho}
${blocoLicenca}${blocoUso}
<section class="bloco"><div class="bloco-topo"><h2>${icone('ajustes')}Ações</h2></div><div class="acoes">
<div class="acao"><h3>Nome do mercado</h3>${formulario(id, 'nome', `<input name="nome" maxlength="60" placeholder="Nome do mercado" value="${escapar(instalacao.nome_mercado ?? '')}" aria-label="Nome do mercado">`, 'Salvar nome')}</div>
<div class="acao"><h3>Prazo</h3>${formulario(id, 'estender', '<input name="dias" type="number" min="1" max="365" value="15" aria-label="Dias">', 'Estender prazo')}
<p class="dica">Conta a partir do término atual ou de hoje, o que for mais tarde.</p></div>
<div class="acao"><h3>Licença paga</h3>${formulario(id, 'pagar', '<input name="expiraEm" type="date" aria-label="Válida até">', 'Marcar como paga')}
<p class="dica">Deixe a data vazia para uma licença sem término.</p></div>
<div class="acao${bloqueada ? '' : ' perigo'}"><h3>Bloqueio</h3>${bloqueada
    ? formulario(id, 'desbloquear', '', 'Desbloquear')
    : formulario(id, 'bloquear', '', 'Bloquear licença', 'perigo')}
<p class="dica">Bloquear trava o app do mercado na próxima confirmação.</p></div>
</div></section>
<section class="bloco"><div class="bloco-topo"><h2>${icone('relogio')}Teste grátis</h2></div><div class="acoes">
<div class="acao"><h3>Término do teste</h3>${formulario(id, 'teste', '<input name="expiraEm" type="date" required aria-label="Teste até">', 'Definir teste até')}
<p class="dica">O mercado fica em teste até o fim do dia escolhido. Também converte uma licença paga de volta em teste.</p></div>
<div class="acao"><h3>Recomeçar</h3>${formulario(id, 'reiniciar-teste', '', `Reiniciar teste de ${DIAS_TESTE} dias`, 'neutro')}
<p class="dica">Novo período de ${DIAS_TESTE} dias a partir de agora; o início do teste passa a ser hoje.</p></div>
</div></section>
<section class="bloco"><div class="bloco-topo"><h2>${icone('maquina')}Máquina</h2></div>${blocoMaquina(id, instalacao)}</section>
<section class="bloco"><div class="bloco-topo"><h2>${icone('alerta')}Exclusão</h2></div>${blocoExclusao}</section>
${await historico(repositorio, id, filtro, periodo)}`);
}

/** Página de confirmação da exclusão (soft delete), imediata ou agendada. */
export async function paginaConfirmarExclusao(env: Env, id: number, agora: number): Promise<Response> {
  const instalacao = await new Repositorio(env.DB).porId(id);
  if (!instalacao) return new Response('Instalação não encontrada.', { status: 404 });
  if (excluida(instalacao, agora)) {
    return paginaDetalhe(env, id, agora, { tipo: 'erro', texto: 'Este mercado já está excluído.' });
  }
  const titulo = instalacao.nome_mercado ?? formatarCnpj(instalacao.cnpj);

  return pagina('Excluir mercado', `${voltar(`/painel/instalacao/${id}`, `Voltar para ${escapar(titulo)}`)}
<h1>Excluir o mercado?</h1><p class="sub">${escapar(titulo)} · CNPJ ${escapar(formatarCnpj(instalacao.cnpj))}</p>
<section class="bloco atencao"><h2>${icone('alerta')}O que acontece</h2><ul>
<li>O mercado <strong>sai da lista</strong> e dos contadores. Ele continua disponível no filtro "Excluídos".</li>
<li>O app é <strong>bloqueado</strong> no próximo login ou em até 6 horas. Um computador sem internet para, no máximo,
${DIAS_ALUGUEL} dias depois da última confirmação.</li>
<li>Numa <strong>desativação agendada</strong>, o mercado usa normalmente até o fim do dia escolhido.</li>
<li>Nada é apagado: dá para <strong>restaurar</strong> o mercado ou cancelar o agendamento, e o CNPJ não ganha um novo
teste grátis.</li>
</ul></section>
<form class="confirmar" method="post" action="/painel/instalacao/${id}/excluir"><input type="hidden" name="confirmar" value="sim">
<label>Desativar no fim do dia <input type="date" name="quando" min="${diaBrasilia(agora)}"></label>
<button type="submit" class="perigo">Confirmar exclusão</button>
<a class="cancelar" href="/painel/instalacao/${id}">Cancelar</a></form>
<p class="dica">Deixe a data vazia para excluir agora.</p>`);
}

/** Página de confirmação da liberação de troca de máquina, com as consequências. */
export async function paginaConfirmarLiberacao(env: Env, id: number, agora: number): Promise<Response> {
  const instalacao = await new Repositorio(env.DB).porId(id);
  if (!instalacao) return new Response('Instalação não encontrada.', { status: 404 });
  if (excluida(instalacao, agora)) {
    return paginaDetalhe(env, id, agora, { tipo: 'erro', texto: 'Restaure o mercado antes de alterá-lo.' });
  }
  if (instalacao.fingerprint_hash === null) {
    return paginaDetalhe(env, id, agora, { tipo: 'erro', texto: 'A troca de máquina já está liberada.' });
  }
  const resumo = resumir(instalacao, agora);
  const titulo = instalacao.nome_mercado ?? formatarCnpj(instalacao.cnpj);
  const bloqueio = instalacao.ultimo_contato === null ? null : instalacao.ultimo_contato + DIAS_ALUGUEL * DIA;
  const quandoBloqueia = bloqueio === null || bloqueio <= agora
    ? 'O app desse computador já está sem confirmação válida e bloqueia na hora.'
    : `O app desse computador continua funcionando até o fim da última confirmação, por volta de
${escapar(dataHora(bloqueio))}, e então bloqueia.`;

  return pagina('Liberar troca de máquina', `${voltar(`/painel/instalacao/${id}`, `Voltar para ${escapar(titulo)}`)}
<h1>Liberar a troca de máquina?</h1><p class="sub">${escapar(titulo)} · CNPJ ${escapar(formatarCnpj(instalacao.cnpj))}</p>
<section class="bloco atencao"><h2>${icone('alerta')}O que acontece</h2><ul>
<li>O computador atual é <strong>desvinculado</strong>: ele deixa de conseguir confirmar a licença, e o botão
"Verificar agora" do app passa a falhar nele.</li>
<li>${quandoBloqueia}</li>
<li>A <strong>próxima ativação com este CNPJ</strong>, em qualquer computador, fica com a licença, mantendo o tipo e o
prazo atuais (${escapar(instalacao.tipo === 'TESTE' ? 'teste grátis' : 'licença paga')} · ${escapar(prazo(resumo, instalacao))}).</li>
<li>Enquanto nenhum computador novo for vinculado, dá para <strong>reverter</strong> a liberação na página do mercado.</li>
</ul><p class="dica">Use somente quando o mercado avisar que trocou de computador ou formatou o Windows. Reinstalar a
API ou trocar celulares não exige liberação.</p></section>
<form class="confirmar" method="post" action="/painel/instalacao/${id}/liberar-maquina"><input type="hidden" name="confirmar" value="sim">
<button type="submit" class="perigo">Sim, liberar a troca de máquina</button>
<a class="cancelar" href="/painel/instalacao/${id}">Cancelar</a></form>`);
}

async function campo(request: Request, nome: string): Promise<string> {
  const valor = (await request.formData()).get(nome);
  return typeof valor === 'string' ? valor.trim() : '';
}

export async function executarAcaoPainel(request: Request, env: Env, id: number, acao: string, autor: string,
  agora: number): Promise<Response> {
  const repositorio = new Repositorio(env.DB);
  const instalacao = await repositorio.porId(id);
  if (!instalacao) return new Response('Instalação não encontrada.', { status: 404 });

  try {
    if (acao !== 'restaurar' && excluida(instalacao, agora)) {
      throw new ErroNegocio(400, 'DADOS_INVALIDOS', 'Restaure o mercado antes de alterá-lo.');
    }
    switch (acao) {
      case 'nome': {
        const nome = (await campo(request, 'nome')).slice(0, 60);
        await repositorio.atualizar(id, { nome_mercado: nome === '' ? null : nome });
        await repositorio.registrarEvento(id, agora, autor, 'NOME_ALTERADO', nome || null);
        break;
      }
      case 'estender': {
        const ate = estenderAte(instalacao, Number(await campo(request, 'dias')), agora);
        await repositorio.atualizar(id, { expira_em: ate });
        await repositorio.registrarEvento(id, agora, autor, 'TESTE_ESTENDIDO', `até ${DATA.format(ate * 1000)}`);
        break;
      }
      case 'pagar': {
        const ate = fimDoDia(await campo(request, 'expiraEm'));
        await repositorio.atualizar(id, { tipo: 'PAGA', expira_em: ate });
        await repositorio.registrarEvento(id, agora, autor, 'LICENCA_PAGA',
          ate === null ? 'sem término' : `até ${DATA.format(ate * 1000)}`);
        break;
      }
      case 'teste': {
        const ate = terminoTeste(await campo(request, 'expiraEm'));
        await repositorio.atualizar(id, { tipo: 'TESTE', expira_em: ate });
        await repositorio.registrarEvento(id, agora, autor, 'TESTE_DEFINIDO', `até ${DATA.format(ate * 1000)}`);
        break;
      }
      case 'reiniciar-teste': {
        const campos = reiniciarTeste(agora);
        await repositorio.atualizar(id, campos);
        await repositorio.registrarEvento(id, agora, autor, 'TESTE_REINICIADO',
          `até ${DATA.format(campos.expira_em * 1000)}`);
        break;
      }
      case 'bloquear':
      case 'desbloquear':
        await repositorio.atualizar(id, { situacao: acao === 'bloquear' ? 'REVOGADA' : 'ATIVA' });
        await repositorio.registrarEvento(id, agora, autor, acao === 'bloquear' ? 'BLOQUEADA' : 'DESBLOQUEADA');
        break;
      case 'liberar-maquina':
        if (await campo(request, 'confirmar') !== 'sim') {
          throw new ErroNegocio(400, 'DADOS_INVALIDOS', 'Confirme a liberação na página de confirmação.');
        }
        await repositorio.atualizar(id, liberarMaquina(instalacao));
        await repositorio.registrarEvento(id, agora, autor, 'MAQUINA_LIBERADA');
        break;
      case 'reverter-liberacao': {
        const donoAnterior = instalacao.fingerprint_anterior === null
          ? null
          : await repositorio.porMaquina(instalacao.fingerprint_anterior);
        await repositorio.atualizar(id, reverterLiberacao(instalacao, donoAnterior));
        await repositorio.registrarEvento(id, agora, autor, 'LIBERACAO_REVERTIDA');
        break;
      }
      case 'excluir': {
        const dados = await request.formData();
        if (dados.get('confirmar') !== 'sim') {
          throw new ErroNegocio(400, 'DADOS_INVALIDOS', 'Confirme a exclusão na página de confirmação.');
        }
        const quando = dataExclusao(String(dados.get('quando') ?? '').trim(), agora);
        const agendada = quando > agora;
        await repositorio.atualizar(id, { excluido_em: quando });
        await repositorio.registrarEvento(id, agora, autor, agendada ? 'EXCLUSAO_AGENDADA' : 'EXCLUIDA',
          agendada ? `para ${DATA.format(quando * 1000)}` : null);
        break;
      }
      case 'restaurar':
        if (instalacao.excluido_em === null) {
          throw new ErroNegocio(400, 'DADOS_INVALIDOS', 'Este mercado não está excluído nem tem desativação agendada.');
        }
        await repositorio.atualizar(id, { excluido_em: null });
        await repositorio.registrarEvento(id, agora, autor,
          excluida(instalacao, agora) ? 'CADASTRO_RESTAURADO' : 'EXCLUSAO_CANCELADA');
        break;
      default:
        return new Response('Ação desconhecida.', { status: 404 });
    }
  } catch (exception) {
    if (exception instanceof ErroNegocio) {
      const resposta = await paginaDetalhe(env, id, agora, { tipo: 'erro', texto: exception.message });
      return new Response(resposta.body, { status: 400, headers: resposta.headers });
    }
    throw exception;
  }
  return Response.redirect(`${new URL(request.url).origin}/painel/instalacao/${id}`, 303);
}
