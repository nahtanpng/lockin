import { router, useLocalSearchParams } from 'expo-router';
import { View } from 'react-native';
import { Cabecalho, Tela, Texto, Toque } from '@/components/base';
import { EditorRegra } from '@/components/EditorRegra';
import { IconeApp } from '@/components/IconeApp';
import { UsoDaSemana } from '@/components/UsoDaSemana';
import { dur, situacao } from '@/lib/formato';
import { Lockin, usePainel } from '@/lib/useLockin';

export default function Detalhe() {
  const { id, de } = useLocalSearchParams<{ id: string; de?: string }>();
  const p = usePainel();
  const app = p.apps.find((a) => a.id === id);
  if (!app) return <Tela><Texto cor="mut">Este app não está mais instalado.</Texto></Tela>;
  const media = app.semana.reduce((a, b) => a + b, 0) / 6;
  const grupo = p.grupos.find((g) => g.membros.includes(app.id));

  return (
    <Tela>
      <Cabecalho titulo={app.nome} voltar={() => router.navigate(de === 'bloqueios' ? '/bloqueios' : '/')} antes={<IconeApp app={app} />} />
      <View className="flex-row items-end justify-between gap-4">
        <Texto fonte="extra" tam={104} adjustsFontSizeToFit numberOfLines={1} className="shrink">{dur(app.uso)}</Texto>
        <Texto tam={15} cor="mut" className="mb-3 max-w-[110px] text-right">média de {dur(media)} em 6 dias</Texto>
      </View>
      <UsoDaSemana app={app} />

      {app.fixo ? (
        <Texto cor="mut">O telefone fica sempre aberto, até com o timer ligado.</Texto>
      ) : (
        <>
          {grupo ? (
            <Toque
              onPress={() => router.navigate({ pathname: '/grupo/[id]', params: { id: grupo.id } })}
              className="gap-0.5 rounded-[14px] bg-sunk px-4 py-3"
            >
              <Texto fonte="semi">Grupo {grupo.nome}: {situacao(grupo, grupo.livreMs).toLowerCase()}</Texto>
              <Texto tam={14} cor="mut">Vale junto com a regra abaixo. A mais rígida ganha.</Texto>
            </Toque>
          ) : null}
          {/* A chave descarta o rascunho ao trocar de app. */}
          <EditorRegra key={app.id} alvo={app} />
          {app.barrado && p.permissoes.acessibilidade ? (
            <Toque onPress={() => Lockin.previa(app.id)} className="min-h-11 justify-center">
              <Texto fonte="semi" tam={15} className="underline">Ver a tela de bloqueio</Texto>
            </Toque>
          ) : null}
        </>
      )}
    </Tela>
  );
}
