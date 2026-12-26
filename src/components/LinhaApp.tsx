import type { ReactNode } from 'react';
import { router } from 'expo-router';
import { View } from 'react-native';
import { situacao } from '@/lib/formato';
import type { AppMedido } from '@/lib/useLockin';
import { IconeApp } from './IconeApp';
import { Texto, Toque } from './base';

type Props = {
  app: AppMedido;
  passou: number;
  de: 'hoje' | 'bloqueios';
  children?: ReactNode;
};

export function LinhaApp({ app, passou, de, children }: Props) {
  const livreMs = app.livreMs === null ? null : app.livreMs - passou;
  return (
    <View className="flex-row items-center gap-3 border-b-2 border-sunk">
      <Toque
        onPress={() => router.push({ pathname: '/app/[id]', params: { id: app.id, de } })}
        className="min-h-16 flex-1 flex-row items-center gap-3"
      >
        <IconeApp app={app} />
        <View className="flex-1">
          <Texto fonte="semi" numberOfLines={1}>{app.nome}</Texto>
          <Texto tam={14} cor={app.barrado ? 'acc' : 'mut'} numberOfLines={1}>{situacao(app, livreMs)}</Texto>
        </View>
      </Toque>
      {children}
    </View>
  );
}
