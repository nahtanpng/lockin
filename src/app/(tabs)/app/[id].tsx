import { router, useLocalSearchParams } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';
import Svg, { Path } from 'react-native-svg';
import { Botao, Passo, Segmentado, Subtitulo, Tela, Texto, Toque, useCores } from '@/components/base';
import { FolhaHorario } from '@/components/FolhaHorario';
import { IconeApp } from '@/components/IconeApp';
import { DIAS_CURTOS, diasTxt, dur, faixa } from '@/lib/formato';
import { afrouxa, Lockin, mudar, usePainel, type AppMedido, type NomeRegra } from '@/lib/useLockin';

const REGRAS: { valor: NomeRegra; nome: string }[] = [
  { valor: 'LIVRE', nome: 'Sem limite' },
  { valor: 'LIMITE', nome: 'Limite' },
  { valor: 'BLOQUEADO', nome: 'Bloqueado' },
];

export default function Detalhe() {
  const { id, de } = useLocalSearchParams<{ id: string; de?: string }>();
  const app = usePainel().apps.find((a) => a.id === id);
  if (!app) return <Tela><Texto cor="mut">Este app não está mais instalado.</Texto></Tela>;
  // A chave descarta o rascunho ao trocar de app.
  return <DetalheApp key={app.id} app={app} voltar={() => router.navigate(de === 'bloqueios' ? '/bloqueios' : '/')} />;
}

function DetalheApp({ app, voltar }: { app: AppMedido; voltar: () => void }) {
  const p = usePainel();
  const cores = useCores();
  const [rascunho, setRascunho] = useState<{ regra: NomeRegra; lim: number } | null>(null);
  const [folha, setFolha] = useState<number | null>(null);

  const r = rascunho ?? { regra: app.regra, lim: app.lim };
  const mudou = r.regra !== app.regra || (r.regra === 'LIMITE' && r.lim !== app.lim);
  const mudanca = r.regra === 'LIMITE' ? { regra: r.regra, lim: r.lim } : { regra: r.regra };
  const solta = mudou && afrouxa(app.id, mudanca);
  const media = app.semana.reduce((a, b) => a + b, 0) / 6;

  return (
    <Tela>
      <View className="min-h-11 flex-row items-center gap-2">
        <Toque onPress={voltar} accessibilityLabel="Voltar" className="-ml-3 size-11 items-center justify-center">
          <Svg width={24} height={24} viewBox="0 0 24 24" fill="none"><Path d="M15 4l-8 8 8 8" stroke={cores.ink} strokeWidth={2.2} /></Svg>
        </Toque>
        <IconeApp app={app} />
        <Texto fonte="forte" tam={28} numberOfLines={1} className="ml-1 flex-1" accessibilityRole="header">{app.nome}</Texto>
      </View>
      <View className="flex-row items-end justify-between gap-4">
        <Texto fonte="extra" tam={104} adjustsFontSizeToFit numberOfLines={1} className="shrink">{dur(app.uso)}</Texto>
        <Texto tam={15} cor="mut" className="mb-3 max-w-[110px] text-right">média de {dur(media)} em 6 dias</Texto>
      </View>
      <Semana app={app} />

      {app.fixo ? (
        <Texto cor="mut">O telefone fica sempre aberto, até com o timer ligado.</Texto>
      ) : (
        <>
          <View className="gap-3">
            <Subtitulo>Uso por dia</Subtitulo>
            <Segmentado cheio rotulo="Uso por dia" opcoes={REGRAS} valor={r.regra} onMudar={(regra) => setRascunho({ ...r, regra })} />
            {r.regra === 'LIMITE' ? (
              <View className="min-h-14 flex-row items-center justify-between">
                <Texto>Por dia</Texto>
                <Passo
                  valor={dur(r.lim)} tam={30} largura={100} lado={48} aria="15 minutos"
                  menos={() => setRascunho({ ...r, lim: Math.max(15, r.lim - 15) })}
                  mais={() => setRascunho({ ...r, lim: Math.min(240, r.lim + 15) })}
                />
              </View>
            ) : null}
            {mudou ? (
              <>
                <Botao
                  texto={solta ? 'Pedir mudança (30 min de espera)' : 'Salvar'}
                  estilo={solta ? 'azul' : 'cheio'}
                  onPress={async () => { if (await mudar(app.id, mudanca, 'Regra salva.')) setRascunho(null); }}
                />
                <Texto tam={14} cor="mut">{solta ? 'A regra atual continua valendo até a espera acabar.' : 'Vale na hora.'}</Texto>
              </>
            ) : null}
          </View>
          {r.regra === 'BLOQUEADO' ? null : (
            <View>
              <Subtitulo>Horários bloqueados</Subtitulo>
              {app.horarios.map((h, i) => (
                <Toque
                  key={i}
                  onPress={() => setFolha(i)}
                  accessibilityLabel={`Editar horário das ${faixa(h)}, ${diasTxt(h.dias)}`}
                  className="min-h-[52px] flex-row items-center justify-between gap-3 border-b-2 border-sunk"
                >
                  <Texto fonte="condSemi" tam={24}>{faixa(h)}</Texto>
                  <Texto tam={15} cor="mut" className="shrink text-right">{diasTxt(h.dias)}</Texto>
                </Toque>
              ))}
              <Toque onPress={() => setFolha(-1)} className="min-h-12 justify-center">
                <Texto fonte="semi">+ Adicionar horário</Texto>
              </Toque>
            </View>
          )}
          {app.barrado && p.permissoes.acessibilidade ? (
            <Toque onPress={() => Lockin.previa(app.id)} className="min-h-11 justify-center">
              <Texto fonte="semi" tam={15} className="underline">Ver a tela de bloqueio</Texto>
            </Toque>
          ) : null}
        </>
      )}
      {folha === null ? null : <FolhaHorario app={app} indice={folha} fechar={() => setFolha(null)} />}
    </Tela>
  );
}

function Semana({ app }: { app: AppMedido }) {
  const valores = [...app.semana, app.uso];
  const topo = Math.max(1, ...valores);
  const hoje = new Date().getDay();
  return (
    <View className="h-[132px] flex-row items-end gap-2">
      {valores.map((v, i) => {
        const ehHoje = i === 6;
        const altura = Math.max(3, (v / topo) * 80);
        const passou = app.regra === 'LIMITE' && v > app.lim ? 1 - app.lim / v : 0;
        const cor = ehHoje ? 'ink' : 'mut';
        return (
          <View key={i} className="flex-1 items-center gap-1" accessible>
            <Texto fonte="condSemi" tam={13} cor={cor} numberOfLines={1}>{dur(v).replace(' min', 'm')}</Texto>
            <View className={`w-full ${ehHoje ? 'bg-ink' : 'bg-line'}`} style={{ height: altura }}>
              <View className="w-full bg-acc" style={{ height: altura * passou }} />
            </View>
            <Texto tam={13} cor={cor}>{ehHoje ? 'hoje' : DIAS_CURTOS[(hoje + 1 + i) % 7]}</Texto>
          </View>
        );
      })}
    </View>
  );
}
