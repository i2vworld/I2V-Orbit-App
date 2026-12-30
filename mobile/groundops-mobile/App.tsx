import { Roboto_400Regular } from '@expo-google-fonts/roboto/400Regular';
import { Roboto_700Bold } from '@expo-google-fonts/roboto/700Bold';
import { useFonts } from 'expo-font';
import { NavigationBar } from 'expo-navigation-bar';
import { StatusBar } from 'expo-status-bar';
import { SafeAreaProvider } from 'react-native-safe-area-context';
import ScreenLoader from './src/components/common/ScreenLoader';
import ToastHost from './src/components/common/ToastHost';
import { AuthProvider } from './src/contexts/AuthContext';
import { SyncProvider } from './src/contexts/SyncContext';
import { ToastProvider } from './src/contexts/ToastContext';
import RootNavigator from './src/navigation/RootNavigator';

export default function App() {
  const [fontsLoaded, fontError] = useFonts({
    Roboto_400Regular,
    Roboto_700Bold,
  });

  if (!fontsLoaded && !fontError) {
    return <ScreenLoader />;
  }

  return (
    <SafeAreaProvider>
      <StatusBar style="dark" />
      <NavigationBar style="dark" hidden={false} />
      <AuthProvider>
        <ToastProvider>
          <SyncProvider>
            <RootNavigator />
            <ToastHost />
          </SyncProvider>
        </ToastProvider>
      </AuthProvider>
    </SafeAreaProvider>
  );
}