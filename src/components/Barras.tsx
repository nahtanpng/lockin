import { View } from 'react-native';
import Svg, { Path } from 'react-native-svg';
import type { Traco } from './Mostrador';

/** Desenho de barras que ocupa a largura da tela sem mudar de altura. */
export function Barras({ altura, tracos, rotulo }: { altura: number; tracos: Traco[]; rotulo?: string }) {
  return (
    <View style={{ height: altura }} accessible={!!rotulo} accessibilityLabel={rotulo}>
      <Svg viewBox={`0 0 342 ${altura}`} width="100%" height={altura} preserveAspectRatio="none">
        {tracos.map((t, i) => (
          <Path key={i} d={t.d} stroke={t.cor} strokeWidth={t.espessura} fill="none" />
        ))}
      </Svg>
    </View>
  );
}
