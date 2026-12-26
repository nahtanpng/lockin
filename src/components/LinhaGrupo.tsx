import { router } from 'expo-router';
import { View } from 'react-native';
import { dur, situacao } from '@/lib/formato';
import { usePainel, type GrupoMedido } from '@/lib/useLockin';
import { Texto, Toque } from './base';
import { IconeApp } from './IconeApp';

export function LinhaGrupo({ grupo, passou }: { grupo: GrupoMedido; passou: number }) {
  const { apps } = usePainel();
  const primeiros = apps.filter((a) => grupo.membros.includes(a.id)).slice(0, 3);
  const n = grupo.membros.length;
  return (
    <Toque
      onPress={() => router.navigate({ pathname: '/grupo/[id]', params: { id: grupo.id } })}
      className="min-h-16 flex-row items-center gap-3 border-b-2 border-sunk"
    >
      <View className="flex-row">
        {primeiros.map((a, i) => (
          <View key={a.id} style={{ marginLeft: i ? -22 : 0, zIndex: 3 - i }}><IconeApp app={{ ...a, barrado: false }} /></View>
        ))}
      </View>
      <View className="flex-1">
        <Texto fonte="semi" numberOfLines={1}>{grupo.nome}</Texto>
        <Texto tam={14} cor={grupo.barrado ? 'acc' : 'mut'} numberOfLines={1}>
          {n} {n === 1 ? 'app' : 'apps'}, {situacao(grupo, grupo.livreMs === null ? null : grupo.livreMs - passou).toLowerCase()}
        </Texto>
      </View>
      <Texto fonte="condSemi" tam={26}>{dur(grupo.uso)}</Texto>
    </Toque>
  );
}
