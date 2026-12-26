import { router } from 'expo-router';
import { PermissionsAndroid, Platform, View } from 'react-native';
import { Botao, Tela, Texto, Titulo, Toque } from '@/components/base';
import { atualizar, Lockin, usePainel, type Permissao } from '@/lib/useLockin';

const LISTA: { id: Permissao; nome: string; texto: string }[] = [
  { id: 'acessibilidade', nome: 'Acessibilidade', texto: 'Para perceber quando um app bloqueado abre. O Lock!n lê só o nome do app, nunca o que está na tela.' },
  { id: 'uso', nome: 'Acesso ao uso', texto: 'Para medir quanto tempo cada app ficou aberto. Nada sai do seu celular.' },
  { id: 'notificacoes', nome: 'Notificações', texto: 'Para avisar quando a espera acabar e antes do limite.' },
  { id: 'bateria', nome: 'Rodar em segundo plano', texto: 'Para o Android não encerrar o bloqueio para economizar bateria.' },
];

async function permitir(id: Permissao) {
  if (id !== 'notificacoes') return Lockin.abrirPermissao(id);
  if (Number(Platform.Version) >= 33) {
    const r = await PermissionsAndroid.request('android.permission.POST_NOTIFICATIONS');
    if (r === 'granted') return void atualizar();
  }
  Lockin.abrirPermissao('app');
}

export default function Permissoes() {
  const { permissoes } = usePainel();
  const tudo = LISTA.every((x) => permissoes[x.id]);
  return (
    <Tela>
      <Titulo nota="O Lock!n só funciona com as duas primeiras.">Permissões</Titulo>
      <View>
        {LISTA.map((x) => (
          <View key={x.id} className="flex-row items-center gap-4 border-b-2 border-sunk py-4">
            <View className="flex-1 gap-1">
              <Texto fonte="semi">{x.nome}</Texto>
              <Texto tam={14} cor="mut">{x.texto}</Texto>
            </View>
            {permissoes[x.id] ? (
              <Texto fonte="semi" tam={15} cor="acc" className="min-w-[92px] text-center">Ativa</Texto>
            ) : (
              <Toque onPress={() => permitir(x.id)} accessibilityLabel={`Permitir ${x.nome}`} className="min-h-11 min-w-[92px] items-center justify-center rounded-full bg-ink px-3.5">
                <Texto fonte="semi" tam={15} cor="bg">Permitir</Texto>
              </Toque>
            )}
          </View>
        ))}
      </View>
      {permissoes.acessibilidade ? null : (
        <View className="gap-2 rounded-[20px] bg-sunk p-5">
          <Texto fonte="forte">O Android disse “configuração restrita”?</Texto>
          <Texto tam={15}>Abra os dados do app, toque nos três pontos no canto e em “Permitir configurações restritas”. Depois volte aqui.</Texto>
          <Toque onPress={() => Lockin.abrirPermissao('app')} className="min-h-11 justify-center">
            <Texto fonte="semi" tam={15} className="underline">Abrir dados do app</Texto>
          </Toque>
        </View>
      )}
      <Botao texto={tudo ? 'Pronto' : 'Voltar'} estilo={tudo ? 'cheio' : 'suave'} onPress={() => (router.canGoBack() ? router.back() : router.replace('/'))} />
    </Tela>
  );
}
