import { useState } from 'react';
import { SectionList, TextInput, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { Subtitulo, Texto, Titulo, Toque, useCores } from '@/components/base';
import { LinhaApp } from '@/components/LinhaApp';
import { rel } from '@/lib/formato';
import { concluir, mudar, usePainel, usePassou, type AppMedido } from '@/lib/useLockin';

const simples = (s: string) => s.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase();
const livre = (a: AppMedido) => a.regra === 'LIVRE' && !a.horarios.length;

export default function Bloqueios() {
  const p = usePainel();
  const cores = useCores();
  const { top } = useSafeAreaInsets();
  const [busca, setBusca] = useState('');
  const passou = usePassou(p.espera !== null || p.apps.some((a) => a.livreMs !== null));

  const termo = simples(busca.trim());
  const visiveis = p.apps.filter((a) => !a.fixo && simples(a.nome).includes(termo));
  const grupos = [
    { title: 'Bloqueados', data: visiveis.filter((a) => a.regra === 'BLOQUEADO') },
    { title: 'Com limite ou horário', data: visiveis.filter((a) => a.regra !== 'BLOQUEADO' && !livre(a)) },
    { title: 'Livres', data: visiveis.filter(livre) },
  ].filter((g) => g.data.length);

  const acao = (a: AppMedido) => {
    if (p.espera?.id === a.id) {
      const falta = 1_800_000 - p.espera.passouMs - passou;
      return { texto: falta > 0 ? rel(falta) : 'Decidir', aria: 'Ver espera de', caixa: 'bg-prussia', cor: 'claro' as const, agir: () => concluir('ESPERA') };
    }
    if (livre(a)) {
      return { texto: 'Bloquear', aria: 'Bloquear', caixa: 'bg-ink', cor: 'bg' as const, agir: () => mudar(a.id, { regra: 'BLOQUEADO' }, `${a.nome} bloqueado.`) };
    }
    return { texto: 'Liberar', aria: 'Liberar', caixa: 'bg-sunk', cor: 'ink' as const, agir: () => mudar(a.id, { regra: 'LIVRE', horarios: [] }, `${a.nome} liberado.`) };
  };

  return (
    <SectionList
      className="flex-1 bg-bg"
      contentContainerStyle={{ paddingTop: top + 12, paddingHorizontal: 24, paddingBottom: 24 }}
      showsVerticalScrollIndicator={false}
      keyboardShouldPersistTaps="handled"
      stickySectionHeadersEnabled={false}
      sections={grupos}
      keyExtractor={(a) => a.id}
      ListHeaderComponent={
        <View className="gap-4">
          <Titulo nota="Bloquear vale na hora. Liberar leva 30 minutos.">Bloqueios</Titulo>
          <TextInput
            value={busca}
            onChangeText={setBusca}
            placeholder="Buscar app"
            accessibilityLabel="Buscar app"
            placeholderTextColor={cores.mut}
            selectionColor={cores.acc}
            autoCorrect={false}
            className="h-12 rounded-[14px] bg-sunk px-4 font-regular text-base text-ink"
          />
        </View>
      }
      ListEmptyComponent={<Texto cor="mut" className="mt-4">Nenhum app com esse nome.</Texto>}
      renderSectionHeader={({ section }) => <View className="mt-6"><Subtitulo>{section.title}</Subtitulo></View>}
      renderItem={({ item }) => {
        const b = acao(item);
        return (
          <LinhaApp app={item} passou={passou} de="bloqueios">
            <Toque
              onPress={b.agir}
              accessibilityLabel={`${b.aria} ${item.nome}`}
              className={`min-h-11 min-w-[92px] items-center justify-center rounded-full px-3.5 ${b.caixa}`}
            >
              <Texto fonte="semi" tam={15} cor={b.cor}>{b.texto}</Texto>
            </Toque>
          </LinhaApp>
        );
      }}
    />
  );
}
