import { Image, View } from 'react-native';
import Svg, { Path } from 'react-native-svg';
import { sigla } from '@/lib/formato';
import { useIcone, type AppMedido } from '@/lib/useLockin';
import { Texto, useCores } from './base';

/** Ícone real do app; as iniciais aparecem enquanto ele carrega. Barrado, esmaece e ganha um cadeado. */
export function IconeApp({ app }: { app: AppMedido }) {
  const uri = useIcone(app.id);
  const cores = useCores();
  return (
    <View className="size-10" importantForAccessibility="no-hide-descendants">
      {uri ? (
        <Image source={{ uri }} fadeDuration={0} className={`size-10 ${app.barrado ? 'opacity-40' : ''}`} />
      ) : (
        <View className="size-10 items-center justify-center rounded-[10px] bg-sunk">
          <Texto fonte="forte" tam={15}>{sigla(app.nome)}</Texto>
        </View>
      )}
      {app.barrado ? (
        <View className="absolute -bottom-1 -right-1 size-5 items-center justify-center rounded-full border-2 border-bg bg-acc">
          <Svg width={10} height={10} viewBox="4 3 16 18" fill="none">
            <Path d="M5 11h14v9H5z" fill={cores.bg} />
            <Path d="M8 11V8a4 4 0 0 1 8 0v3" stroke={cores.bg} strokeWidth={2.6} />
          </Svg>
        </View>
      ) : null}
    </View>
  );
}
