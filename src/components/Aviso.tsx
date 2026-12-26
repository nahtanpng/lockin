import { View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { useAviso } from '@/lib/useLockin';
import { Texto } from './base';

export function Aviso() {
  const texto = useAviso();
  const { top } = useSafeAreaInsets();
  if (!texto) return null;
  return (
    <View pointerEvents="none" accessibilityLiveRegion="polite" className="absolute inset-x-6 rounded-[14px] bg-ink px-[18px] py-3.5" style={{ top: top + 12 }}>
      <Texto fonte="semi" tam={15} cor="bg">{texto}</Texto>
    </View>
  );
}
