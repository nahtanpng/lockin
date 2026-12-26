import { router, useLocalSearchParams } from 'expo-router';
import { useEffect } from 'react';
import { useWindowDimensions, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { StatusBar } from 'expo-status-bar';
import { Barras } from '@/components/Barras';
import { Botao, Texto } from '@/components/base';
import { minutosAcima, rel, textosEspera } from '@/lib/formato';
import { barrasEspera } from '@/lib/geometria';
import { alvos, atualizar, avisar, concluir, Lockin, usePainel, usePassou } from '@/lib/useLockin';

const TOTAL = 1_800_000;
const sair = () => (router.canGoBack() ? router.back() : router.replace('/'));

export default function EsperaTela() {
  const p = usePainel();
  const { espera } = p;
  const { ocupada } = useLocalSearchParams<{ ocupada?: string }>();
  const { top, bottom } = useSafeAreaInsets();
  const { width, height } = useWindowDimensions();
  const passou = usePassou(!!espera);

  useEffect(() => {
    if (ocupada) avisar('Uma espera por vez. Cancele a atual para trocar.');
  }, [ocupada]);

  // Pode abrir pela tela de bloqueio antes da leitura chegar; só sai se de fato não houver espera.
  const vazia = !espera;
  useEffect(() => {
    if (vazia) atualizar().then((novo) => { if (!novo.espera) sair(); });
  }, [vazia]);
  if (!espera) return <View className="flex-1 bg-prussia" />;

  const ms = espera.passouMs + passou;
  const pronta = ms >= TOTAL;
  const t = textosEspera(espera, alvos(p).find((a) => a.id === espera.id));
  const altura = height < 740 ? 140 : 220;
  const { resta, foi } = barrasEspera(ms / 60_000, altura);
  const claro = '#F4F1EA';
  const agir = (acao: () => ReturnType<typeof Lockin.liberar>, confirmacao: string) => () => concluir(acao(), confirmacao);

  return (
    <View className="flex-1 bg-prussia px-6" style={{ paddingTop: top + 20, paddingBottom: Math.max(bottom, 16) + 12 }}>
      <StatusBar style="light" />
      <Texto fonte="forte" tam={22} cor="claro" accessibilityRole="header">{pronta ? 'Os 30 minutos passaram' : t.acao}</Texto>
      <Texto
        fonte="extra" cor="claro" tam={(188 * Math.min(width, 430)) / 390} numberOfLines={1}
        accessibilityRole="timer" accessibilityLabel={`Faltam ${minutosAcima(Math.max(0, TOTAL - ms))} minutos`} className="-ml-1 mt-2"
      >
        {rel(TOTAL - ms)}
      </Texto>
      <View className="mt-4">
        <Barras altura={altura} rotulo="Cada barra é um minuto da espera" tracos={[{ d: resta, cor: claro, espessura: 7 }, { d: foi, cor: claro, espessura: 7 }]} />
      </View>
      <Texto tam={17} cor="claro" className="mt-6">
        {pronta
          ? `Se a vontade também passou, é só manter como está. A decisão vale por mais ${minutosAcima(Math.max(0, 2 * TOTAL - ms))} min.`
          : 'A regra continua valendo até o fim. Você pode fechar o Lock!n, a contagem segue.'}
      </Texto>
      <View className="mt-auto gap-2">
        <Botao
          texto={pronta ? t.manter : t.cancelar} estilo="claro" alto={60}
          onPress={agir(() => Lockin.cancelar(), 'Espera cancelada. Nada mudou.')}
        />
        {pronta ? (
          <>
            {espera.podeQuinze ? (
              <Botao texto={t.quinze} estilo="contorno" alto={52} onPress={agir(() => Lockin.liberar15(), 'Livre por 15 minutos.')} />
            ) : null}
            <Botao texto={t.liberar} estilo="contorno" alto={52} onPress={agir(() => Lockin.liberar(), 'Mudança feita.')} />
          </>
        ) : (
          <Botao texto="Deixar contando e voltar" estilo="texto" cor="claro" alto={52} onPress={sair} />
        )}
      </View>
    </View>
  );
}
