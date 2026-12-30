import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import { useNavigation } from '@react-navigation/native';
import type { ComponentType, ReactNode } from 'react';
import { ActivityIndicator, Pressable, StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { fonts } from '../../constants/theme';
import { useAuth } from '../../hooks/useAuth';
import { isFeatureGranted } from '../../features/featureRegistry';
import type { AppStackParamList } from '../../navigation/AppNavigator';

function AccessState({
  title,
  message,
  actionLabel,
  onAction,
}: {
  title: string;
  message: string;
  actionLabel: string;
  onAction: () => void;
}) {
  return (
    <SafeAreaView style={styles.safeArea} edges={['top', 'left', 'right', 'bottom']}>
      <View style={styles.center}>
        <Text allowFontScaling={false} style={styles.title}>
          {title}
        </Text>
        <Text allowFontScaling={false} style={styles.message}>
          {message}
        </Text>
        <Pressable
          onPress={onAction}
          accessibilityRole="button"
          accessibilityLabel={actionLabel}
          style={styles.button}
        >
          <Text style={styles.buttonText}>{actionLabel}</Text>
        </Pressable>
      </View>
    </SafeAreaView>
  );
}

export function FeatureGate({
  featureId,
  children,
}: {
  featureId: string;
  children: ReactNode;
}) {
  const { permissions, permissionLoading, permissionError, refreshPermissions } = useAuth();
  const navigation = useNavigation<NativeStackNavigationProp<AppStackParamList>>();

  if (permissionLoading) {
    return (
      <SafeAreaView style={styles.safeArea} edges={['top', 'left', 'right', 'bottom']}>
        <View style={styles.center} testID="feature-gate-loading">
          <ActivityIndicator size="small" color="#D71920" />
          <Text allowFontScaling={false} style={styles.message}>
            Checking access...
          </Text>
        </View>
      </SafeAreaView>
    );
  }

  if (permissionError) {
    return (
      <AccessState
        title="Access could not be checked"
        message={permissionError}
        actionLabel="Retry"
        onAction={() => {
          void refreshPermissions();
        }}
      />
    );
  }

  if (!isFeatureGranted(permissions, featureId)) {
    return (
      <AccessState
        title="Access restricted"
        message="You do not have permission to open this feature."
        actionLabel="Go back"
        onAction={() => navigation.goBack()}
      />
    );
  }

  return <>{children}</>;
}

export function withFeatureGuard(
  Component: ComponentType<any>,
  featureId: string,
) {
  return function FeatureGuardedScreen(props: any) {
    return (
      <FeatureGate featureId={featureId}>
        <Component {...props} />
      </FeatureGate>
    );
  };
}

const styles = StyleSheet.create({
  safeArea: { flex: 1, backgroundColor: '#F3F5F8' },
  center: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
    paddingHorizontal: 30,
    gap: 12,
  },
  title: {
    color: '#0F172A',
    fontFamily: fonts.bold,
    fontSize: 18,
    textAlign: 'center',
  },
  message: {
    color: '#64748B',
    fontFamily: fonts.regular,
    fontSize: 13,
    lineHeight: 19,
    textAlign: 'center',
  },
  button: {
    marginTop: 6,
    paddingHorizontal: 20,
    paddingVertical: 10,
    borderRadius: 8,
    backgroundColor: '#0F172A',
  },
  buttonText: { color: '#FFFFFF', fontFamily: fonts.bold, fontSize: 12.5 },
});