import { router } from 'expo-router';
import { Botao, Tela, Titulo } from '@/components/base';
import { ListaPermissoes } from '@/components/ListaPermissoes';
import { usePainel } from '@/lib/useLockin';

export default function Permissoes() {
  const tudo = Object.values(usePainel().permissoes).every(Boolean);
  return (
    <Tela>
      <Titulo nota="O Lock!n só funciona com as duas primeiras.">Permissões</Titulo>
      <ListaPermissoes />
      <Botao texto={tudo ? 'Pronto' : 'Voltar'} estilo={tudo ? 'cheio' : 'suave'} onPress={() => (router.canGoBack() ? router.back() : router.replace('/'))} />
    </Tela>
  );
}
