import { describe, expect, it } from 'vitest';
import type { AppMedido, Espera } from '../../modules/lockin/src/LockinModule';
import { diasTxt, dur, faixa, rel, sigla, situacao, textoDiferenca, textosEspera } from './formato';
import { arrastarFaixa, barrasEspera, minutoDoToque, pegarAlca, pinos, reguaDoDia } from './geometria';

const app = (x: Partial<AppMedido> = {}): AppMedido => ({
  id: 'x', nome: 'X', fixo: false, regra: 'LIVRE', lim: 30, horarios: [], uso: 0, semana: [],
  barrado: false, limiteAtingido: false, horarioAte: null, livreMs: null, grupo: null, barradoPeloGrupo: false, ...x,
});
const espera = (x: Partial<Espera> = {}): Espera => ({
  id: 'x', nome: 'X', para: { regra: 'LIVRE' }, daTela: false, passouMs: 0, podeQuinze: true, ...x,
});
const h = { de: 540, ate: 720, dias: [1, 2, 3, 4, 5] };
const conta = (d: string) => (d.match(/M/g) ?? []).length;

describe('formato', () => {
  it('durações e contagens', () => {
    expect([0, 7, 60, 65, 59.6].map(dur)).toEqual(['0 min', '7 min', '1h', '1h05', '1h']);
    expect([1_800_000, 1_799_001, 1_000, -5].map(rel)).toEqual(['30:00', '30:00', '00:01', '00:00']);
  });
  it('horários e dias', () => {
    expect(faixa({ de: 1320, ate: 450, dias: [0] })).toBe('22h às 7h30');
    expect([[0, 1, 2, 3, 4, 5, 6], [5, 4, 3, 2, 1], [6, 0], [0, 1, 6]].map(diasTxt))
      .toEqual(['Todos os dias', 'Seg a sex', 'Fim de semana', 'seg, sáb, dom']);
  });
  it('siglas como no design', () => {
    expect(['WhatsApp', 'YouTube', 'X', 'Reddit', 'TikTok', 'Google Fotos', '99', ''].map(sigla))
      .toEqual(['Wa', 'Yt', 'X', 'Re', 'Tt', 'Gf', '99', '']);
  });
  it('situação do app', () => {
    expect(situacao(app(), null)).toBe('Sem limite');
    expect(situacao(app({ fixo: true }), null)).toBe('Sempre aberto');
    expect(situacao(app({ regra: 'BLOQUEADO' }), 61_000)).toBe('Livre por mais 2 min');
    expect(situacao(app({ regra: 'LIMITE', horarios: [h, h] }), null)).toBe('Limite de 30 min e 2 horários');
    expect(situacao(app({ regra: 'LIMITE', limiteAtingido: true, horarioAte: 720 }), null)).toBe('Limite de 30 min atingido');
    expect(situacao(app({ horarios: [h], horarioAte: 720 }), null)).toBe('Bloqueado até 12h');
    expect(situacao(app({ horarios: [h] }), null)).toBe('Bloqueado 9h às 12h');
  });
  it('grupos', () => {
    expect(situacao(app({ grupo: 'Redes' }), null)).toBe('No grupo Redes');
    expect(situacao(app({ grupo: 'Redes', barradoPeloGrupo: true }), 61_000)).toBe('Bloqueado pelo grupo Redes');
    const g = Object.assign(app({ regra: 'LIMITE' }), { membros: ['a', 'b'] });
    expect(textosEspera(espera({ para: { tirar: ['a'] } }), g)).toMatchObject(
      { acao: 'Tirar 1 app do grupo X', manter: 'Manter o grupo', liberar: 'Tirar 1 app do grupo X' });
    expect(textosEspera(espera({ para: { tirar: ['a', 'b'] } }), g).acao).toBe('Apagar o grupo X');
  });
  it('comparação da semana', () => {
    expect(textoDiferenca(null, 0)).toBe('Ainda sem comparação com a semana anterior.');
    expect(textoDiferenca(-130, 3)).toBe('2h10 a menos que na semana anterior, contando até ontem.');
    expect(textoDiferenca(5, 7)).toBe('5 min a mais que na semana anterior.');
    expect(textoDiferenca(0, 7)).toBe('Igual à semana anterior.');
  });
  it('textos da espera', () => {
    expect(textosEspera(espera(), app({ regra: 'BLOQUEADO' }))).toMatchObject(
      { acao: 'Liberar X', cancelar: 'Cancelar e continuar bloqueado', liberar: 'Liberar sem prazo' });
    expect(textosEspera(espera({ para: { regra: 'LIMITE', lim: 75 } }), app({ regra: 'LIMITE' }))).toMatchObject(
      { acao: 'Mudar X para 1h15 por dia', manter: 'Manter as regras', liberar: 'Mudar X para 1h15 por dia' });
    expect(textosEspera(espera({ para: { horarios: [] }, daTela: true }), app({ horarios: [h] }))).toMatchObject(
      { acao: 'Liberar X', manter: 'Manter o horário', liberar: 'Remover este horário' });
    expect(textosEspera(espera({ id: 'tudo', para: {} }), undefined)).toMatchObject(
      { acao: 'Desligar a proteção', quinze: 'Pausar por 15 min', liberar: 'Desligar a proteção' });
  });
});

describe('geometria', () => {
  it('pinos', () => {
    expect(conta(pinos(96, 104, () => 108))).toBe(96);
    expect(pinos(4, 100, () => 0)).toBe('M0 0');
  });
  it('cada minuto da espera vira um toco', () => {
    expect(conta(barrasEspera(0).resta)).toBe(30);
    const meio = barrasEspera(10);
    expect([conta(meio.resta), conta(meio.foi)]).toEqual([20, 10]);
    expect(barrasEspera(30).resta).toBe('M0 0');
  });
  it('régua do dia, inclusive virando a noite', () => {
    expect(conta(reguaDoDia(540, 720).dentro)).toBe(6);
    expect(conta(reguaDoDia(1320, 420).dentro)).toBe(18);
    expect(reguaDoDia(60, 60).dentro).toBe('M0 0');
  });
  it('régua: pega a ponta perto do dedo ou a faixa inteira', () => {
    const tarde = { de: 840, ate: 1020 };
    expect([850, 1010, 930, 600, 1200].map((m) => pegarAlca(tarde, m))).toEqual(['de', 'ate', 'tudo', 'de', 'ate']);
    const noite = { de: 1320, ate: 420 };
    expect([1330, 410, 60, 500].map((m) => pegarAlca(noite, m))).toEqual(['de', 'ate', 'tudo', 'ate']);
    expect(pegarAlca({ de: 600, ate: 660 }, 630)).toBe('tudo');
  });
  it('régua: arrastar anda de 15 em 15, dá a volta na meia-noite e não cruza as pontas', () => {
    const f = { de: 840, ate: 1020 };
    expect(arrastarFaixa(f, 'de', -52)).toEqual({ de: 795, ate: 1020 });
    expect(arrastarFaixa(f, 'ate', 480)).toEqual({ de: 840, ate: 60 });
    expect(arrastarFaixa(f, 'tudo', 600)).toEqual({ de: 0, ate: 180 });
    expect(arrastarFaixa(f, 'de', 400)).toEqual({ de: 1005, ate: 1020 });
    expect(arrastarFaixa(f, 'ate', -400)).toEqual({ de: 840, ate: 855 });
    expect(arrastarFaixa({ de: 1320, ate: 420 }, 'tudo', -60)).toEqual({ de: 1260, ate: 360 });
  });
  it('toque no mostrador', () => {
    expect([[0, -1], [1, 0], [0, 1], [-1, 0]].map(([x, y]) => minutoDoToque(x!, y!))).toEqual([60, 15, 30, 45]);
  });
});
