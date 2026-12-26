import { useEffect, useState, useSyncExternalStore } from 'react';
import { AppState } from 'react-native';
import { router } from 'expo-router';
import { Uniwind } from 'uniwind';
import Lockin, { type AppMedido, type Mudanca, type Painel, type Resultado, type Semana } from '../../modules/lockin/src/LockinModule';

export type { AppMedido, Espera, GrupoMedido, Horario, Mudanca, NomeRegra, Painel, Permissao, Semana } from '../../modules/lockin/src/LockinModule';
export { Lockin };

/** Tudo o que pode ter regra: apps e grupos. */
export const alvos = (p: Painel): AppMedido[] => [...p.grupos, ...p.apps];

/** O que o nativo respondeu e quando, para as contagens andarem na tela entre uma leitura e outra. */
type Foto = { painel: Painel; em: number };

let foto: Foto | null = null;
let icones: Record<string, string> = {};
let appsDosIcones = '';
let aviso: string | null = null;
let limparAviso: ReturnType<typeof setTimeout> | undefined;
let proximaLeitura: ReturnType<typeof setTimeout> | undefined;
let pedido = 0;
const ouvintes = new Set<() => void>();
const assinar = (f: () => void) => {
  ouvintes.add(f);
  return () => ouvintes.delete(f);
};
const publicar = () => ouvintes.forEach((f) => f());

export async function atualizar(): Promise<Painel> {
  const meu = ++pedido;
  const painel: Painel = JSON.parse(await Lockin.painel());
  // Uma leitura mais nova já chegou ou está a caminho: não volta no tempo.
  if (meu !== pedido) return painel;
  if (painel.tema !== foto?.painel.tema) Uniwind.setTheme(painel.tema === 'claro' ? 'light' : 'dark');
  foto = { painel, em: performance.now() };
  publicar();
  agendarLeitura(painel);
  carregarIcones(painel);
  return painel;
}

/** Relê os ícones só quando a lista de apps instalados muda. */
async function carregarIcones(p: Painel) {
  const lista = p.apps.map((a) => a.id).join();
  if (lista === appsDosIcones) return;
  appsDosIcones = lista;
  icones = await Lockin.icones();
  publicar();
}

export const useIcone = (app: string): string | undefined => useSyncExternalStore(assinar, () => icones[app]);

/** Relê quando a próxima contagem acabar, e ao menos a cada 30 s para o uso do dia andar. */
function agendarLeitura(p: Painel) {
  clearTimeout(proximaLeitura);
  if (AppState.currentState !== 'active') return;
  const contagens = [p.focoMs, p.pausaMs, p.espera && 1_800_000 - p.espera.passouMs, ...alvos(p).map((a) => a.livreMs)]
    .filter((ms): ms is number => ms !== null && ms > 0);
  proximaLeitura = setTimeout(atualizar, Math.min(30_000, ...contagens.map((ms) => ms / p.fator + 100)));
}

export function avisar(texto: string) {
  clearTimeout(limparAviso);
  aviso = texto;
  publicar();
  limparAviso = setTimeout(() => {
    aviso = null;
    publicar();
  }, 2800);
}

/** Liga as telas ao nativo. Usado uma vez, na raiz. */
export function useConexao() {
  useEffect(() => {
    atualizar();
    const mudou = Lockin.addListener('mudou', ({ avisos }) => {
      if (avisos.length) avisar(avisos[avisos.length - 1]!);
      atualizar();
    });
    const estado = AppState.addEventListener('change', (s) => {
      if (s === 'active') atualizar();
      else clearTimeout(proximaLeitura);
    });
    return () => {
      mudou.remove();
      estado.remove();
    };
  }, []);
}

export const usePainelOuNulo = () => useSyncExternalStore(assinar, () => foto?.painel ?? null);

/** Só para telas, que a raiz monta depois da primeira leitura. */
export function usePainel(): Painel {
  const p = usePainelOuNulo();
  if (!p) throw new Error('Tela montada antes da primeira leitura');
  return p;
}

export const useAviso = () => useSyncExternalStore(assinar, () => aviso);

/** Milissegundos passados desde a última leitura, já no ritmo do nativo. Anda só se `ligado`. */
export function usePassou(ligado: boolean): number {
  const f = useSyncExternalStore(assinar, () => foto);
  const [agora, setAgora] = useState(() => performance.now());
  useEffect(() => {
    if (!ligado) return;
    const i = setInterval(() => setAgora(performance.now()), 250);
    return () => clearInterval(i);
  }, [ligado]);
  return ligado && f ? Math.max(0, agora - f.em) * f.painel.fator : 0;
}

/** Mostra o resultado de um comando: vai para a espera, avisa que há outra ou confirma. */
export async function concluir(r: Resultado, confirmacao?: string): Promise<boolean> {
  await atualizar();
  if (r === 'ESPERA') router.push('/espera');
  else if (r === 'OCUPADA') avisar('Uma espera por vez. Cancele a atual para trocar.');
  else if (r === 'APLICADA' && confirmacao) avisar(confirmacao);
  return r === 'APLICADA' || r === 'ESPERA';
}

export const mudar = (app: string, m: Mudanca, confirmacao?: string) =>
  concluir(Lockin.mudar(app, JSON.stringify(m)), confirmacao);

export const afrouxa = (app: string, m: Mudanca) => Lockin.afrouxa(app, JSON.stringify(m));

/** Resumo da semana, relido a cada mudança do painel. Nulo enquanto carrega. */
export function useSemana(atras: number): Semana | null {
  const painel = usePainel();
  const [lida, setLida] = useState<{ atras: number; semana: Semana } | null>(null);
  useEffect(() => {
    let vale = true;
    Lockin.semana(atras).then((s) => { if (vale) setLida({ atras, semana: JSON.parse(s) }); });
    return () => { vale = false; };
  }, [atras, painel]);
  return lida?.atras === atras ? lida.semana : null;
}

export const faltaPermissao = (p: Painel) => !p.permissoes.acessibilidade || !p.permissoes.uso;
