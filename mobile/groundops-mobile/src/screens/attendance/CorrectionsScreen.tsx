import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { useCallback, useEffect, useState } from 'react';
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
import type { AppStackParamList } from '../../navigation/AppNavigator';
import { getCorrections } from '../../services/api/attendanceService';
import { ApiError } from '../../services/api/apiClient';
import type { CorrectionPage, CorrectionRecord } from '../../types/attendance.types';
import { formatIsoDate } from '../../utils/dateTime';

type Props = NativeStackScreenProps<AppStackParamList, 'Corrections'>;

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
  const [data, setData] = useState<CorrectionPage | null>(null);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState<string | null>(null);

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

  useEffect(() => {
    void load();
  }, [load]);

  return (
    <SafeAreaView style={styles.safeArea} edges={['top', 'left', 'right', 'bottom']}>
      <ScreenHeader title="Attendance Correction" onBack={() => navigation.goBack()} />
      {loading ? (
        <View style={styles.center}>
          <ActivityIndicator size="small" color="#E00000" />
        </View>
      ) : error ? (
        <View style={styles.center}>
          <Text style={styles.error}>{error}</Text>
          <Pressable onPress={() => void load()} style={styles.retry}>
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
              tintColor="#E00000"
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
  safeArea: { flex: 1, backgroundColor: '#F5F6F7' },
  list: { padding: 14, gap: 10, flexGrow: 1 },
  summary: {
    paddingBottom: 4,
    color: '#69727D',
    fontFamily: fonts.regular,
    fontSize: 12,
  },
  row: {
    padding: 14,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: '#E5E6E8',
    backgroundColor: '#FFFFFF',
  },
  rowTop: { flexDirection: 'row', justifyContent: 'space-between', gap: 10 },
  date: { color: '#17191C', fontFamily: fonts.bold, fontSize: 13 },
  status: { color: '#5F646B', fontFamily: fonts.regular, fontSize: 11 },
  reason: { marginTop: 7, color: '#33383E', fontFamily: fonts.regular, fontSize: 12.5 },
  meta: { marginTop: 7, color: '#8A8F96', fontFamily: fonts.regular, fontSize: 11 },
  center: {
    flex: 1,
    minHeight: 220,
    alignItems: 'center',
    justifyContent: 'center',
    paddingHorizontal: 24,
    gap: 10,
  },
  error: { color: '#B4232E', fontFamily: fonts.regular, fontSize: 13, textAlign: 'center' },
  empty: { color: '#8A8F96', fontFamily: fonts.regular, fontSize: 13 },
  retry: {
    paddingHorizontal: 16,
    paddingVertical: 8,
    borderRadius: 8,
    backgroundColor: '#F0F0F2',
  },
  retryText: { color: '#22252A', fontFamily: fonts.bold, fontSize: 12 },
});