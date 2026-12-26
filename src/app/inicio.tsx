import { useEffect, useState } from 'react';
import { BackHandler, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { Botao, Passo, Tela, Texto, Titulo, useCores } from '@/components/base';
import { ListaEscolha } from '@/components/ListaEscolha';
import { ListaPermissoes } from '@/components/ListaPermissoes';
import { Mostrador } from '@/components/Mostrador';
import { dur } from '@/lib/formato';
import { pinos } from '@/lib/geometria';
import { concluir, faltaPermissao, Lockin, usePainel } from '@/lib/useLockin';

const PASSOS = 3;

/** Primeira abertura: permissões, meta diária e apps para bloquear. Ao terminar, a raiz troca para as abas. */
export default function Inicio() {
  const p = usePainel();
  const [passo, setPasso] = useState(0);
  const [meta, setMeta] = useState(p.meta);
  const [escolhidos, setEscolhidos] = useState<string[]>(() => p.apps.filter((a) => a.regra === 'BLOQUEADO').map((a) => a.id));
  const { bottom } = useSafeAreaInsets();

  useEffect(() => {
    const volta = BackHandler.addEventListener('hardwareBackPress', () => {
      if (!passo) return false;
      setPasso(passo - 1);
      return true;
    });
    return () => volta.remove();
  }, [passo]);

  const jaBloqueado = (id: string) => p.apps.some((a) => a.id === id && a.regra === 'BLOQUEADO');
  const alternar = (id: string) =>
    // Desmarcar aqui não pode virar um atalho para liberar sem esperar.
    !jaBloqueado(id) && setEscolhidos((x) => (x.includes(id) ? x.filter((y) => y !== id) : [...x, id]));

  const n = escolhidos.length;
  const ultimo = passo === PASSOS - 1;
  const texto = ultimo
    ? n ? `Bloquear ${n} ${n === 1 ? 'app' : 'apps'} e começar` : 'Começar sem bloquear'
    : passo === 0 && faltaPermissao(p) ? 'Continuar sem permitir' : 'Continuar';

  return (
    <View className="flex-1 bg-bg">
      {passo === 0 ? <Permitir /> : passo === 1 ? <Meta meta={meta} onMudar={setMeta} /> : <Escolher escolhidos={escolhidos} alternar={alternar} />}
      <View className="gap-3 border-t-2 border-sunk px-6 pt-4" style={{ paddingBottom: Math.max(bottom, 12) + 8 }}>
        <View className="flex-row justify-center gap-1.5" accessible accessibilityLabel={`Passo ${passo + 1} de ${PASSOS}`}>
          {Array.from({ length: PASSOS }, (_, i) => (
            <View key={i} className={`w-1.5 rounded-sm ${i === passo ? 'h-5 bg-acc' : 'h-5 bg-line'}`} />
          ))}
        </View>
        <Botao
          texto={texto}
          alto={60}
          estilo={passo === 0 && faltaPermissao(p) ? 'suave' : 'cheio'}
          onPress={() => (ultimo ? concluir(Lockin.configurar(meta, escolhidos)) : setPasso(passo + 1))}
        />
        {passo ? <Botao texto="Voltar" estilo="texto" alto={44} onPress={() => setPasso(passo - 1)} /> : null}
      </View>
    </View>
  );
}

const Permitir = () => (
  <Tela>
    <Titulo nota="O Lock!n precisa das duas primeiras para medir e bloquear.">Antes de começar</Titulo>
    <ListaPermissoes />
  </Tela>
);

function Meta({ meta, onMudar }: { meta: number; onMudar: (m: number) => void }) {
  const cores = useCores();
  const { apps } = usePainel();
  const dias = Array.from({ length: 6 }, (_, i) => apps.reduce((t, a) => t + (a.semana[i] ?? 0), 0)).filter((d) => d > 0);
  const media = dias.length ? dias.reduce((a, b) => a + b, 0) / dias.length : 0;
  const mudar = (d: number) => () => onMudar(Math.max(30, Math.min(720, meta + d)));
  return (
    <Tela>
      <Titulo nota="Quanto tempo de celular por dia está bom para você? Dá para mudar depois, nos Ajustes.">Sua meta por dia</Titulo>
      <Mostrador
        rotulo={`Meta de ${dur(meta)} por dia`}
        tracos={[
          { d: pinos(48, 112, (i) => (i >= meta / 30 ? 118 : 0)), cor: cores.line, espessura: 4 },
          { d: pinos(48, 112, (i) => (i < meta / 30 ? 150 : 0)), cor: cores.acc, espessura: 8 },
        ]}
      >
        <Texto fonte="extra" tam={88}>{dur(meta)}</Texto>
        <Texto tam={15} cor="mut">das 24h do dia</Texto>
      </Mostrador>
      <View className="items-center">
        <Passo valor={dur(meta)} tam={30} largura={110} lado={56} aria="meta em 30 minutos" menos={mudar(-30)} mais={mudar(30)} />
      </View>
      {media ? <Texto cor="mut" className="text-center">Nos últimos dias, sua média foi de {dur(media)}.</Texto> : null}
    </Tela>
  );
}

function Escolher({ escolhidos, alternar }: { escolhidos: string[]; alternar: (id: string) => void }) {
  return (
    <ListaEscolha
      apps={usePainel().apps}
      escolhidos={escolhidos}
      alternar={alternar}
      topo={<Titulo nota="Escolha o que mais prende você. Bloquear vale na hora; liberar depois leva 30 minutos.">Apps para bloquear</Titulo>}
    />
  );
}
