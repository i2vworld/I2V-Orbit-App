import Ionicons from '@expo/vector-icons/Ionicons';
import { useFocusEffect } from '@react-navigation/native';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { useCallback, useMemo, useState } from 'react';
import {
  ActivityIndicator,
  FlatList,
  Pressable,
  RefreshControl,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import ScreenHeader from '../../components/common/ScreenHeader';
import { fonts } from '../../constants/theme';
import { isFeatureGranted } from '../../features/featureRegistry';
import { useAuth } from '../../hooks/useAuth';
import type { AppStackParamList } from '../../navigation/AppNavigator';
import { getCorrections } from '../../services/api/attendanceService';
import { ApiError } from '../../services/api/apiClient';
import type { CorrectionPage, CorrectionRecord } from '../../types/attendance.types';
import { formatIsoDate } from '../../utils/dateTime';

type Props = NativeStackScreenProps<AppStackParamList, 'Corrections'>;

const CORRECTION_FEATURE_ID = 'FT0036';

function messageFor(error: unknown): string {
  if (error instanceof ApiError) {
    return error.serverMessage || error.message;
  }
  return 'Attendance corrections could not be loaded.';
}

function CorrectionRow({ row }: { row: CorrectionRecord }) {
  return (
    <View style={styles.row}>
      <View style={styles.rowTop}>
        <Text allowFontScaling={false} style={styles.date}>
          {formatIsoDate(row.correctionDate)}
        </Text>
        <Text allowFontScaling={false} style={styles.status}>
          {row.status || '—'}
        </Text>
      </View>
      <Text allowFontScaling={false} style={styles.reason} numberOfLines={2}>
        {row.reason || 'No reason recorded'}
      </Text>
      <Text allowFontScaling={false} style={styles.meta}>
        {[row.requesterName || row.requesterId, row.squadName, row.territoryName]
          .filter(Boolean)
          .join(' · ') || '—'}
      </Text>
    </View>
  );
}

export default function CorrectionsScreen({ navigation }: Props) {
  const { permissions } = useAuth();
  const [data, setData] = useState<CorrectionPage | null>(null);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const canCreate = useMemo(() => {
    if (!isFeatureGranted(permissions, CORRECTION_FEATURE_ID)) {
      return false;
    }
    return Boolean(
      permissions?.permissions?.some(
        (feature) =>
          feature.featureId === CORRECTION_FEATURE_ID && feature.granted && !feature.readOnly,
      ),
    );
  }, [permissions]);

  const load = useCallback(async (refresh = false) => {
    if (refresh) {
      setRefreshing(true);
    } else {
      setLoading(true);
    }
    setError(null);
    try {
      setData(await getCorrections());
    } catch (loadError) {
      setError(messageFor(loadError));
    } finally {
      setLoading(false);
      setRefreshing(false);
    }
  }, []);

  useFocusEffect(
    useCallback(() => {
      void load();
    }, [load]),
  );

  return (
    <SafeAreaView style={styles.safeArea} edges={['top', 'left', 'right', 'bottom']}>
      <ScreenHeader title="Attendance Correction" onBack={() => navigation.goBack()} />
      {canCreate ? (
        <Pressable
          onPress={() => navigation.navigate('AddCorrection')}
          accessibilityRole="button"
          accessibilityLabel="New correction"
          testID="new-correction-button"
          style={({ pressed }) => [styles.addButton, pressed ? styles.addButtonPressed : null]}
        >
          <Ionicons name="add" size={18} color="#FFFFFF" />
          <Text allowFontScaling={false} style={styles.addText}>
            New Correction
          </Text>
        </Pressable>
      ) : null}
      {loading && !data ? (
        <View style={styles.center}>
          <ActivityIndicator size="small" color="#D71920" />
        </View>
      ) : error ? (
        <View style={styles.center}>
          <Text style={styles.error}>{error}</Text>
          <Pressable
            onPress={() => void load()}
            accessibilityRole="button"
            accessibilityLabel="Retry loading corrections"
            style={styles.retry}
          >
            <Text style={styles.retryText}>Retry</Text>
          </Pressable>
        </View>
      ) : (
        <FlatList
          data={data?.content ?? []}
          keyExtractor={(item) => item.id}
          contentContainerStyle={styles.list}
          refreshControl={
            <RefreshControl
              refreshing={refreshing}
              onRefresh={() => void load(true)}
              tintColor="#D71920"
            />
          }
          ListHeaderComponent={
            data ? (
              <Text style={styles.summary}>
                {data.stats.total} requests · {data.stats.newCount} new ·{' '}
                {data.stats.completedCount} completed
              </Text>
            ) : undefined
          }
          ListEmptyComponent={
            <View style={styles.center}>
              <Text style={styles.empty}>No attendance correction requests found.</Text>
            </View>
          }
          renderItem={({ item }) => <CorrectionRow row={item} />}
        />
      )}
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: { flex: 1, backgroundColor: '#F3F5F8' },
  addButton: {
    minHeight: 42,
    marginHorizontal: 14,
    marginTop: 12,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 7,
    borderRadius: 9,
    backgroundColor: '#D71920',
  },
  addButtonPressed: { opacity: 0.88 },
  addText: { color: '#FFFFFF', fontFamily: fonts.bold, fontSize: 13 },
  list: { padding: 14, gap: 10, flexGrow: 1 },
  summary: {
    paddingBottom: 4,
    color: '#64748B',
    fontFamily: fonts.regular,
    fontSize: 12,
  },
  row: {
    padding: 14,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    backgroundColor: '#FFFFFF',
  },
  rowTop: { flexDirection: 'row', justifyContent: 'space-between', gap: 10 },
  date: { color: '#0F172A', fontFamily: fonts.bold, fontSize: 13 },
  status: { color: '#475569', fontFamily: fonts.regular, fontSize: 11 },
  reason: { marginTop: 7, color: '#1E293B', fontFamily: fonts.regular, fontSize: 12.5 },
  meta: { marginTop: 7, color: '#94A3B8', fontFamily: fonts.regular, fontSize: 11 },
  center: {
    flex: 1,
    minHeight: 220,
    alignItems: 'center',
    justifyContent: 'center',
    paddingHorizontal: 24,
    gap: 10,
  },
  error: { color: '#B3141A', fontFamily: fonts.regular, fontSize: 13, textAlign: 'center' },
  empty: { color: '#94A3B8', fontFamily: fonts.regular, fontSize: 13 },
  retry: {
    paddingHorizontal: 16,
    paddingVertical: 8,
    borderRadius: 8,
    backgroundColor: '#EEF2F6',
  },
  retryText: { color: '#1E293B', fontFamily: fonts.bold, fontSize: 12 },
});