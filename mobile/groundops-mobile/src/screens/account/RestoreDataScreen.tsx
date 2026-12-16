import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { useState } from 'react';
import {
  ActivityIndicator,
  Pressable,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import ScreenHeader from '../../components/common/ScreenHeader';
import { fonts } from '../../constants/theme';
import { useToast } from '../../contexts/ToastContext';
import { useAuth } from '../../hooks/useAuth';
import type { AppStackParamList } from '../../navigation/AppNavigator';
import { getTodayAttendance } from '../../services/api/attendanceService';

type Props = NativeStackScreenProps<AppStackParamList, 'RestoreData'>;

export default function RestoreDataScreen({ navigation }: Props) {
  const { session, permissions, refreshPermissions } = useAuth();
  const { showSuccess, showError } = useToast();
  const [loading, setLoading] = useState(false);
  const [lastRestored, setLastRestored] = useState<string | null>(null);

  const restore = async () => {
    if (loading) return;
    setLoading(true);
    try {
      await refreshPermissions();
      await getTodayAttendance();
      setLastRestored(new Date().toLocaleTimeString('en-IN', {
        hour: '2-digit',
        minute: '2-digit',
      }));
      showSuccess('Data refreshed from the GroundOps server.');
    } catch (error) {
      const message = error instanceof Error ? error.message : 'Restore failed.';
      showError(message, 'Unable to restore data');
    } finally {
      setLoading(false);
    }
  };

  return (
    <SafeAreaView style={styles.safeArea} edges={['top', 'left', 'right', 'bottom']}>
      <ScreenHeader title="Restore Data" onBack={() => navigation.goBack()} />
      <View style={styles.content}>
        <View style={styles.card}>
          <Text style={styles.title}>Server-backed restore</Text>
          <Text style={styles.copy}>
            Re-read your profile, effective permissions and today&apos;s attendance
            from the local GroundOps server. No local cache or offline copy is
            created.
          </Text>
          <View style={styles.meta}>
            <Text style={styles.metaLabel}>Account</Text>
            <Text style={styles.metaValue}>{session?.displayName || '—'}</Text>
            <Text style={styles.metaLabel}>Role</Text>
            <Text style={styles.metaValue}>{session?.role || '—'}</Text>
            <Text style={styles.metaLabel}>Permissions</Text>
            <Text style={styles.metaValue}>
              {permissions?.grantedCount ?? 0} granted / {permissions?.activeFeatures ?? 0} active
            </Text>
            <Text style={styles.metaLabel}>Last refresh</Text>
            <Text style={styles.metaValue}>{lastRestored || 'Not yet'}</Text>
          </View>
          <Pressable
            onPress={() => void restore()}
            disabled={loading}
            style={({ pressed }) => [
              styles.button,
              pressed && !loading ? styles.buttonPressed : null,
              loading ? styles.disabled : null,
            ]}
          >
            {loading ? (
              <ActivityIndicator size="small" color="#FFFFFF" />
            ) : (
              <Text style={styles.buttonText}>Refresh From Server</Text>
            )}
          </Pressable>
        </View>
      </View>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: { flex: 1, backgroundColor: '#F5F6F7' },
  content: { padding: 18 },
  card: {
    padding: 18,
    borderRadius: 14,
    borderWidth: 1,
    borderColor: '#E3E5E8',
    backgroundColor: '#FFFFFF',
    gap: 12,
  },
  title: { color: '#17191C', fontFamily: fonts.bold, fontSize: 17 },
  copy: { color: '#69727D', fontFamily: fonts.regular, fontSize: 12.5, lineHeight: 18 },
  meta: { gap: 6, marginTop: 4 },
  metaLabel: { color: '#8A9098', fontFamily: fonts.regular, fontSize: 10.5 },
  metaValue: { color: '#24282D', fontFamily: fonts.regular, fontSize: 12.5 },
  button: {
    minHeight: 46,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 8,
    backgroundColor: '#E00000',
    marginTop: 4,
  },
  buttonPressed: { backgroundColor: '#C90000' },
  disabled: { opacity: 0.6 },
  buttonText: { color: '#FFFFFF', fontFamily: fonts.bold, fontSize: 14 },
});