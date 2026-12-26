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

/** Minuto (1 a 60) apontado por um toque no mostrador, com `x` e `y` a partir do centro. */
export function minutoDoToque(x: number, y: number): number {
  const n = Math.round(((Math.atan2(y, x) + Math.PI / 2) / (Math.PI * 2)) * 60);
  return n <= 0 ? n + 60 : n;
}
