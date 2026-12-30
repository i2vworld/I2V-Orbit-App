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
import { useSync } from '../../contexts/SyncContext';
import type { AppStackParamList } from '../../navigation/AppNavigator';
import { getTodayAttendance } from '../../services/api/attendanceService';

type Props = NativeStackScreenProps<AppStackParamList, 'RestoreData'>;

export default function RestoreDataScreen({ navigation }: Props) {
  const { session, permissions, refreshPermissions } = useAuth();
  const { pendingCount, failedCount, lastSyncedAt, syncing, syncNow } = useSync();
  const { showSuccess, showError } = useToast();
  const [loading, setLoading] = useState(false);
  const [lastRestored, setLastRestored] = useState<string | null>(null);

  const restore = async () => {
    if (loading) return;
    setLoading(true);
    try {
      let synced = 0;
      if (pendingCount + failedCount > 0 && !syncing) {
        const summary = await syncNow();
        synced = summary.synced;
      }
      await refreshPermissions();
      await getTodayAttendance();
      setLastRestored(new Date().toLocaleTimeString('en-IN', {
        hour: '2-digit',
        minute: '2-digit',
      }));
      showSuccess(
        synced > 0
          ? `Synced ${synced} offline change${synced === 1 ? '' : 's'} and refreshed from the GroundOps server.`
          : 'Data refreshed from the GroundOps server.',
      );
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
          <Text style={styles.title}>Server restore &amp; offline sync</Text>
          <Text style={styles.copy}>
            Re-read your profile, effective permissions and today&apos;s attendance
            from the GroundOps server. Changes saved while offline are kept on
            this device and sync automatically when you are back online.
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
            <Text style={styles.metaLabel}>Offline changes</Text>
            <Text style={styles.metaValue}>
              {pendingCount} pending{failedCount > 0 ? `, ${failedCount} failed` : ''}
            </Text>
            <Text style={styles.metaLabel}>Last sync</Text>
            <Text style={styles.metaValue}>
              {lastSyncedAt
                ? new Date(lastSyncedAt).toLocaleTimeString('en-IN', { hour: '2-digit', minute: '2-digit' })
                : 'Not yet'}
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
  safeArea: { flex: 1, backgroundColor: '#F3F5F8' },
  content: { padding: 18 },
  card: {
    padding: 18,
    borderRadius: 14,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    backgroundColor: '#FFFFFF',
    gap: 12,
  },
  title: { color: '#0F172A', fontFamily: fonts.bold, fontSize: 17 },
  copy: { color: '#64748B', fontFamily: fonts.regular, fontSize: 12.5, lineHeight: 18 },
  meta: { gap: 6, marginTop: 4 },
  metaLabel: { color: '#94A3B8', fontFamily: fonts.regular, fontSize: 10.5 },
  metaValue: { color: '#1E293B', fontFamily: fonts.regular, fontSize: 12.5 },
  button: {
    minHeight: 46,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 8,
    backgroundColor: '#D71920',
    marginTop: 4,
  },
  buttonPressed: { backgroundColor: '#D71920' },
  disabled: { opacity: 0.6 },
  buttonText: { color: '#FFFFFF', fontFamily: fonts.bold, fontSize: 14 },
});