import { useState } from 'react';
import { View } from 'react-native';
import { diasTxt, dur, faixa } from '@/lib/formato';
import { afrouxa, mudar, type AppMedido, type Mudanca, type NomeRegra } from '@/lib/useLockin';
import { Botao, Passo, Segmentado, Subtitulo, Texto, Toque } from './base';
import { FolhaHorario } from './FolhaHorario';

const REGRAS: { valor: NomeRegra; nome: string }[] = [
  { valor: 'LIVRE', nome: 'Sem limite' },
  { valor: 'LIMITE', nome: 'Limite' },
  { valor: 'BLOQUEADO', nome: 'Bloqueado' },
];

export type RegraDoDia = { regra: NomeRegra; lim: number };
export const paraMudanca = (r: RegraDoDia): Mudanca => (r.regra === 'LIMITE' ? { regra: r.regra, lim: r.lim } : { regra: r.regra });

/** Sem limite, limite em minutos ou bloqueado. */
export function SeletorRegra({ valor: r, onMudar }: { valor: RegraDoDia; onMudar: (r: RegraDoDia) => void }) {
  return (
    <>
      <Segmentado cheio rotulo="Uso por dia" opcoes={REGRAS} valor={r.regra} onMudar={(regra) => onMudar({ ...r, regra })} />
      {r.regra === 'LIMITE' ? (
        <View className="min-h-14 flex-row items-center justify-between">
          <Texto>Por dia</Texto>
          <Passo
            valor={dur(r.lim)} tam={30} largura={100} lado={48} aria="15 minutos"
            menos={() => onMudar({ ...r, lim: Math.max(15, r.lim - 15) })}
            mais={() => onMudar({ ...r, lim: Math.min(240, r.lim + 15) })}
          />
        </View>
      ) : null}
    </>
  );
}

/** Regra do dia e horários de um app ou de um grupo. */
export function EditorRegra({ alvo }: { alvo: AppMedido }) {
  const [rascunho, setRascunho] = useState<RegraDoDia | null>(null);
  const [folha, setFolha] = useState<number | null>(null);

  const r = rascunho ?? { regra: alvo.regra, lim: alvo.lim };
  const mudou = r.regra !== alvo.regra || (r.regra === 'LIMITE' && r.lim !== alvo.lim);
  const mudanca = paraMudanca(r);
  const solta = mudou && afrouxa(alvo.id, mudanca);

  return (
    <>
      <View className="gap-3">
        <Subtitulo>Uso por dia</Subtitulo>
        <SeletorRegra valor={r} onMudar={setRascunho} />
        {mudou ? (
          <>
            <Botao
              texto={solta ? 'Pedir mudança (30 min de espera)' : 'Salvar'}
              estilo={solta ? 'azul' : 'cheio'}
              onPress={async () => { if (await mudar(alvo.id, mudanca, 'Regra salva.')) setRascunho(null); }}
            />
            <Texto tam={14} cor="mut">{solta ? 'A regra atual continua valendo até a espera acabar.' : 'Vale na hora.'}</Texto>
          </>
        ) : null}
      </View>
      {r.regra === 'BLOQUEADO' ? null : (
        <View>
          <Subtitulo>Horários bloqueados</Subtitulo>
          {alvo.horarios.map((h, i) => (
            <Toque
              key={i}
              onPress={() => setFolha(i)}
              accessibilityLabel={`Editar horário das ${faixa(h)}, ${diasTxt(h.dias)}`}
              className="min-h-[52px] flex-row items-center justify-between gap-3 border-b-2 border-sunk"
            >
              <Texto fonte="condSemi" tam={24}>{faixa(h)}</Texto>
              <Texto tam={15} cor="mut" className="shrink text-right">{diasTxt(h.dias)}</Texto>
            </Toque>
          ))}
          <Toque onPress={() => setFolha(-1)} className="min-h-12 justify-center">
            <Texto fonte="semi">+ Adicionar horário</Texto>
          </Toque>
        </View>
      )}
      {folha === null ? null : <FolhaHorario app={alvo} indice={folha} fechar={() => setFolha(null)} />}
    </>
  );
}
