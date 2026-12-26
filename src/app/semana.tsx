import { router } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';
import { Cabecalho, Segmentado, Subtitulo, Tela, Texto } from '@/components/base';
import { IconeApp } from '@/components/IconeApp';
import { DIAS_CURTOS, dur, textoDiferenca } from '@/lib/formato';
import { usePainel, useSemana, type Semana } from '@/lib/useLockin';

const ALTURA = 120;

export default function SemanaTela() {
  const [qual, setQual] = useState<'0' | '1'>('0');
  const s = useSemana(Number(qual));
  return (
    <Tela>
      <Cabecalho titulo="Semana" voltar={() => (router.canGoBack() ? router.back() : router.replace('/'))} />
      <Segmentado cheio rotulo="Qual semana" opcoes={[{ valor: '0', nome: 'Esta' }, { valor: '1', nome: 'Passada' }]} valor={qual} onMudar={setQual} />
      {s === null ? null : s.comRegistro ? <Resumo s={s} atual={qual === '0'} /> : <Texto cor="mut">Sem registro nesta semana.</Texto>}
    </Tela>
  );
}

function Resumo({ s, atual }: { s: Semana; atual: boolean }) {
  const { apps } = usePainel();
  const maior = s.apps[0]?.min ?? 1;
  return (
    <>
      <View className="flex-row items-end justify-between gap-4">
        <Texto fonte="extra" tam={104} adjustsFontSizeToFit numberOfLines={1} className="shrink">{dur(s.total)}</Texto>
        <Texto tam={15} cor="mut" className="mb-3 max-w-[110px] text-right">média de {dur(s.total / s.comRegistro)} por dia</Texto>
      </View>
      <Texto>{textoDiferenca(s.diferenca, s.encerrados)}</Texto>
      <Barras s={s} hoje={atual ? s.encerrados : -1} />
      <View className="flex-row gap-3">
        <Numero valor={`${s.naMeta} de ${s.comRegistro}`} nome={s.comRegistro === 1 ? 'dia na meta' : 'dias na meta'} />
        <Numero valor={String(s.tentativas)} nome={s.tentativas === 1 ? 'tentativa de abrir app bloqueado' : 'tentativas de abrir app bloqueado'} />
      </View>
      <View>
        <Subtitulo>Mais usados</Subtitulo>
        {s.apps.map(({ id, min }) => {
          const app = apps.find((a) => a.id === id);
          return app ? (
            <View key={id} className="min-h-16 flex-row items-center gap-3 border-b-2 border-sunk">
              <IconeApp app={{ ...app, barrado: false }} />
              <Texto fonte="semi" numberOfLines={1} className="flex-1">{app.nome}</Texto>
              <Texto fonte="condSemi" tam={26}>{dur(min)}</Texto>
              <View className="absolute -bottom-0.5 left-0 h-0.5 bg-ink" style={{ width: `${(min / maior) * 100}%` }} />
            </View>
          ) : null;
        })}
      </View>
    </>
  );
}

/** Uma barra por dia. O traço é a meta que valia no dia, e o que passou dela fica em destaque. */
function Barras({ s, hoje }: { s: Semana; hoje: number }) {
  const topo = Math.max(1, ...s.dias.map((d) => (d ? Math.max(d.total, d.meta) : 0)));
  return (
    <View className="flex-row items-end gap-2">
      {s.dias.map((d, i) => {
        const cor = i === hoje ? 'ink' : 'mut';
        const nome = DIAS_CURTOS[(i + 1) % 7]!;
        const passou = d ? Math.max(0, d.total - d.meta) : 0;
        return (
          <View key={i} className="flex-1 items-center gap-1" accessible accessibilityLabel={d ? `${nome}: ${dur(d.total)}, meta de ${dur(d.meta)}` : `${nome}: sem registro`}>
            <Texto fonte="condSemi" tam={13} cor={cor} numberOfLines={1}>{d ? dur(d.total).replace(' min', 'm') : ''}</Texto>
            <View className="w-full justify-end" style={{ height: ALTURA }}>
              {d ? (
                <>
                  <View className="w-full bg-acc" style={{ height: (passou / topo) * ALTURA }} />
                  <View className={`w-full ${i === hoje ? 'bg-ink' : 'bg-line'}`} style={{ height: Math.max(3, ((d.total - passou) / topo) * ALTURA) }} />
                  <View className="absolute w-full border-t-2 border-dashed border-mut" style={{ bottom: (d.meta / topo) * ALTURA - 1 }} />
                </>
              ) : null}
            </View>
            <Texto tam={13} cor={cor}>{i === hoje ? 'hoje' : nome}</Texto>
          </View>
        );
      })}
    </View>
  );
}

const Numero = ({ valor, nome }: { valor: string; nome: string }) => (
  <View className="flex-1 gap-1 rounded-[14px] bg-sunk p-4">
    <Texto fonte="cond" tam={34}>{valor}</Texto>
    <Texto tam={14} cor="mut">{nome}</Texto>
  </View>
);
