import { DateTimePickerAndroid } from '@react-native-community/datetimepicker';
import { useState } from 'react';
import { Modal, Pressable, ScrollView, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { dur, relogio } from '@/lib/formato';
import { reguaDoDia } from '@/lib/geometria';
import { afrouxa, mudar, type AppMedido, type Horario } from '@/lib/useLockin';
import { Barras } from './Barras';
import { Botao, Texto, Toque, useCores } from './base';

const DIAS = [
  [1, 'S', 'Segunda'], [2, 'T', 'Terça'], [3, 'Q', 'Quarta'], [4, 'Q', 'Quinta'],
  [5, 'S', 'Sexta'], [6, 'S', 'Sábado'], [0, 'D', 'Domingo'],
] as const;

const NOVO: Horario = { de: 14 * 60, ate: 17 * 60, dias: [1, 2, 3, 4, 5] };

/** Cria (`indice` -1) ou edita um horário bloqueado. */
export function FolhaHorario({ app, indice, fechar }: { app: AppMedido; indice: number; fechar: () => void }) {
  const { bottom } = useSafeAreaInsets();
  const cores = useCores();
  const novo = indice < 0;
  const [h, setH] = useState<Horario>(app.horarios[indice] ?? NOVO);

  const vazio = !h.dias.length;
  const igual = h.de === h.ate;
  const invalido = vazio || igual;
  const lista = novo ? [...app.horarios, h] : app.horarios.map((x, i) => (i === indice ? h : x));
  const solta = !invalido && afrouxa(app.id, { horarios: lista });
  const regua = reguaDoDia(h.de, h.ate);

  let nota = app.regra === 'LIMITE' ? `Fora dele, vale o limite de ${dur(app.lim)} por dia.` : 'Fora dele, o app fica sem limite.';
  if (app.regra === 'BLOQUEADO') nota = 'Por enquanto o app segue bloqueado o dia todo.';
  if (vazio) nota = 'Escolha pelo menos um dia.';
  else if (igual) nota = 'O início e o fim precisam ser diferentes.';
  else if (solta) nota = 'O horário atual continua valendo até a espera acabar.';
  else if (h.de > h.ate) nota = `Termina no dia seguinte. ${nota}`;

  const enviar = async (horarios: Horario[]) => {
    fechar();
    await mudar(app.id, { horarios }, 'Horário salvo. Já está valendo.');
  };
  const escolher = (campo: 'de' | 'ate') => {
    const value = new Date();
    value.setHours(Math.floor(h[campo] / 60), h[campo] % 60, 0, 0);
    DateTimePickerAndroid.open({
      value,
      mode: 'time',
      is24Hour: true,
      onValueChange: (_, d) => setH((x) => ({ ...x, [campo]: d.getHours() * 60 + d.getMinutes() })),
    });
  };
  const trocarDia = (d: number) =>
    setH((x) => ({ ...x, dias: x.dias.includes(d) ? x.dias.filter((y) => y !== d) : [...x.dias, d] }));

  return (
    <Modal transparent animationType="fade" statusBarTranslucent navigationBarTranslucent onRequestClose={fechar}>
      <View className="flex-1 justify-end bg-black/60">
        <Pressable className="absolute inset-0" onPress={fechar} accessibilityLabel="Fechar" />
        <ScrollView
          className="max-h-[92%] grow-0 rounded-t-[28px] bg-bg"
          contentContainerStyle={{ gap: 20, paddingTop: 28, paddingHorizontal: 24, paddingBottom: Math.max(bottom, 16) + 8 }}
        >
          <Texto fonte="forte" tam={24} accessibilityRole="header">
            {novo ? `Novo horário para ${app.nome}` : `Editar horário de ${app.nome}`}
          </Texto>
          <View className="gap-1.5">
            <Barras altura={48} tracos={[{ d: regua.fora, cor: cores.line, espessura: 4 }, { d: regua.dentro, cor: cores.acc, espessura: 5 }]} />
            <View className="flex-row justify-between" importantForAccessibility="no-hide-descendants">
              {['0h', '6h', '12h', '18h', '24h'].map((t) => <Texto key={t} tam={13} cor="mut">{t}</Texto>)}
            </View>
          </View>
          <View className="flex-row gap-3">
            {([['de', 'Das'], ['ate', 'Até']] as const).map(([campo, nome]) => (
              <View key={campo} className="flex-1 gap-1.5">
                <Texto fonte="semi" tam={15}>{nome}</Texto>
                <Toque
                  onPress={() => escolher(campo)}
                  accessibilityLabel={`${nome} ${relogio(h[campo])}`}
                  className="h-14 justify-center rounded-[14px] bg-sunk px-3.5"
                >
                  <Texto fonte="forte" tam={22}>{relogio(h[campo])}</Texto>
                </Toque>
              </View>
            ))}
          </View>
          <View className="flex-row gap-[5px]" accessibilityLabel="Dias da semana">
            {DIAS.map(([d, letra, nome]) => {
              const ligado = h.dias.includes(d);
              return (
                <Toque
                  key={d}
                  onPress={() => trocarDia(d)}
                  accessibilityLabel={nome}
                  accessibilityState={{ selected: ligado }}
                  className={`h-11 flex-1 items-center justify-center rounded-full ${ligado ? 'bg-ink' : 'bg-sunk'}`}
                >
                  <Texto fonte="forte" tam={15} cor={ligado ? 'bg' : 'ink'}>{letra}</Texto>
                </Toque>
              );
            })}
          </View>
          <Texto tam={15} cor="mut" accessibilityLiveRegion="polite">{nota}</Texto>
          <View className="gap-1">
            <Botao
              texto={solta ? 'Pedir mudança (30 min de espera)' : novo ? 'Bloquear neste horário' : 'Salvar'}
              estilo={solta ? 'azul' : 'cheio'}
              disabled={invalido}
              onPress={() => enviar(lista)}
            />
            {novo ? null : (
              <Botao texto="Remover (30 min de espera)" estilo="texto" alto={48} onPress={() => enviar(app.horarios.filter((_, i) => i !== indice))} />
            )}
            <Botao texto="Voltar" estilo="texto" alto={48} onPress={fechar} />
          </View>
        </ScrollView>
      </View>
    </Modal>
  );
}
