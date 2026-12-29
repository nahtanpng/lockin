import { useState } from 'react';
import { View } from 'react-native';
import { Gesture, GestureDetector } from 'react-native-gesture-handler';
import { Botao, Tela, Texto, Titulo, Toque, useCores } from '@/components/base';
import { Mostrador, useLadoMostrador } from '@/components/Mostrador';
import { minutosAcima, rel } from '@/lib/formato';
import { minutoDoToque, pinos } from '@/lib/geometria';
import { concluir, faltaPermissao, Lockin, usePainel, usePassou } from '@/lib/useLockin';

export default function Timer() {
  const p = usePainel();
  const cores = useCores();
  const lado = useLadoMostrador();
  const [min, setMin] = useState(25);
  const passou = usePassou(p.focoMs !== null);
  const resta = p.focoMs === null ? null : Math.max(0, p.focoMs - passou);
  const ligado = resta !== null;
  const mostra = ligado ? minutosAcima(resta) : min;

  const girar = (e: { x: number; y: number }) => setMin(minutoDoToque(e.x - lado / 2, e.y - lado / 2));
  const gesto = Gesture.Pan().enabled(!ligado).minDistance(0).shouldCancelWhenOutside(false).runOnJS(true).onBegin(girar).onUpdate(girar);

  const atalhos = [
    { txt: '−5', aria: 'Diminuir 5 minutos', n: Math.max(5, min - 5), fixo: false },
    ...[15, 25, 45, 60].map((n) => ({ txt: String(n), aria: `${n} minutos`, n, fixo: true })),
    { txt: '+5', aria: 'Aumentar 5 minutos', n: Math.min(60, min + 5), fixo: false },
  ];

  return (
    <Tela>
      <Titulo nota="Bloqueia todos os apps até zerar. Telefone, emergência e despertador continuam abertos.">Timer</Titulo>
      <GestureDetector gesture={gesto}>
        <View collapsable={false} className="self-center">
          <Mostrador
            tracos={[
              { d: pinos(60, 112, (i) => (i >= mostra ? 118 : 0)), cor: cores.line, espessura: 4 },
              { d: pinos(60, 112, (i) => (i < mostra ? 150 : 0)), cor: cores.acc, espessura: 7 },
            ]}
          >
            <Texto fonte="extra" tam={(104 * lado) / 320}>{ligado ? rel(resta) : String(min)}</Texto>
            <Texto tam={15} cor="mut">{ligado ? 'restantes' : min === 1 ? 'minuto' : 'minutos'}</Texto>
          </Mostrador>
        </View>
      </GestureDetector>
      {ligado ? (
        <>
          <Botao texto="Somar 5 min" estilo="suave" onPress={() => concluir(Lockin.somarFoco())} />
          {resta > 1_800_000 || p.espera?.id === 'foco' ? (
            <Botao
              texto={p.espera?.id === 'foco' ? 'Ver espera' : 'Encerrar antes (30 min de espera)'}
              estilo="texto"
              alto={48}
              onPress={() => concluir(Lockin.encerrarFoco())}
            />
          ) : (
            <Texto tam={15} cor="mut" className="text-center">Encerrar antes levaria 30 minutos. Terminar é mais rápido.</Texto>
          )}
        </>
      ) : (
        <>
          <View className="flex-row gap-1.5">
            {atalhos.map((a) => {
              const escolhido = a.fixo && a.n === min;
              return (
                <Toque
                  key={a.txt}
                  onPress={() => setMin(a.n)}
                  accessibilityLabel={a.aria}
                  className={`min-h-12 flex-1 items-center justify-center rounded-[14px] ${escolhido ? 'bg-ink' : 'bg-sunk'}`}
                >
                  <Texto fonte="semi" cor={escolhido ? 'bg' : 'ink'}>{a.txt}</Texto>
                </Toque>
              );
            })}
          </View>
          <Botao texto={`Começar ${min} min`} alto={60} disabled={faltaPermissao(p)} onPress={() => concluir(Lockin.comecarFoco(min))} />
          {faltaPermissao(p) ? (
            <Texto tam={15} cor="mut" className="text-center">O timer precisa das permissões de sobreposição e de acesso ao uso para bloquear.</Texto>
          ) : null}
        </>
      )}
    </Tela>
  );
}
