import { NativeModule, requireNativeModule } from 'expo';

export type NomeRegra = 'LIVRE' | 'LIMITE' | 'BLOQUEADO';

/** Minutos desde a meia-noite; dias de 0 (dom) a 6 (sáb). */
export type Horario = { de: number; ate: number; dias: number[] };

/** `por` e `tirar` só valem para grupos: os apps que entram e os que saem. */
export type Mudanca = { regra?: NomeRegra; lim?: number; horarios?: Horario[]; por?: string[]; tirar?: string[] };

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
  /** Nome do grupo em que o app está. */
  grupo: string | null;
  /** Quem barra é a regra do grupo, não a do app. */
  barradoPeloGrupo: boolean;
};

/** Um grupo tem regra, uso e semana como um app; os números somam os membros. */
export type GrupoMedido = AppMedido & { membros: string[] };

export type Semana = {
  total: number;
  /** Dias dentro da meta, entre os que têm registro. */
  naMeta: number;
  comRegistro: number;
  tentativas: number;
  /** Quantos dias da semana já terminaram. */
  encerrados: number;
  /** Minutos a mais ou a menos que na semana anterior, nos dias encerrados. */
  diferenca: number | null;
  /** De segunda a domingo; nulo onde não há registro ou o dia não chegou. */
  dias: ({ total: number; meta: number } | null)[];
  apps: { id: string; min: number }[];
};

export type Espera = {
  id: string;
  nome: string;
  para: Mudanca;
  daTela: boolean;
  passouMs: number;
  podeQuinze: boolean;
};

export type Permissao = 'sobreposicao' | 'uso' | 'notificacoes' | 'bateria';

export type Painel = {
  apps: AppMedido[];
  grupos: GrupoMedido[];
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
  /** Lembretes perto da meta do dia e depois dela. */
  avisoMeta: boolean;
  /** Notificação com o resumo da semana, aos domingos. */
  resumo: boolean;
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
  /** JSON de {@link Semana}; 0 é a semana atual, 1 a passada. */
  semana(atras: number): Promise<string>;
  /** Endereço do ícone de cada app, por pacote. */
  icones(): Promise<Record<string, string>>;
  mudar(app: string, mudanca: string): Resultado;
  afrouxa(app: string, mudanca: string): boolean;
  /** Devolve o id do grupo, ou nulo se foi recusado. */
  criarGrupo(nome: string, membros: string[], mudanca: string): string | null;
  renomearGrupo(id: string, nome: string): Resultado;
  desligarProtecao(): Resultado;
  ligarProtecao(): Resultado;
  cancelar(): Resultado;
  liberar(): Resultado;
  liberar15(): Resultado;
  comecarFoco(minutos: number): Resultado;
  somarFoco(): Resultado;
  encerrarFoco(): Resultado;
  ajustar(meta: number | null, aviso: boolean | null, tema: string | null, resumo: boolean | null, avisoMeta: boolean | null): Resultado;
  /** Termina a primeira abertura: grava a meta e bloqueia os apps escolhidos. */
  configurar(meta: number, bloquear: string[]): Resultado;
  abrirPermissao(qual: string): void;
  previa(app: string): void;
  acelerar(fator: number): void;
}

export default requireNativeModule<LockinModule>('Lockin');
