import { router } from 'expo-router';
import { useState } from 'react';
import { SectionList, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { Campo, Subtitulo, Texto, Titulo, Toque } from '@/components/base';
import { LinhaApp } from '@/components/LinhaApp';
import { LinhaGrupo } from '@/components/LinhaGrupo';
import { rel, simples } from '@/lib/formato';
import { alvos, concluir, mudar, usePainel, usePassou, type AppMedido } from '@/lib/useLockin';

const livre = (a: AppMedido) => a.regra === 'LIVRE' && !a.horarios.length;

export default function Bloqueios() {
  const p = usePainel();
  const { top } = useSafeAreaInsets();
  const [busca, setBusca] = useState('');
  const passou = usePassou(p.espera !== null || alvos(p).some((a) => a.livreMs !== null));

  const termo = simples(busca.trim());
  const visiveis = p.apps.filter((a) => !a.fixo && simples(a.nome).includes(termo));
  const secoes = [
    { title: 'Bloqueados', data: visiveis.filter((a) => a.regra === 'BLOQUEADO') },
    { title: 'Com limite, horário ou grupo', data: visiveis.filter((a) => a.regra !== 'BLOQUEADO' && (!livre(a) || a.grupo)) },
    { title: 'Livres', data: visiveis.filter((a) => livre(a) && !a.grupo) },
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
      sections={secoes}
      keyExtractor={(a) => a.id}
      ListHeaderComponent={
        <View className="gap-4">
          <Titulo nota="Bloquear vale na hora. Liberar leva 30 minutos.">Bloqueios</Titulo>
          <Campo rotulo="Buscar app" value={busca} onChangeText={setBusca} />
          {termo ? null : (
            <View className="mt-2">
              <Subtitulo>Grupos</Subtitulo>
              {p.grupos.length ? null : <Texto tam={15} cor="mut" className="mt-1">Junte apps, como os de redes sociais, sob um limite só.</Texto>}
              {p.grupos.map((g) => <LinhaGrupo key={g.id} grupo={g} passou={passou} />)}
              <Toque onPress={() => router.navigate({ pathname: '/grupo/editar', params: { id: '', vez: Date.now() } })} className="min-h-12 justify-center">
                <Texto fonte="semi">+ Criar grupo</Texto>
              </Toque>
            </View>
          )}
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
