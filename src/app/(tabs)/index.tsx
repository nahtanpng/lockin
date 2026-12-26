import { router } from 'expo-router';
import { View } from 'react-native';
import { Subtitulo, Tela, Texto, Toque, useCores } from '@/components/base';
import { LinhaApp } from '@/components/LinhaApp';
import { Mostrador, useLadoMostrador } from '@/components/Mostrador';
import { dur, minutosAcima, textoSequencia } from '@/lib/formato';
import { pinos } from '@/lib/geometria';
import { alvos, faltaPermissao, usePainel, usePassou } from '@/lib/useLockin';

export default function Hoje() {
  const p = usePainel();
  const cores = useCores();
  const lado = useLadoMostrador();
  const passou = usePassou(p.pausaMs !== null || alvos(p).some((a) => a.livreMs !== null));
  const total = p.blocos.reduce((a, b) => a + b, 0);
  const usados = p.apps.filter((a) => a.uso >= 0.5).sort((a, b) => b.uso - a.uso);
  const maior = Math.max(1, ...usados.map((a) => a.uso));
  const comTentativa = new Set(p.tentativas);
  const falta = faltaPermissao(p);
  const estado = falta
    ? 'Falta permissão'
    : p.pausaMs !== null
      ? `Pausada por ${minutosAcima(p.pausaMs - passou)} min`
      : p.protecao ? 'Proteção ativa' : 'Proteção desligada';
  const n = p.tentativas.length;

  return (
    <Tela espaco={8}>
      <View className="min-h-11 flex-row items-center justify-between">
        <Texto fonte="forte" tam={28} accessibilityRole="header">Hoje</Texto>
        <Toque onPress={() => router.navigate(falta ? '/permissoes' : '/ajustes')} className="min-h-11 justify-center">
          <Texto fonte="semi" tam={15} cor={p.protecao && !falta ? 'acc' : 'ink'}>{estado}</Texto>
        </Toque>
      </View>
      <Mostrador
        rotulo="Uso ao longo do dia, em blocos de 15 minutos"
        horas={cores.mut}
        tracos={[
          { d: pinos(96, 104, (i) => (i > p.blocoAgora ? 108 : 0)), cor: cores.line, espessura: 3 },
          { d: pinos(96, 104, (i) => (i <= p.blocoAgora ? 108 + Math.min(15, p.blocos[i] ?? 0) * 2.3 : 0)), cor: cores.ink, espessura: 4 },
          { d: pinos(96, 153, (i) => (comTentativa.has(i) ? 153.2 : 0)), cor: cores.acc, espessura: 8, redondo: true },
        ]}
      >
        <Texto fonte="extra" tam={(72 * lado) / 320}>{dur(total)}</Texto>
        <Texto tam={14} cor="mut">{total <= p.meta ? `meta de ${dur(p.meta)}` : `${dur(total - p.meta)} além da meta`}</Texto>
      </Mostrador>
      <View className="mb-3 flex-row items-center justify-center gap-2">
        <View className="size-2 rounded-full bg-acc" />
        <Texto tam={14} cor="mut">{n} {n === 1 ? 'tentativa' : 'tentativas'} de abrir app bloqueado</Texto>
      </View>
      <Toque onPress={() => router.push('/semana')} className="mb-3 min-h-14 flex-row items-center justify-between gap-3 rounded-[14px] bg-sunk px-4 py-2">
        <Texto fonte="semi" tam={15} cor={p.sequencia ? 'acc' : 'mut'} className="flex-1">{textoSequencia(p.sequencia, total > p.meta)}</Texto>
        <Texto fonte="semi" tam={15}>Ver semana</Texto>
      </Toque>
      <Subtitulo>Tempo por app</Subtitulo>
      <View>
        {usados.length ? null : <Texto cor="mut">Nenhum app usado hoje ainda.</Texto>}
        {usados.map((a) => (
          <View key={a.id}>
            <LinhaApp app={a} passou={passou} de="hoje">
              <Texto fonte="condSemi" tam={26}>{dur(a.uso)}</Texto>
            </LinhaApp>
            <View className="absolute bottom-0 left-0 h-0.5 bg-ink" style={{ width: `${(a.uso / maior) * 100}%` }} />
          </View>
        ))}
      </View>
    </Tela>
  );
}
