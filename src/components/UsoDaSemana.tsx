import { View } from 'react-native';
import { DIAS_CURTOS, dur } from '@/lib/formato';
import type { AppMedido } from '@/lib/useLockin';
import { Texto } from './base';

/** Os últimos 7 dias em barras; o que passou do limite fica em destaque. */
export function UsoDaSemana({ app }: { app: AppMedido }) {
  const valores = [...app.semana, app.uso];
  const topo = Math.max(1, ...valores);
  const hoje = new Date().getDay();
  return (
    <View className="h-[132px] flex-row items-end gap-2">
      {valores.map((v, i) => {
        const ehHoje = i === 6;
        const altura = Math.max(3, (v / topo) * 80);
        const passou = app.regra === 'LIMITE' && v > app.lim ? 1 - app.lim / v : 0;
        const cor = ehHoje ? 'ink' : 'mut';
        return (
          <View key={i} className="flex-1 items-center gap-1" accessible>
            <Texto fonte="condSemi" tam={13} cor={cor} numberOfLines={1}>{dur(v).replace(' min', 'm')}</Texto>
            <View className={`w-full ${ehHoje ? 'bg-ink' : 'bg-line'}`} style={{ height: altura }}>
              <View className="w-full bg-acc" style={{ height: altura * passou }} />
            </View>
            <Texto tam={13} cor={cor}>{ehHoje ? 'hoje' : DIAS_CURTOS[(hoje + 1 + i) % 7]}</Texto>
          </View>
        );
      })}
    </View>
  );
}
