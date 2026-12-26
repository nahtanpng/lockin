import { router, useLocalSearchParams } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';
import { Botao, Cabecalho, Campo, Subtitulo, Texto } from '@/components/base';
import { paraMudanca, SeletorRegra, type RegraDoDia } from '@/components/EditorRegra';
import { ListaEscolha } from '@/components/ListaEscolha';
import { afrouxa, avisar, atualizar, concluir, Lockin, usePainel, type GrupoMedido } from '@/lib/useLockin';

/** Cria um grupo ou, com `id`, muda o nome e os apps de um que existe. */
export default function EditarGrupo() {
  // As abas mantêm a tela montada: `vez` muda a cada abertura e descarta o rascunho anterior.
  const { id, vez } = useLocalSearchParams<{ id?: string; vez?: string }>();
  const grupo = usePainel().grupos.find((g) => g.id === id);
  return <Formulario key={`${id} ${vez}`} grupo={grupo} />;
}

function Formulario({ grupo }: { grupo: GrupoMedido | undefined }) {
  const p = usePainel();
  const [nome, setNome] = useState(grupo?.nome ?? '');
  const [regra, setRegra] = useState<RegraDoDia>({ regra: 'LIMITE', lim: 45 });
  const [escolhidos, setEscolhidos] = useState<string[]>(grupo?.membros ?? []);
  const alternar = (app: string) => setEscolhidos((x) => (x.includes(app) ? x.filter((y) => y !== app) : [...x, app]));

  const antes = grupo?.membros ?? [];
  const entram = escolhidos.filter((a) => !antes.includes(a));
  const saem = antes.filter((a) => !escolhidos.includes(a));
  const solta = !!grupo && saem.length > 0 && afrouxa(grupo.id, { tirar: saem });
  const valido = nome.trim() !== '' && escolhidos.length > 0;
  const voltar = () => (grupo ? router.navigate({ pathname: '/grupo/[id]', params: { id: grupo.id } }) : router.navigate('/bloqueios'));

  const criar = async () => {
    const id = Lockin.criarGrupo(nome, escolhidos, JSON.stringify(paraMudanca(regra)));
    await atualizar();
    if (!id) return avisar('Não deu para criar o grupo.');
    avisar('Grupo criado. Já está valendo.');
    router.navigate({ pathname: '/grupo/[id]', params: { id } });
  };
  const salvar = async (g: GrupoMedido) => {
    if (nome.trim() !== g.nome) Lockin.renomearGrupo(g.id, nome);
    // Quem entra vale na hora, então não fica preso à espera de quem sai.
    if (entram.length) Lockin.mudar(g.id, JSON.stringify({ por: entram }));
    voltar();
    if (saem.length) await concluir(Lockin.mudar(g.id, JSON.stringify({ tirar: saem })), 'Grupo salvo.');
    else {
      await atualizar();
      avisar('Grupo salvo.');
    }
  };

  let nota = grupo ? 'Colocar app vale na hora.' : 'Vale na hora. O tempo dos apps é somado.';
  if (!nome.trim()) nota = 'Dê um nome ao grupo.';
  else if (!escolhidos.length) nota = grupo ? 'Para esvaziar, volte e use Apagar grupo.' : 'Escolha pelo menos um app.';
  else if (solta) nota = 'Quem sai continua no grupo até a espera acabar.';

  return (
    <View className="flex-1 bg-bg">
      <ListaEscolha
        apps={p.apps}
        escolhidos={escolhidos}
        alternar={alternar}
        impedido={(a) => (a.grupo && !antes.includes(a.id) ? `Já está no grupo ${a.grupo}` : null)}
        topo={
          <View className="gap-4">
            <Cabecalho titulo={grupo ? 'Editar grupo' : 'Novo grupo'} voltar={voltar} />
            <Campo rotulo="Nome do grupo" value={nome} onChangeText={setNome} maxLength={24} />
            {grupo ? null : <SeletorRegra valor={regra} onMudar={setRegra} />}
            <Subtitulo>Apps do grupo</Subtitulo>
          </View>
        }
      />
      <View className="gap-2 border-t-2 border-sunk px-6 py-3">
        <Texto tam={14} cor="mut" className="text-center">{nota}</Texto>
        <Botao
          texto={grupo ? (solta ? 'Pedir mudança (30 min de espera)' : 'Salvar') : 'Criar grupo'}
          estilo={solta ? 'azul' : 'cheio'}
          disabled={!valido}
          onPress={() => (grupo ? salvar(grupo) : criar())}
        />
      </View>
    </View>
  );
}
