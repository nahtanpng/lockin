/** Pinos em volta de um círculo de centro 160,160. `ate` devolve o raio externo, ou 0 para pular. */
export function pinos(n: number, de: number, ate: (i: number) => number): string {
  let d = '';
  for (let i = 0; i < n; i++) {
    const r = ate(i);
    if (!r) continue;
    const a = ((i + 0.5) / n) * Math.PI * 2 - Math.PI / 2;
    const c = Math.cos(a);
    const s = Math.sin(a);
    d += `M${(160 + c * de).toFixed(1)} ${(160 + s * de).toFixed(1)}L${(160 + c * r).toFixed(1)} ${(160 + s * r).toFixed(1)}`;
  }
  return d || 'M0 0';
}

export const barra = (i: number, base: number, altura: number) =>
  `M${(4 + i * 11.52).toFixed(1)} ${base}V${(base - altura).toFixed(1)}`;

/** As 30 barras da espera: cada minuto que passa vira um toco. */
export function barrasEspera(minutosPassados: number, altura = 220) {
  let resta = '';
  let foi = '';
  for (let i = 0; i < 30; i++) {
    const h = Math.max(0, Math.min(1, i + 1 - minutosPassados)) * altura;
    if (h > 8) resta += barra(i, altura, h);
    else foi += barra(i, altura, 8);
  }
  return { resta: resta || 'M0 0', foi: foi || 'M0 0' };
}

/** Régua de 24 horas da folha de horário, em blocos de meia hora. */
export function reguaDoDia(de: number, ate: number) {
  let dentro = '';
  let fora = '';
  for (let i = 0; i < 48; i++) {
    const n = i * 30 + 15;
    const ligado = de !== ate && (de < ate ? n >= de && n < ate : n >= de || n < ate);
    const x = (3.5 + i * 7.13).toFixed(1);
    if (ligado) dentro += `M${x} 48V0`;
    else fora += `M${x} 48v-6`;
  }
  return { dentro: dentro || 'M0 0', fora: fora || 'M0 0' };
}

export type Alca = 'de' | 'ate' | 'tudo';
type Faixa = { de: number; ate: number };

const DIA = 1440;
const PASSO = 15;
const volta = (m: number) => ((m % DIA) + DIA) % DIA;
const distancia = (a: number, b: number) => Math.min(volta(a - b), volta(b - a));

/** O que o dedo pegou na régua: uma ponta, se estiver perto dela, ou a faixa inteira. */
export function pegarAlca({ de, ate }: Faixa, minuto: number): Alca {
  const noDe = distancia(minuto, de);
  const noAte = distancia(minuto, ate);
  const ponta = noDe <= noAte ? 'de' : 'ate';
  const dentro = volta(minuto - de) < volta(ate - de);
  // Numa faixa curta, as pontas cedem espaço para o meio continuar alcançável.
  const alcance = dentro ? Math.min(75, volta(ate - de) / 3) : Infinity;
  return Math.min(noDe, noAte) <= alcance ? ponta : 'tudo';
}

/** Move a alça em `delta` minutos, de 15 em 15. As pontas nunca se encontram. */
export function arrastarFaixa(f: Faixa, alca: Alca, delta: number): Faixa {
  const mover = (m: number) => volta(Math.round((m + delta) / PASSO) * PASSO);
  if (alca === 'tudo') {
    const de = mover(f.de);
    return { de, ate: volta(de + volta(f.ate - f.de)) };
  }
  const fixo = alca === 'de' ? f.ate : f.de;
  // Quanto a ponta pode andar em cada sentido antes de encostar na outra.
  const frente = volta(fixo - f[alca]) - PASSO;
  const tras = PASSO - volta(f[alca] - fixo);
  const novo = volta(Math.round((f[alca] + Math.max(tras, Math.min(frente, delta))) / PASSO) * PASSO);
  return { ...f, [alca]: novo === fixo ? f[alca] : novo };
}

/** Minuto (1 a 60) apontado por um toque no mostrador, com `x` e `y` a partir do centro. */
export function minutoDoToque(x: number, y: number): number {
  const n = Math.round(((Math.atan2(y, x) + Math.PI / 2) / (Math.PI * 2)) * 60);
  return n <= 0 ? n + 60 : n;
}
