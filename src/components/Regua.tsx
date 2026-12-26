import { useState } from 'react';
import { View } from 'react-native';
import { Gesture, GestureDetector } from 'react-native-gesture-handler';
import { relogio } from '@/lib/formato';
import { arrastarFaixa, pegarAlca, reguaDoDia, type Alca } from '@/lib/geometria';
import { Barras } from './Barras';
import { Texto, useCores } from './base';

type Faixa = { de: number; ate: number };

/** O dia em 48 barras. Arraste uma ponta para mudar a hora, ou o meio para mover a faixa inteira. */
export function Regua({ de, ate, onMudar }: Faixa & { onMudar: (f: Faixa) => void }) {
  const cores = useCores();
  const [largura, setLargura] = useState(0);
  // A faixa como estava quando o dedo encostou: o arraste soma a partir dela.
  const [inicio, setInicio] = useState<{ faixa: Faixa; alca: Alca } | null>(null);
  const alca = inicio?.alca;
  const d = reguaDoDia(de, ate);

  const gesto = Gesture.Pan()
    .runOnJS(true)
    .activeOffsetX([-4, 4])
    .failOffsetY([-14, 14])
    .hitSlop({ vertical: 12, horizontal: 12 })
    .onBegin((e) => {
      const minuto = (Math.max(0, Math.min(largura, e.x)) / largura) * 1440;
      setInicio({ faixa: { de, ate }, alca: pegarAlca({ de, ate }, minuto) });
    })
    .onUpdate((e) => {
      if (inicio) onMudar(arrastarFaixa(inicio.faixa, inicio.alca, (e.translationX / largura) * 1440));
    })
    .onFinalize(() => setInicio(null));

  const ponta = (qual: 'de' | 'ate', minuto: number) => {
    const pega = alca === qual || alca === 'tudo';
    // O fim à meia-noite fica na borda direita, não na esquerda.
    const x = ((qual === 'ate' && minuto === 0 ? 1440 : minuto) / 1440) * largura;
    return (
      <View key={qual} pointerEvents="none" className="absolute -top-2 bottom-0 w-11 items-center" style={{ left: x - 22 }}>
        <View className="w-[3px] flex-1 rounded-full bg-ink" />
        <View className={`absolute top-[18px] h-7 w-4 rounded-full border-2 border-bg bg-ink ${pega ? 'scale-125' : ''}`} />
        {pega ? (
          <View className="absolute -top-7 w-14 items-center rounded-lg bg-ink py-0.5">
            <Texto fonte="cond" tam={15} cor="bg">{relogio(minuto)}</Texto>
          </View>
        ) : null}
      </View>
    );
  };

  return (
    <View className="gap-1.5 pt-3">
      <GestureDetector gesture={gesto}>
        <View
          collapsable={false}
          className="pt-2"
          onLayout={(e) => setLargura(e.nativeEvent.layout.width)}
          accessible
          accessibilityRole="adjustable"
          accessibilityLabel={`Bloqueado das ${relogio(de)} às ${relogio(ate)}`}
          accessibilityHint="Move o horário em 15 minutos"
          accessibilityActions={[{ name: 'increment' }, { name: 'decrement' }]}
          onAccessibilityAction={(e) => onMudar(arrastarFaixa({ de, ate }, 'tudo', e.nativeEvent.actionName === 'increment' ? 15 : -15))}
        >
          <Barras altura={48} tracos={[{ d: d.fora, cor: cores.line, espessura: 4 }, { d: d.dentro, cor: cores.acc, espessura: 5 }]} />
          {largura ? <View pointerEvents="none" className="absolute inset-x-0 bottom-0 top-2">{ponta('de', de)}{ponta('ate', ate)}</View> : null}
        </View>
      </GestureDetector>
      <View className="h-5" importantForAccessibility="no-hide-descendants">
        {/* Cada rótulo fica centrado na sua hora; os das bordas encostam nelas. */}
        {[0, 6, 12, 18, 24].map((h) => (
          <View key={h} className={`absolute w-10 ${h === 0 ? 'items-start' : h === 24 ? 'items-end' : 'items-center'}`} style={{ left: h === 0 ? 0 : (h / 24) * largura - (h === 24 ? 40 : 20) }}>
            <Texto tam={13} cor="mut">{h}h</Texto>
          </View>
        ))}
      </View>
    </View>
  );
}
