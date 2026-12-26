import { Tabs } from 'expo-router/js-tabs';
import { Navegacao } from '@/components/Navegacao';

export default function Abas() {
  return (
    <Tabs tabBar={() => <Navegacao />} backBehavior="history" screenOptions={{ headerShown: false }}>
      <Tabs.Screen name="index" />
      <Tabs.Screen name="bloqueios" />
      <Tabs.Screen name="timer" />
      <Tabs.Screen name="ajustes" />
      <Tabs.Screen name="app/[id]" />
      <Tabs.Screen name="grupo/[id]" />
      <Tabs.Screen name="grupo/editar" />
    </Tabs>
  );
}
