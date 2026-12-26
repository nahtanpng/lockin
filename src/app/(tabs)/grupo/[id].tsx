import { router, useLocalSearchParams } from 'expo-router';
import { View } from 'react-native';
import { Botao, Cabecalho, Subtitulo, Tela, Texto, Toque } from '@/components/base';
import { EditorRegra } from '@/components/EditorRegra';
import { LinhaApp } from '@/components/LinhaApp';
import { UsoDaSemana } from '@/components/UsoDaSemana';
import { dur, minutosAcima } from '@/lib/formato';
import { afrouxa, mudar, usePainel, usePassou } from '@/lib/useLockin';

const voltar = () => router.navigate('/bloqueios');

export default function DetalheGrupo() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const p = usePainel();
  const grupo = p.grupos.find((g) => g.id === id);
  const membros = p.apps.filter((a) => grupo?.membros.includes(a.id)).sort((a, b) => b.uso - a.uso);
  const passou = usePassou(!!grupo && [grupo, ...membros].some((a) => a.livreMs !== null));
  if (!grupo) {
    return <Tela><Cabecalho titulo="Grupo" voltar={voltar} /><Texto cor="mut">Este grupo não existe mais.</Texto></Tela>;
  }
  const media = grupo.semana.reduce((a, b) => a + b, 0) / 6;
  const livre = grupo.livreMs === null ? 0 : grupo.livreMs - passou;
  const apagar = { tirar: grupo.membros };

  return (
    <Tela>
      <Cabecalho titulo={grupo.nome} voltar={voltar} />
      <View className="flex-row items-end justify-between gap-4">
        <Texto fonte="extra" tam={104} adjustsFontSizeToFit numberOfLines={1} className="shrink">{dur(grupo.uso)}</Texto>
        <Texto tam={15} cor="mut" className="mb-3 max-w-[110px] text-right">média de {dur(media)} em 6 dias</Texto>
      </View>
      <UsoDaSemana app={grupo} />
      {livre > 0 ? <Texto fonte="semi" cor="acc">Livre por mais {minutosAcima(livre)} min</Texto> : null}
      <EditorRegra key={grupo.id} alvo={grupo} />
      <View>
        <View className="min-h-11 flex-row items-center justify-between">
          <Subtitulo>Apps do grupo</Subtitulo>
          <Toque
            onPress={() => router.navigate({ pathname: '/grupo/editar', params: { id: grupo.id, vez: Date.now() } })}
            className="min-h-11 justify-center"
          >
            <Texto fonte="semi" tam={15} className="underline">Editar</Texto>
          </Toque>
        </View>
        {membros.map((a) => (
          <LinhaApp key={a.id} app={a} passou={passou} de="bloqueios">
            <Texto fonte="condSemi" tam={26}>{dur(a.uso)}</Texto>
          </LinhaApp>
        ))}
      </View>
      <Botao
        texto={afrouxa(grupo.id, apagar) ? 'Apagar grupo (30 min de espera)' : 'Apagar grupo'}
        estilo="texto" alto={48}
        onPress={() => mudar(grupo.id, apagar, 'Grupo apagado.')}
      />
    </Tela>
  );
}
