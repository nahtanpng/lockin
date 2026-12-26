import type { AppMedido, Espera, GrupoMedido, Horario } from '../../modules/lockin/src/LockinModule';

/** 95 → "1h35", 60 → "1h", 7 → "7 min". */
export function dur(minutos: number): string {
  const total = Math.round(minutos);
  const h = Math.floor(total / 60);
  const m = total % 60;
  if (!h) return `${m} min`;
  return m ? `${h}h${String(m).padStart(2, '0')}` : `${h}h`;
}

/** Contagem regressiva em "mm:ss", arredondada para cima. */
export function rel(ms: number): string {
  const s = Math.max(0, Math.ceil(ms / 1000));
  return `${String(Math.floor(s / 60)).padStart(2, '0')}:${String(s % 60).padStart(2, '0')}`;
}

export const minutosAcima = (ms: number) => Math.ceil(ms / 60_000);

export function hora(minuto: number): string {
  const m = minuto % 60;
  return `${Math.floor(minuto / 60)}h${m ? String(m).padStart(2, '0') : ''}`;
}

export const relogio = (minuto: number) =>
  `${String(Math.floor(minuto / 60)).padStart(2, '0')}:${String(minuto % 60).padStart(2, '0')}`;

export const faixa = (h: Horario) => `${hora(h.de)} às ${hora(h.ate)}`;

export const DIAS_CURTOS = ['dom', 'seg', 'ter', 'qua', 'qui', 'sex', 'sáb'];

export function diasTxt(dias: number[]): string {
  const chave = [...dias].sort().join('');
  if (chave === '0123456') return 'Todos os dias';
  if (chave === '12345') return 'Seg a sex';
  if (chave === '06') return 'Fim de semana';
  return [1, 2, 3, 4, 5, 6, 0].filter((d) => dias.includes(d)).map((d) => DIAS_CURTOS[d]).join(', ');
}

/** YouTube → Yt, Google Fotos → Gf, Reddit → Re. */
export function sigla(nome: string): string {
  const [a = '', ...resto] = [...nome.replace(/[^\p{L}\p{N}\s]/gu, '').trim()];
  const segunda = resto.find((c, i) => (/\p{Lu}/u.test(c) && /\p{Ll}/u.test(resto[i - 1] ?? a)) || resto[i - 1] === ' ');
  return a.toUpperCase() + (segunda ?? resto[0] ?? '').toLowerCase();
}

export function situacao(a: AppMedido, livreMs: number | null): string {
  if (a.barradoPeloGrupo) return `Bloqueado pelo grupo ${a.grupo}`;
  if (livreMs !== null && livreMs > 0) return `Livre por mais ${minutosAcima(livreMs)} min`;
  if (a.regra === 'BLOQUEADO') return 'Bloqueado';
  if (a.limiteAtingido) return `Limite de ${dur(a.lim)} atingido`;
  if (a.horarioAte !== null) return `Bloqueado até ${hora(a.horarioAte)}`;
  const n = a.horarios.length;
  if (a.regra === 'LIMITE') return `Limite de ${dur(a.lim)}${n ? ` e ${n} ${n > 1 ? 'horários' : 'horário'}` : ''}`;
  if (n) return n > 1 ? `Bloqueado em ${n} horários` : `Bloqueado ${faixa(a.horarios[0]!)}`;
  if (a.grupo) return `No grupo ${a.grupo}`;
  return a.fixo ? 'Sempre aberto' : 'Sem limite';
}

/** Frases da tela de espera, conforme o que foi pedido. */
export function textosEspera(e: Espera, app: AppMedido | undefined) {
  const membros = app && 'membros' in app ? (app as GrupoMedido).membros.length : 0;
  const ehApp = e.id !== 'tudo' && e.id !== 'foco';
  const sobe = ehApp && e.para.regra === 'LIMITE';
  const saem = e.para.tirar?.length ?? 0;
  const horario = ehApp && !e.para.regra && !saem;
  let acao = `Liberar ${e.nome}`;
  if (e.id === 'tudo') acao = 'Desligar a proteção';
  else if (e.id === 'foco') acao = 'Encerrar o timer';
  else if (saem) acao = saem === membros ? `Apagar o grupo ${e.nome}` : `Tirar ${saem} ${saem === 1 ? 'app' : 'apps'} do grupo ${e.nome}`;
  else if (sobe) acao = `Mudar ${e.nome} para ${dur(e.para.lim ?? 0)} por dia`;
  else if (horario && !e.daTela) acao = `Mudar horários de ${e.nome}`;
  else if (app?.horarios.length && !horario && !e.para.horarios) acao = `Tirar o limite de ${e.nome}`;

  let manter = 'continuar bloqueado';
  if (e.id === 'tudo') manter = 'manter a proteção';
  else if (e.id === 'foco') manter = 'seguir no timer';
  else if (saem) manter = 'manter o grupo';
  else if (horario) manter = 'manter o horário';
  else if (app && app.regra !== 'BLOQUEADO') manter = 'manter as regras';

  let liberar = acao;
  if (horario) liberar = e.daTela ? 'Remover este horário' : acao;
  else if (ehApp && !sobe && !saem) liberar = 'Liberar sem prazo';

  return {
    acao,
    cancelar: `Cancelar e ${manter}`,
    manter: manter[0]!.toUpperCase() + manter.slice(1),
    quinze: e.id === 'tudo' ? 'Pausar por 15 min' : 'Liberar por 15 min',
    liberar,
  };
}

/** Para buscar sem ligar para acento e maiúscula. */
export const simples = (s: string) => s.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase();

/** Linha da sequência em Hoje. */
export function textoSequencia(dias: number, passouDaMeta: boolean): string {
  if (dias) return `${dias} ${dias === 1 ? 'dia' : 'dias seguidos'} na meta`;
  return passouDaMeta ? 'Meta de hoje passada. Amanhã recomeça.' : 'Fique na meta hoje e comece uma sequência';
}

/** "2h10 a menos que na semana passada, até ontem." */
export function textoDiferenca(diferenca: number | null, encerrados: number): string {
  if (diferenca === null) return 'Ainda sem comparação com a semana anterior.';
  const ate = encerrados < 7 ? ', contando até ontem' : '';
  if (!diferenca) return `Igual à semana anterior${ate}.`;
  return `${dur(Math.abs(diferenca))} a ${diferenca < 0 ? 'menos' : 'mais'} que na semana anterior${ate}.`;
}
