import { Repositorio } from './repositorio';
import {
  DIA, DIAS_ALUGUEL, DIAS_TESTE, ErroNegocio, estenderAte, EVENTOS_POR_PAGINA, filtroHistorico, fimDoDia, formatarCnpj,
  liberarMaquina, reiniciarTeste, resumir, reverterLiberacao, terminoTeste, type FiltroHistorico, type Resumo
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
  TESTE_REINICIADO: 'Teste grátis reiniciado'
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

const ESTILO = `
:root{--fundo:#f4f6fb;--cartao:#fff;--texto:#14213d;--suave:#5b6478;--borda:#e1e6f0;--marca:#1f5eff;
--ok:#0f7b4f;--ok-fundo:#e5f6ee;--alerta:#9a5b00;--alerta-fundo:#fff3dc;--erro:#b42318;--erro-fundo:#fdeceb}
*{box-sizing:border-box}body{margin:0;background:var(--fundo);color:var(--texto);
font:15px/1.5 system-ui,-apple-system,"Segoe UI",Roboto,sans-serif}
header{background:var(--texto);color:#fff;padding:14px 20px}header a{color:#fff;text-decoration:none;font-weight:700}
main{max-width:1100px;margin:0 auto;padding:20px}h1{font-size:22px;margin:0 0 4px}h2{font-size:16px;margin:0 0 12px}
.sub{color:var(--suave);margin:0 0 20px}
.cards{display:grid;grid-template-columns:repeat(auto-fit,minmax(150px,1fr));gap:12px;margin-bottom:20px}
.card,.bloco{background:var(--cartao);border:1px solid var(--borda);border-radius:12px;padding:14px 16px}
.card strong{display:block;font-size:26px}.card span{color:var(--suave);font-size:13px}
.bloco{margin-bottom:16px}table{width:100%;border-collapse:collapse;background:var(--cartao)}
.tabela{overflow-x:auto;border:1px solid var(--borda);border-radius:12px}
th,td{padding:10px 12px;text-align:left;border-bottom:1px solid var(--borda);white-space:nowrap}
th{font-size:12px;text-transform:uppercase;letter-spacing:.04em;color:var(--suave);background:#fafbfe}
tr:last-child td{border-bottom:0}td a{color:var(--marca);font-weight:600;text-decoration:none}
.selo{display:inline-block;padding:2px 10px;border-radius:999px;font-size:12px;font-weight:700}
.selo.ok{background:var(--ok-fundo);color:var(--ok)}.selo.alerta{background:var(--alerta-fundo);color:var(--alerta)}
.selo.erro{background:var(--erro-fundo);color:var(--erro)}.sem-contato{color:var(--erro);font-weight:700}
dl{display:grid;grid-template-columns:max-content 1fr;gap:6px 16px;margin:0}dt{color:var(--suave)}dd{margin:0}
.acoes{display:grid;grid-template-columns:repeat(auto-fit,minmax(240px,1fr));gap:12px}
form{display:flex;flex-wrap:wrap;gap:8px;align-items:center;margin:0}
input{padding:8px 10px;border:1px solid var(--borda);border-radius:8px;font:inherit;min-width:0;flex:1}
button{padding:8px 14px;border:0;border-radius:8px;background:var(--marca);color:#fff;font:inherit;font-weight:600;cursor:pointer}
button.perigo{background:var(--erro)}button.neutro{background:var(--suave)}
a.botao{display:inline-block;padding:8px 14px;border-radius:8px;background:var(--suave);color:#fff;font-weight:600;
text-decoration:none}a.cancelar{color:var(--suave);font-weight:600;margin-left:8px}
input[type=date]{flex:0 1 170px}.filtro{margin-bottom:12px}.filtro label{color:var(--suave);font-size:13px}
.paginacao{display:flex;justify-content:space-between;align-items:center;gap:12px;margin-top:12px;font-size:14px}
.paginacao a{color:var(--marca);font-weight:600;text-decoration:none}.paginacao .vazio{visibility:hidden}
.atencao{border-color:#f2c48d;background:var(--alerta-fundo)}.atencao li{margin:6px 0}
.dica{color:var(--suave);font-size:13px;margin:6px 0 0}.aviso{padding:10px 14px;border-radius:10px;margin-bottom:16px}
.aviso.erro{background:var(--erro-fundo);color:var(--erro)}.aviso.ok{background:var(--ok-fundo);color:var(--ok)}
ul.eventos{list-style:none;margin:0;padding:0}ul.eventos li{padding:8px 0;border-bottom:1px solid var(--borda)}
ul.eventos li:last-child{border-bottom:0}ul.eventos small{color:var(--suave)}
`;

function pagina(titulo: string, corpo: string): Response {
  const html = `<!DOCTYPE html><html lang="pt-BR"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1"><meta name="robots" content="noindex">
<title>${escapar(titulo)} · Licenças</title><style>${ESTILO}</style></head>
<body><header><a href="/painel">Licenças · App de Precificação</a></header><main>${corpo}</main></body></html>`;
  return new Response(html, {
    headers: {
      'Content-Type': 'text/html; charset=utf-8',
      'Cache-Control': 'no-store',
      'Content-Security-Policy': "default-src 'none'; style-src 'unsafe-inline'; form-action 'self'",
      'X-Frame-Options': 'DENY'
    }
  });
}

function selo(resumo: Resumo): string {
  return `<span class="selo ${resumo.classe}">${escapar(resumo.rotulo)}</span>`;
}

export async function paginaLista(env: Env, agora: number): Promise<Response> {
  const instalacoes = await new Repositorio(env.DB).listar();
  const resumos = instalacoes.map((instalacao) => ({ instalacao, resumo: resumir(instalacao, agora) }));
  const contar = (filtro: (resumo: Resumo) => boolean): number => resumos.filter(({ resumo }) => filtro(resumo)).length;

  const linhas = resumos.map(({ instalacao, resumo }) => `<tr>
<td><a href="/painel/instalacao/${instalacao.id}">${escapar(instalacao.nome_mercado ?? 'Sem nome')}</a></td>
<td>${escapar(formatarCnpj(instalacao.cnpj))}</td><td>${selo(resumo)}</td>
<td>${escapar(prazo(resumo, instalacao))}</td>
<td${resumo.semContato ? ' class="sem-contato"' : ''}>${escapar(relativo(instalacao.ultimo_contato, agora))}</td>
<td>${escapar(instalacao.versao_app ?? '—')}</td></tr>`).join('');

  return pagina('Mercados', `<h1>Mercados</h1>
<p class="sub">Cada mercado confirma a licença a cada 6 horas. Mudanças feitas aqui chegam ao mercado nessa
confirmação, ou na hora se alguém tocar em "Verificar agora" na tela de licença do app.</p>
<section class="cards">
<div class="card"><strong>${instalacoes.length}</strong><span>Instalações</span></div>
<div class="card"><strong>${contar((r) => r.rotulo === 'Teste ativo')}</strong><span>Em teste</span></div>
<div class="card"><strong>${contar((r) => r.rotulo === 'Teste ativo' && r.classe === 'alerta')}</strong><span>Teste acabando (≤ 7 dias)</span></div>
<div class="card"><strong>${contar((r) => r.rotulo === 'Pago')}</strong><span>Pagos</span></div>
<div class="card"><strong>${contar((r) => r.semContato)}</strong><span>Sem contato há mais de 24 h</span></div>
</section>
${instalacoes.length === 0
    ? '<div class="bloco">Nenhum mercado ativou o teste ainda.</div>'
    : `<div class="tabela"><table><thead><tr><th>Mercado</th><th>CNPJ</th><th>Situação</th><th>Prazo</th>
<th>Último contato</th><th>Versão</th></tr></thead><tbody>${linhas}</tbody></table></div>`}`);
}

function evento(item: Evento): string {
  return `<li><strong>${escapar(ROTULOS_EVENTO[item.acao] ?? item.acao)}</strong>${item.detalhe ? ` · ${escapar(item.detalhe)}` : ''}
<br><small>${escapar(dataHora(item.data_hora))} · ${escapar(item.autor)}</small></li>`;
}

function formulario(id: number, acao: string, conteudo: string, botao: string, classe = ''): string {
  return `<form method="post" action="/painel/instalacao/${id}/${acao}">${conteudo}
<button type="submit"${classe ? ` class="${classe}"` : ''}>${botao}</button></form>`;
}

type Aviso = { tipo: 'ok' | 'erro'; texto: string };

const SEM_FILTRO: FiltroHistorico = { deTexto: '', ateTexto: '', de: null, ate: null, pagina: 1 };

function linkHistorico(id: number, filtro: FiltroHistorico, pagina: number): string {
  const parametros = new URLSearchParams();
  if (filtro.deTexto) parametros.set('de', filtro.deTexto);
  if (filtro.ateTexto) parametros.set('ate', filtro.ateTexto);
  if (pagina > 1) parametros.set('pagina', String(pagina));
  const consulta = parametros.toString();
  return escapar(`/painel/instalacao/${id}${consulta ? `?${consulta}` : ''}#historico`);
}

async function historico(repositorio: Repositorio, id: number, filtro: FiltroHistorico): Promise<string> {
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
<label>De <input type="date" name="de" value="${escapar(filtro.deTexto)}"></label>
<label>Até <input type="date" name="ate" value="${escapar(filtro.ateTexto)}"></label>
<button type="submit">Filtrar</button>
${filtrado ? `<a class="cancelar" href="/painel/instalacao/${id}#historico">Limpar filtro</a>` : ''}</form>`;

  const lista = eventos.length === 0
    ? `<p class="dica">${filtrado ? 'Nenhum evento no período.' : 'Sem eventos.'}</p>`
    : `<ul class="eventos">${eventos.map(evento).join('')}</ul>`;

  const anterior = pagina > 1
    ? `<a href="${linkHistorico(id, filtro, pagina - 1)}">← Mais recentes</a>` : '<span class="vazio">←</span>';
  const proxima = pagina < totalPaginas
    ? `<a href="${linkHistorico(id, filtro, pagina + 1)}">Mais antigos →</a>` : '<span class="vazio">→</span>';
  const paginacao = total === 0 ? '' : `<nav class="paginacao" aria-label="Páginas do histórico">${anterior}
<span>Página ${pagina} de ${totalPaginas} · ${total} ${total === 1 ? 'evento' : 'eventos'}</span>${proxima}</nav>`;

  return `<section class="bloco" id="historico"><h2>Histórico</h2>${formularioFiltro}${lista}${paginacao}</section>`;
}

function blocoMaquina(id: number, instalacao: Instalacao): string {
  if (instalacao.fingerprint_hash !== null) {
    return `<p>Vinculada ao computador <code>${escapar(instalacao.fingerprint_hash.slice(0, 16))}…</code></p>
<a class="botao" href="/painel/instalacao/${id}/liberar-maquina">Liberar troca de máquina…</a>
<p class="dica">Use somente quando o mercado trocar de computador ou formatar o Windows. Antes de liberar, você verá
as consequências.</p>`;
  }
  if (instalacao.fingerprint_anterior !== null) {
    return `<p>Liberada para vincular uma nova máquina. A próxima ativação com este CNPJ fica com a licença.</p>
${formulario(id, 'reverter-liberacao', '', 'Reverter liberação', 'neutro')}
<p class="dica">Devolve a licença ao computador anterior (<code>${escapar(instalacao.fingerprint_anterior.slice(0, 16))}…</code>).
Disponível até um computador novo ser vinculado. Depois de reverter, o mercado toca em "Verificar agora" no app.</p>`;
  }
  return `<p>Liberada para vincular uma nova máquina. A próxima ativação com este CNPJ fica com a licença.</p>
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

  return pagina(titulo, `<p><a href="/painel">← Todos os mercados</a></p>
<h1>${escapar(titulo)} ${selo(resumo)}</h1><p class="sub">CNPJ ${escapar(formatarCnpj(instalacao.cnpj))}</p>
${aviso ? `<div class="aviso ${aviso.tipo}">${escapar(aviso.texto)}</div>` : ''}
<section class="bloco"><dl>
<dt>Tipo</dt><dd>${instalacao.tipo === 'TESTE' ? 'Teste grátis' : 'Licença paga'}</dd>
<dt>Prazo</dt><dd>${escapar(prazo(resumo, instalacao))}</dd>
<dt>Início do teste</dt><dd>${escapar(dataHora(instalacao.inicio_teste))}</dd>
<dt>Último contato</dt><dd${resumo.semContato ? ' class="sem-contato"' : ''}>${escapar(relativo(instalacao.ultimo_contato, agora))} (${escapar(dataHora(instalacao.ultimo_contato))})</dd>
<dt>Versão do app</dt><dd>${escapar(instalacao.versao_app ?? '—')}</dd>
<dt>E-mail</dt><dd>${escapar(instalacao.email)}</dd>
</dl></section>
<section class="bloco"><h2>Ações</h2><div class="acoes">
<div>${formulario(id, 'nome', `<input name="nome" maxlength="60" placeholder="Nome do mercado" value="${escapar(instalacao.nome_mercado ?? '')}" aria-label="Nome do mercado">`, 'Salvar nome')}</div>
<div>${formulario(id, 'estender', '<input name="dias" type="number" min="1" max="365" value="15" aria-label="Dias">', 'Estender prazo')}
<p class="dica">Conta a partir do término atual ou de hoje, o que for mais tarde.</p></div>
<div>${formulario(id, 'pagar', '<input name="expiraEm" type="date" aria-label="Válida até">', 'Marcar como paga')}
<p class="dica">Deixe a data vazia para uma licença sem término.</p></div>
<div>${instalacao.situacao === 'REVOGADA'
    ? formulario(id, 'desbloquear', '', 'Desbloquear')
    : formulario(id, 'bloquear', '', 'Bloquear licença', 'perigo')}
<p class="dica">Bloquear trava o app do mercado na próxima confirmação.</p></div>
</div></section>
<section class="bloco"><h2>Teste grátis</h2><div class="acoes">
<div>${formulario(id, 'teste', '<input name="expiraEm" type="date" required aria-label="Teste até">', 'Definir teste até')}
<p class="dica">O mercado fica em teste até o fim do dia escolhido. Também converte uma licença paga de volta em teste.</p></div>
<div>${formulario(id, 'reiniciar-teste', '', `Reiniciar teste de ${DIAS_TESTE} dias`, 'neutro')}
<p class="dica">Novo período de ${DIAS_TESTE} dias a partir de agora; o início do teste passa a ser hoje.</p></div>
</div></section>
<section class="bloco"><h2>Máquina</h2>${blocoMaquina(id, instalacao)}</section>
${await historico(repositorio, id, filtro)}`);
}

/** Página de confirmação da liberação de troca de máquina, com as consequências. */
export async function paginaConfirmarLiberacao(env: Env, id: number, agora: number): Promise<Response> {
  const instalacao = await new Repositorio(env.DB).porId(id);
  if (!instalacao) return new Response('Instalação não encontrada.', { status: 404 });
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

  return pagina('Liberar troca de máquina', `<p><a href="/painel/instalacao/${id}">← Voltar para ${escapar(titulo)}</a></p>
<h1>Liberar a troca de máquina?</h1><p class="sub">${escapar(titulo)} · CNPJ ${escapar(formatarCnpj(instalacao.cnpj))}</p>
<section class="bloco atencao"><h2>O que acontece</h2><ul>
<li>O computador atual é <strong>desvinculado</strong>: ele deixa de conseguir confirmar a licença, e o botão
"Verificar agora" do app passa a falhar nele.</li>
<li>${quandoBloqueia}</li>
<li>A <strong>próxima ativação com este CNPJ</strong>, em qualquer computador, fica com a licença, mantendo o tipo e o
prazo atuais (${escapar(instalacao.tipo === 'TESTE' ? 'teste grátis' : 'licença paga')} · ${escapar(prazo(resumo, instalacao))}).</li>
<li>Enquanto nenhum computador novo for vinculado, dá para <strong>reverter</strong> a liberação na página do mercado.</li>
</ul><p class="dica">Use somente quando o mercado avisar que trocou de computador ou formatou o Windows. Reinstalar a
API ou trocar celulares não exige liberação.</p></section>
<form method="post" action="/painel/instalacao/${id}/liberar-maquina"><input type="hidden" name="confirmar" value="sim">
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
