import type { ReactNode } from 'react';
import { useWindowDimensions, View } from 'react-native';
import Svg, { Path, Text as TextoSvg } from 'react-native-svg';

export type Traco = { d: string; cor: string; espessura: number; redondo?: boolean };

export const useLadoMostrador = () => Math.min(320, useWindowDimensions().width - 48);

/** O círculo de pinos usado em Hoje e no Timer, com conteúdo no centro. */
export function Mostrador({ tracos, horas, rotulo, children }: { tracos: Traco[]; horas?: string; rotulo?: string; children: ReactNode }) {
  const lado = useLadoMostrador();
  return (
    <View className="self-center" style={{ width: lado, height: lado }}>
      <Svg viewBox="0 0 320 320" width={lado} height={lado} accessibilityLabel={rotulo}>
        {tracos.map((t, i) => (
          <Path key={i} d={t.d} stroke={t.cor} strokeWidth={t.espessura} strokeLinecap={t.redondo ? 'round' : 'butt'} fill="none" />
        ))}
        {horas
          ? ([['0h', 160, 80], ['6h', 243, 164], ['12h', 160, 248], ['18h', 76, 164]] as const).map(([t, x, y]) => (
              <TextoSvg key={t} x={x} y={y} fill={horas} fontSize={12} fontFamily="Archivo-Regular" textAnchor="middle">{t}</TextoSvg>
            ))
          : null}
      </Svg>
      <View pointerEvents="none" className="absolute inset-0 items-center justify-center">{children}</View>
    </View>
  );
}
