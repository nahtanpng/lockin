import '../global.css';
import { DarkTheme, DefaultTheme, Stack, ThemeProvider } from 'expo-router';
import * as SplashScreen from 'expo-splash-screen';
import { StatusBar } from 'expo-status-bar';
import * as SystemUI from 'expo-system-ui';
import { useEffect } from 'react';
import { GestureHandlerRootView } from 'react-native-gesture-handler';
import { Aviso } from '@/components/Aviso';
import { useConexao, usePainelOuNulo } from '@/lib/useLockin';

SplashScreen.preventAutoHideAsync();

export const unstable_settings = { anchor: '(tabs)' };

export default function Raiz() {
  useConexao();
  const painel = usePainelOuNulo();
  const pronto = painel !== null;
  const claro = painel?.tema === 'claro';
  const fundo = claro ? '#F4F1EA' : '#0B0B0B';

  useEffect(() => {
    if (!pronto) return;
    SystemUI.setBackgroundColorAsync(fundo);
    SplashScreen.hideAsync();
  }, [pronto, fundo]);

  if (!pronto) return null;
  const base = claro ? DefaultTheme : DarkTheme;
  return (
    <GestureHandlerRootView style={{ flex: 1 }}>
      <ThemeProvider value={{ ...base, colors: { ...base.colors, background: fundo } }}>
        <Stack screenOptions={{ headerShown: false, animation: 'fade' }}>
          <Stack.Protected guard={painel.configurado}>
            <Stack.Screen name="(tabs)" />
            <Stack.Screen name="espera" />
            <Stack.Screen name="permissoes" />
            <Stack.Screen name="semana" />
          </Stack.Protected>
          <Stack.Protected guard={!painel.configurado}>
            <Stack.Screen name="inicio" />
          </Stack.Protected>
        </Stack>
        <Aviso />
        <StatusBar style={claro ? 'dark' : 'light'} />
      </ThemeProvider>
    </GestureHandlerRootView>
  );
}
