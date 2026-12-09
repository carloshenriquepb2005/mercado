import type { Evento, Instalacao, UsoDiario } from './tipos';

export class Repositorio {
  constructor(private readonly db: D1Database) {}

  porMaquina(fingerprint: string): Promise<Instalacao | null> {
    return this.db.prepare('SELECT * FROM instalacoes WHERE fingerprint_hash = ?').bind(fingerprint)
      .first<Instalacao>();
  }

  porCnpj(cnpj: string): Promise<Instalacao | null> {
    return this.db.prepare('SELECT * FROM instalacoes WHERE cnpj = ?').bind(cnpj).first<Instalacao>();
  }

  porId(id: number): Promise<Instalacao | null> {
    return this.db.prepare('SELECT * FROM instalacoes WHERE id = ?').bind(id).first<Instalacao>();
  }

  async listar(): Promise<Instalacao[]> {
    const { results } = await this.db.prepare('SELECT * FROM instalacoes ORDER BY criado_em DESC')
      .all<Instalacao>();
    return results;
  }

  async criar(cnpj: string, email: string, fingerprint: string, versao: string | null, agora: number,
    expiraEm: number): Promise<Instalacao> {
    const criada = await this.db.prepare(
      `INSERT INTO instalacoes (cnpj, fingerprint_hash, email, tipo, situacao, inicio_teste, expira_em,
         versao_app, ultimo_contato, criado_em)
       VALUES (?, ?, ?, 'TESTE', 'ATIVA', ?, ?, ?, ?, ?) RETURNING *`)
      .bind(cnpj, fingerprint, email, agora, expiraEm, versao, agora, agora).first<Instalacao>();
    return criada as Instalacao;
  }

  /** Atualiza somente as colunas informadas e devolve a linha atualizada. */
  async atualizar(id: number, campos: Partial<Omit<Instalacao, 'id'>>): Promise<Instalacao> {
    const nomes = Object.keys(campos);
    const atualizada = await this.db.prepare(
      `UPDATE instalacoes SET ${nomes.map((nome) => `${nome} = ?`).join(', ')} WHERE id = ? RETURNING *`)
      .bind(...Object.values(campos), id).first<Instalacao>();
    return atualizada as Instalacao;
  }

  async registrarEvento(instalacaoId: number | null, agora: number, autor: string, acao: string,
    detalhe: string | null = null): Promise<void> {
    await this.db.prepare(
      'INSERT INTO eventos (instalacao_id, data_hora, autor, acao, detalhe) VALUES (?, ?, ?, ?, ?)')
      .bind(instalacaoId, agora, autor, acao, detalhe).run();
  }

  /** Reenviar o mesmo dia é inofensivo: vale o maior total já informado. */
  async registrarUso(instalacaoId: number, usos: Pick<UsoDiario, 'dia' | 'logins'>[]): Promise<void> {
    if (usos.length === 0) return;
    const comando = this.db.prepare(
      `INSERT INTO uso_diario (instalacao_id, dia, logins) VALUES (?, ?, ?)
       ON CONFLICT (instalacao_id, dia) DO UPDATE SET logins = MAX(logins, excluded.logins)`);
    await this.db.batch(usos.map(({ dia, logins }) => comando.bind(instalacaoId, dia, logins)));
  }

  /** Uso a partir do dia informado, de uma instalação ou (null) de todas. */
  async usoDesde(dia: string, instalacaoId: number | null = null): Promise<UsoDiario[]> {
    const { results } = await this.db.prepare(
      'SELECT * FROM uso_diario WHERE dia >= ?1 AND (?2 IS NULL OR instalacao_id = ?2)')
      .bind(dia, instalacaoId).all<UsoDiario>();
    return results;
  }

  /** Instalações que já informaram uso alguma vez (as demais têm app anterior à contagem de logins). */
  async instalacoesComUso(): Promise<Set<number>> {
    const { results } = await this.db.prepare('SELECT DISTINCT instalacao_id FROM uso_diario')
      .all<{ instalacao_id: number }>();
    return new Set(results.map((linha) => linha.instalacao_id));
  }

  async eventos(instalacaoId: number, limite = 50): Promise<Evento[]> {
    const { results } = await this.db.prepare(
      'SELECT * FROM eventos WHERE instalacao_id = ? ORDER BY data_hora DESC, id DESC LIMIT ?')
      .bind(instalacaoId, limite).all<Evento>();
    return results;
  }

  /** Uma página do histórico, do mais recente ao mais antigo; de/até em segundos, inclusivos, ou null. */
  async historico(instalacaoId: number, de: number | null, ate: number | null, limite: number,
    deslocamento: number): Promise<{ eventos: Evento[]; total: number }> {
    const filtro = 'instalacao_id = ?3 AND (?1 IS NULL OR data_hora >= ?1) AND (?2 IS NULL OR data_hora <= ?2)';
    const contagem = await this.db.prepare(`SELECT COUNT(*) AS total FROM eventos WHERE ${filtro}`)
      .bind(de, ate, instalacaoId).first<{ total: number }>();
    const { results } = await this.db.prepare(
      `SELECT * FROM eventos WHERE ${filtro} ORDER BY data_hora DESC, id DESC LIMIT ?4 OFFSET ?5`)
      .bind(de, ate, instalacaoId, limite, deslocamento).all<Evento>();
    return { eventos: results, total: contagem?.total ?? 0 };
  }
}
