import {
  DefaultTheme,
  NavigationContainer,
  type Theme,
} from '@react-navigation/native';
import { View, StyleSheet } from 'react-native';
import { useAuth } from '../hooks/useAuth';
import ScreenLoader from '../components/common/ScreenLoader';
import { colors } from '../constants/theme';
import AppNavigator from './AppNavigator';
import AuthNavigator from './AuthNavigator';

const navigationTheme: Theme = {
  ...DefaultTheme,
  colors: {
    ...DefaultTheme.colors,
    primary: colors.red,
    background: colors.background,
    card: colors.background,
    text: colors.text,
    border: colors.mutedSurface,
    notification: colors.red,
  },
};

export default function RootNavigator() {
  const { session, isInitializing } = useAuth();

  if (isInitializing) {
    return (
      <View style={styles.loading}>
        <ScreenLoader />
      </View>
    );
  }

  return (
    <NavigationContainer theme={navigationTheme}>
      {session ? <AppNavigator /> : <AuthNavigator />}
    </NavigationContainer>
  );
}

const styles = StyleSheet.create({
  loading: {
    flex: 1,
    backgroundColor: colors.background,
  },
});
