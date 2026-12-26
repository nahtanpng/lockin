import { NativeModule, requireNativeModule } from 'expo';

export type NomeRegra = 'LIVRE' | 'LIMITE' | 'BLOQUEADO';

/** Minutos desde a meia-noite; dias de 0 (dom) a 6 (sáb). */
export type Horario = { de: number; ate: number; dias: number[] };

export type Mudanca = { regra?: NomeRegra; lim?: number; horarios?: Horario[] };

export type AppMedido = {
  id: string;
  nome: string;
  /** Telefone: aparece na medição, mas nunca pode ser bloqueado. */
  fixo: boolean;
  regra: NomeRegra;
  lim: number;
  horarios: Horario[];
  /** Minutos de hoje. */
  uso: number;
  /** Minutos dos 6 dias anteriores, do mais antigo para ontem. */
  semana: number[];
  barrado: boolean;
  limiteAtingido: boolean;
  horarioAte: number | null;
  livreMs: number | null;
};

export type Espera = {
  id: string;
  nome: string;
  para: Mudanca;
  daTela: boolean;
  passouMs: number;
  podeQuinze: boolean;
};

export type Permissao = 'acessibilidade' | 'uso' | 'notificacoes' | 'bateria';

export type Painel = {
  apps: AppMedido[];
  blocos: number[];
  blocoAgora: number;
  tentativas: number[];
  /** Dias seguidos dentro da meta, sem contar hoje. */
  sequencia: number;
  espera: Espera | null;
  focoMs: number | null;
  pausaMs: number | null;
  protecao: boolean;
  meta: number;
  aviso: boolean;
  tema: 'claro' | 'escuro';
  configurado: boolean;
  fator: number;
  depuracao: boolean;
  permissoes: Record<Permissao, boolean>;
};

export type Resultado = 'APLICADA' | 'ESPERA' | 'OCUPADA' | 'RECUSADA';

declare class LockinModule extends NativeModule<{ mudou: (e: { avisos: string[] }) => void }> {
  /** JSON de {@link Painel}. */
  painel(): Promise<string>;
  /** Endereço do ícone de cada app, por pacote. */
  icones(): Promise<Record<string, string>>;
  mudar(app: string, mudanca: string): Resultado;
  afrouxa(app: string, mudanca: string): boolean;
  desligarProtecao(): Resultado;
  ligarProtecao(): Resultado;
  cancelar(): Resultado;
  liberar(): Resultado;
  liberar15(): Resultado;
  comecarFoco(minutos: number): Resultado;
  somarFoco(): Resultado;
  encerrarFoco(): Resultado;
  ajustar(meta: number | null, aviso: boolean | null, tema: string | null): Resultado;
  /** Termina a primeira abertura: grava a meta e bloqueia os apps escolhidos. */
  configurar(meta: number, bloquear: string[]): Resultado;
  abrirPermissao(qual: string): void;
  previa(app: string): void;
  acelerar(fator: number): void;
}

export default requireNativeModule<LockinModule>('Lockin');
