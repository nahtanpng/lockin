import { router } from 'expo-router';
import type { ReactNode } from 'react';
import { View } from 'react-native';
import { Botao, Passo, Segmentado, Tela, Texto, Titulo, Toque } from '@/components/base';
import { dur, minutosAcima } from '@/lib/formato';
import { concluir, faltaPermissao, Lockin, usePainel, usePassou } from '@/lib/useLockin';

export default function Ajustes() {
  const p = usePainel();
  const passou = usePassou(p.pausaMs !== null);
  const falta = faltaPermissao(p);

  let c = {
    titulo: 'Proteção desligada',
    texto: 'O tempo segue sendo medido, mas nenhum app é bloqueado.',
    botao: 'Ligar agora',
    agir: (): unknown => concluir(Lockin.ligarProtecao(), 'Proteção ativa.'),
  };
  if (p.pausaMs !== null) {
    c = { ...c, titulo: 'Proteção pausada', texto: `Volta sozinha em ${minutosAcima(p.pausaMs - passou)} min.` };
  } else if (falta) {
    c = { titulo: 'Falta permissão', texto: 'Sem ela, o Lock!n não consegue medir nem bloquear.', botao: 'Ver permissões', agir: () => router.push('/permissoes') };
  } else if (p.protecao) {
    c = {
      titulo: 'Proteção ativa',
      texto: 'Para desligar, você espera 30 minutos. Os bloqueios continuam até lá.',
      botao: p.espera?.id === 'tudo' ? 'Ver espera' : 'Desligar proteção',
      agir: () => concluir(Lockin.desligarProtecao()),
    };
  }
  const ativa = p.protecao && !falta;
  const meta = (m: number) => () => concluir(Lockin.ajustar(m, null, null, null, null));

  return (
    <Tela espaco={20}>
      <Titulo>Ajustes</Titulo>
      <View className={`gap-4 rounded-[20px] px-5 pb-5 pt-6 ${ativa ? 'bg-prussia' : 'bg-sunk'}`}>
        <Texto fonte="extra" tam={56} cor={ativa ? 'claro' : 'ink'} accessibilityRole="header">{c.titulo}</Texto>
        <Texto cor={ativa ? 'claro' : 'ink'}>{c.texto}</Texto>
        <Toque onPress={c.agir} className={`min-h-[52px] items-center justify-center rounded-2xl border-2 ${ativa ? 'border-claro' : 'border-ink'}`}>
          <Texto fonte="forte" cor={ativa ? 'claro' : 'ink'}>{c.botao}</Texto>
        </Toque>
      </View>
      <View>
        <Linha nome="Meta por dia">
          <Passo valor={dur(p.meta)} tam={24} largura={76} lado={44} aria="meta em 30 minutos" menos={meta(p.meta - 30)} mais={meta(p.meta + 30)} />
        </Linha>
        <Linha nome="Avisos da meta do dia">
          <Chave nome="Avisos da meta do dia" ligada={p.avisoMeta} onMudar={(v) => concluir(Lockin.ajustar(null, null, null, null, v))} />
        </Linha>
        <Linha nome="Avisar 5 min antes do limite">
          <Chave nome="Avisar 5 minutos antes do limite" ligada={p.aviso} onMudar={(v) => concluir(Lockin.ajustar(null, v, null, null, null))} />
        </Linha>
        <Linha nome="Resumo aos domingos, às 20h">
          <Chave nome="Resumo da semana aos domingos" ligada={p.resumo} onMudar={(v) => concluir(Lockin.ajustar(null, null, null, v, null))} />
        </Linha>
        <Linha nome="Tema">
          <Segmentado
            rotulo="Tema"
            opcoes={[{ valor: 'claro', nome: 'Claro' }, { valor: 'escuro', nome: 'Escuro' }]}
            valor={p.tema}
            onMudar={(t) => concluir(Lockin.ajustar(null, null, t, null, null))}
          />
        </Linha>
        <Toque onPress={() => router.push('/permissoes')} className="min-h-[72px] flex-row items-center justify-between">
          <Texto fonte="semi">Permissões</Texto>
          <Texto tam={15} cor="mut">{Object.values(p.permissoes).filter(Boolean).length} de 4</Texto>
        </Toque>
      </View>
      {p.depuracao ? (
        <Botao
          texto={p.fator === 1 ? 'Teste: acelerar 60×' : 'Teste: voltar ao tempo real'}
          estilo="suave"
          onPress={() => Lockin.acelerar(p.fator === 1 ? 60 : 1)}
        />
      ) : null}
    </Tela>
  );
}

const Linha = ({ nome, children }: { nome: string; children: ReactNode }) => (
  <View className="min-h-[72px] flex-row items-center justify-between gap-4 border-b-2 border-sunk">
    <Texto fonte="semi" className="flex-1">{nome}</Texto>
    {children}
  </View>
);

const Chave = ({ nome, ligada, onMudar }: { nome: string; ligada: boolean; onMudar: (v: boolean) => void }) => (
  <Toque
    accessibilityRole="switch"
    accessibilityState={{ checked: ligada }}
    accessibilityLabel={nome}
    onPress={() => onMudar(!ligada)}
    className="h-11 justify-center"
  >
    <View className={`h-[34px] w-[60px] rounded-full p-1 ${ligada ? 'items-end bg-acc' : 'items-start bg-mut'}`}>
      <View className="size-[26px] rounded-full bg-bg" />
    </View>
  </Toque>
);
