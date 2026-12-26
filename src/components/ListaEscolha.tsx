import { useState, type ReactNode } from 'react';
import { FlatList, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import Svg, { Path } from 'react-native-svg';
import { dur, simples } from '@/lib/formato';
import type { AppMedido } from '@/lib/useLockin';
import { Campo, Texto, Toque, useCores } from './base';
import { IconeApp } from './IconeApp';

type Props = {
  apps: AppMedido[];
  escolhidos: string[];
  alternar: (id: string) => void;
  /** Motivo para um app não poder ser marcado. */
  impedido?: (a: AppMedido) => string | null;
  topo: ReactNode;
};
const semana = (a: AppMedido) => a.uso + a.semana.reduce((x, y) => x + y, 0);

/** Lista de apps para marcar, com busca. Os mais usados vêm primeiro: são os que a pessoa provavelmente procura. */
export function ListaEscolha({ apps, escolhidos, alternar, impedido, topo }: Props) {
  const cores = useCores();
  const { top } = useSafeAreaInsets();
  const [busca, setBusca] = useState('');
  const termo = simples(busca.trim());
  const lista = apps.filter((a) => !a.fixo && simples(a.nome).includes(termo)).sort((a, b) => semana(b) - semana(a));
  return (
    <FlatList
      className="flex-1 bg-bg"
      contentContainerStyle={{ paddingTop: top + 12, paddingHorizontal: 24, paddingBottom: 24 }}
      showsVerticalScrollIndicator={false}
      keyboardShouldPersistTaps="handled"
      data={lista}
      keyExtractor={(a) => a.id}
      ListHeaderComponent={
        <View className="mb-2 gap-4">
          {topo}
          <Campo rotulo="Buscar app" value={busca} onChangeText={setBusca} />
        </View>
      }
      ListEmptyComponent={<Texto cor="mut">Nenhum app com esse nome.</Texto>}
      renderItem={({ item }) => {
        const ligado = escolhidos.includes(item.id);
        const motivo = impedido?.(item) ?? null;
        const uso = semana(item) / 7;
        const nota = motivo ?? (uso >= 1 ? `${dur(uso)} por dia` : null);
        return (
          <Toque
            onPress={() => alternar(item.id)}
            disabled={motivo !== null}
            accessibilityRole="checkbox"
            accessibilityState={{ checked: ligado, disabled: motivo !== null }}
            accessibilityLabel={motivo ? `${item.nome}, ${motivo}` : item.nome}
            className="min-h-16 flex-row items-center gap-3 border-b-2 border-sunk"
          >
            <IconeApp app={item} />
            <View className="flex-1">
              <Texto fonte="semi" numberOfLines={1}>{item.nome}</Texto>
              {nota ? <Texto tam={14} cor="mut" numberOfLines={1}>{nota}</Texto> : null}
            </View>
            <View className={`size-7 items-center justify-center rounded-lg border-2 ${ligado ? 'border-acc bg-acc' : 'border-line'}`}>
              {ligado ? <Svg width={16} height={16} viewBox="0 0 24 24" fill="none"><Path d="M4 12l6 6L20 6" stroke={cores.bg} strokeWidth={4} /></Svg> : null}
            </View>
          </Toque>
        );
      }}
    />
  );
}
