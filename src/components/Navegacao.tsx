import { router, useGlobalSearchParams, usePathname } from 'expo-router';
import { View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import Svg, { Path } from 'react-native-svg';
import { rel, textosEspera } from '@/lib/formato';
import { alvos, usePainel, usePassou } from '@/lib/useLockin';
import { Texto, Toque, useCores } from './base';

const ABAS = [
  { rota: '/', nome: 'Hoje', d: 'M12 3v4M12 17v4M3 12h4M17 12h4M5.6 5.6l2.9 2.9M15.5 15.5l2.9 2.9M5.6 18.4l2.9-2.9M15.5 8.5l2.9-2.9' },
  { rota: '/bloqueios', nome: 'Bloqueios', d: 'M5 11h14v9H5zM8 11V8a4 4 0 0 1 8 0v3' },
  { rota: '/timer', nome: 'Timer', d: 'M12 6a7.5 7.5 0 1 0 0 15 7.5 7.5 0 0 0 0-15zM12 13.5V10M9.5 3h5' },
  { rota: '/ajustes', nome: 'Ajustes', d: 'M4 8h9M17 8h3M4 16h3M11 16h9M15 5.5v5M9 13.5v5' },
] as const;

export function Navegacao() {
  const { bottom } = useSafeAreaInsets();
  const caminho = usePathname();
  const { de } = useGlobalSearchParams<{ de?: string }>();
  const cores = useCores();
  const atual = caminho.startsWith('/grupo') ? '/bloqueios' : caminho.startsWith('/app/') ? (de === 'bloqueios' ? '/bloqueios' : '/') : caminho;
  return (
    <View className="bg-bg">
      <FaixaEspera />
      <View accessibilityRole="tablist" className="flex-row border-t-2 border-sunk px-3 pt-2" style={{ paddingBottom: Math.max(bottom, 12) }}>
        {ABAS.map((a) => {
          const ligada = a.rota === atual;
          return (
            <Toque
              key={a.rota}
              accessibilityRole="tab"
              accessibilityState={{ selected: ligada }}
              onPress={() => router.navigate(a.rota)}
              className="min-h-[52px] flex-1 items-center justify-center gap-1"
            >
              <Svg width={24} height={24} viewBox="0 0 24 24" fill="none">
                <Path d={a.d} stroke={ligada ? cores.ink : cores.mut} strokeWidth={2.2} />
              </Svg>
              <Texto fonte="semi" tam={13} cor={ligada ? 'ink' : 'mut'}>{a.nome}</Texto>
            </Toque>
          );
        })}
      </View>
    </View>
  );
}

function FaixaEspera() {
  const p = usePainel();
  const { espera } = p;
  const passou = usePassou(!!espera);
  if (!espera) return null;
  const falta = 1_800_000 - espera.passouMs - passou;
  const { acao } = textosEspera(espera, alvos(p).find((a) => a.id === espera.id));
  return (
    <Toque onPress={() => router.push('/espera')} className="min-h-14 flex-row items-center justify-between gap-3 bg-prussia px-6">
      <Texto fonte="semi" cor="claro" numberOfLines={1} className="flex-1">{falta > 0 ? acao : 'Espera concluída'}</Texto>
      <Texto fonte="cond" tam={26} cor="claro">{falta > 0 ? rel(falta) : 'Decidir'}</Texto>
    </Toque>
  );
}
