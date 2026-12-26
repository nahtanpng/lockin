import type { ReactNode } from 'react';
import { Pressable, ScrollView, Text, TextInput, View, type PressableProps, type TextInputProps, type TextProps } from 'react-native';
import Svg, { Path } from 'react-native-svg';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { useCSSVariable } from 'uniwind';

const FONTES = {
  regular: 'font-regular',
  semi: 'font-semi',
  forte: 'font-forte',
  condSemi: 'font-cond-semi',
  cond: 'font-cond',
  extra: 'font-extra',
};
const CORES = {
  ink: 'text-ink',
  mut: 'text-mut',
  acc: 'text-acc',
  bg: 'text-bg',
  claro: 'text-claro',
  preto: 'text-preto',
};
export type Cor = keyof typeof CORES;

type TextoProps = TextProps & { fonte?: keyof typeof FONTES; cor?: Cor; tam?: number };

/** Texto em Archivo, com números de largura fixa para as contagens não tremerem. */
export function Texto({ fonte = 'regular', cor = 'ink', tam = 16, className = '', style, ...resto }: TextoProps) {
  const grande = tam >= 40;
  return (
    <Text
      maxFontSizeMultiplier={grande ? 1 : 1.3}
      className={`${FONTES[fonte]} ${CORES[cor]} ${className}`}
      style={[
        { fontSize: tam, fontVariant: ['tabular-nums'], includeFontPadding: false, letterSpacing: tam >= 24 ? tam * -0.02 : 0 },
        style,
      ]}
      {...resto}
    />
  );
}

/** Área que responde ao toque com o mesmo esmaecer em todo o app. */
export function Toque({ className = '', ...p }: PressableProps & { className?: string }) {
  return <Pressable accessibilityRole="button" className={`active:opacity-70 disabled:opacity-45 ${className}`} {...p} />;
}

type BotaoProps = {
  texto: string;
  onPress: () => void;
  estilo?: 'cheio' | 'azul' | 'suave' | 'claro' | 'contorno' | 'texto';
  cor?: Cor;
  alto?: number;
  disabled?: boolean;
};
const BOTOES: Record<NonNullable<BotaoProps['estilo']>, { caixa: string; cor: Cor; fonte: 'semi' | 'forte' }> = {
  cheio: { caixa: 'bg-ink', cor: 'bg', fonte: 'forte' },
  azul: { caixa: 'bg-prussia', cor: 'claro', fonte: 'forte' },
  suave: { caixa: 'bg-sunk', cor: 'ink', fonte: 'forte' },
  claro: { caixa: 'bg-claro', cor: 'preto', fonte: 'forte' },
  contorno: { caixa: 'border-2 border-claro', cor: 'claro', fonte: 'forte' },
  texto: { caixa: '', cor: 'ink', fonte: 'semi' },
};

export function Botao({ texto, onPress, estilo = 'cheio', cor, alto = 56, disabled }: BotaoProps) {
  const b = BOTOES[estilo];
  return (
    <Toque
      onPress={onPress}
      disabled={disabled}
      className={`items-center justify-center rounded-[18px] px-4 ${b.caixa}`}
      style={{ minHeight: alto }}
    >
      <Texto fonte={b.fonte} cor={cor ?? b.cor} tam={alto >= 60 ? 17 : 16} className="text-center">
        {texto}
      </Texto>
    </Toque>
  );
}

export function Tela({ children, espaco = 16 }: { children: ReactNode; espaco?: number }) {
  const { top } = useSafeAreaInsets();
  return (
    <ScrollView
      className="flex-1 bg-bg"
      contentContainerStyle={{ paddingTop: top + 12, paddingHorizontal: 24, paddingBottom: 24, gap: espaco }}
      showsVerticalScrollIndicator={false}
      keyboardShouldPersistTaps="handled"
    >
      {children}
    </ScrollView>
  );
}

export function Titulo({ children, nota }: { children: string; nota?: string }) {
  return (
    <View className="gap-1">
      <View className="min-h-11 justify-center">
        <Texto fonte="forte" tam={28} accessibilityRole="header">{children}</Texto>
      </View>
      {nota ? <Texto cor="mut">{nota}</Texto> : null}
    </View>
  );
}

/** Título de uma tela aberta a partir de outra. `antes` vai entre a seta e o nome. */
export function Cabecalho({ titulo, voltar, antes }: { titulo: string; voltar: () => void; antes?: ReactNode }) {
  const cores = useCores();
  return (
    <View className="min-h-11 flex-row items-center gap-2">
      <Toque onPress={voltar} accessibilityLabel="Voltar" className="-ml-3 size-11 items-center justify-center">
        <Svg width={24} height={24} viewBox="0 0 24 24" fill="none"><Path d="M15 4l-8 8 8 8" stroke={cores.ink} strokeWidth={2.2} /></Svg>
      </Toque>
      {antes}
      <Texto fonte="forte" tam={28} numberOfLines={1} className="ml-1 flex-1" accessibilityRole="header">{titulo}</Texto>
    </View>
  );
}

export function Campo({ rotulo, ...resto }: TextInputProps & { rotulo: string }) {
  const cores = useCores();
  return (
    <TextInput
      placeholder={rotulo}
      accessibilityLabel={rotulo}
      placeholderTextColor={cores.mut}
      selectionColor={cores.acc}
      autoCorrect={false}
      className="h-12 rounded-[14px] bg-sunk px-4 font-regular text-base text-ink"
      {...resto}
    />
  );
}

export const Subtitulo = ({ children }: { children: string }) => (
  <Texto fonte="forte" tam={18} accessibilityRole="header">{children}</Texto>
);

type Opcao<T> = { valor: T; nome: string };
export function Segmentado<T extends string>(p: {
  rotulo: string;
  opcoes: Opcao<T>[];
  valor: T;
  onMudar: (v: T) => void;
  cheio?: boolean;
}) {
  return (
    <View accessibilityLabel={p.rotulo} className="flex-row gap-1 rounded-[14px] bg-sunk p-1">
      {p.opcoes.map((o) => {
        const ligado = o.valor === p.valor;
        return (
          <Toque
            key={o.valor}
            onPress={() => p.onMudar(o.valor)}
            accessibilityState={{ selected: ligado }}
            className={`min-h-11 items-center justify-center rounded-[10px] ${p.cheio ? 'flex-1' : 'px-4'} ${ligado ? 'bg-ink' : ''}`}
          >
            <Texto fonte="semi" tam={15} cor={ligado ? 'bg' : 'ink'}>{o.nome}</Texto>
          </Toque>
        );
      })}
    </View>
  );
}

export function Passo(p: { valor: string; tam: number; largura: number; lado: number; menos: () => void; mais: () => void; aria: string }) {
  const botao = (sinal: string, nome: string, acao: () => void) => (
    <Toque
      onPress={acao}
      accessibilityLabel={`${nome} ${p.aria}`}
      className="items-center justify-center rounded-full bg-sunk"
      style={{ width: p.lado, height: p.lado }}
    >
      <Texto tam={24}>{sinal}</Texto>
    </Toque>
  );
  return (
    <View className="flex-row items-center gap-1">
      {botao('−', 'Diminuir', p.menos)}
      <Texto fonte="cond" tam={p.tam} accessibilityLiveRegion="polite" className="text-center" style={{ width: p.largura }}>
        {p.valor}
      </Texto>
      {botao('+', 'Aumentar', p.mais)}
    </View>
  );
}

/** Cores do tema para propriedades de SVG, que não aceitam classes. */
export function useCores() {
  const [bg, ink, mut, line, acc] = useCSSVariable(['--color-bg', '--color-ink', '--color-mut', '--color-line', '--color-acc']);
  return { bg: String(bg), ink: String(ink), mut: String(mut), line: String(line), acc: String(acc) };
}
