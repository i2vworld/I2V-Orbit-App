import Ionicons from '@expo/vector-icons/Ionicons';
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
import { fonts } from '../../constants/theme';
import { isFeatureGranted } from '../../features/featureRegistry';
import { useAuth } from '../../hooks/useAuth';
import type { AppStackParamList } from '../../navigation/AppNavigator';
import { getAttendanceHistory } from '../../services/api/attendanceService';
import { ApiError } from '../../services/api/apiClient';
import type { AttendanceHistory, MobileAttendance } from '../../types/attendance.types';
import { formatIsoDate } from '../../utils/dateTime';

type Props = NativeStackScreenProps<AppStackParamList, 'AttendanceHistory'>;

const CALENDAR_FEATURE_ID = 'FT0035';

function messageFor(error: unknown): string {
  if (error instanceof ApiError) {
    return error.serverMessage || error.message;
  }
  return 'Attendance history could not be loaded.';
}

function HistoryRow({ record }: { record: MobileAttendance }) {
  return (
    <View style={styles.row}>
      <View style={styles.rowTop}>
        <Text allowFontScaling={false} style={styles.date}>
          {formatIsoDate(record.date)}
        </Text>
        <View style={styles.statusPill}>
          <View
            style={[
              styles.dot,
              record.state === 'on_duty' || record.state === 'completed'
                ? styles.dotActive
                : styles.dotIdle,
            ]}
          />
          <Text allowFontScaling={false} style={styles.status}>
            {record.statusLabel}
          </Text>
        </View>
      </View>
      <View style={styles.times}>
        <Text allowFontScaling={false} style={styles.timeLabel}>
          IN {record.startedAtLabel || '—'}
        </Text>
        <Text allowFontScaling={false} style={styles.timeLabel}>
          OUT {record.endedAtLabel || '—'}
        </Text>
        <Text allowFontScaling={false} style={styles.duration}>
          {record.duration}
        </Text>
      </View>
    </View>
  );
}

export default function AttendanceHistoryScreen({ navigation }: Props) {
  const { permissions } = useAuth();
  const canOpenCalendar = isFeatureGranted(permissions, CALENDAR_FEATURE_ID);
  const [history, setHistory] = useState<AttendanceHistory | null>(null);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async (isRefresh = false) => {
    if (isRefresh) {
      setRefreshing(true);
    } else {
      setLoading(true);
    }
    setError(null);
    try {
      setHistory(await getAttendanceHistory(100));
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
      <View style={styles.header}>
        <View style={styles.headerSide}>
          <Pressable
            onPress={() => navigation.goBack()}
            accessibilityRole="button"
            accessibilityLabel="Back"
            style={styles.back}
          >
            <Ionicons name="arrow-back" size={20} color="#0F172A" />
          </Pressable>
        </View>
        <Text
          allowFontScaling={false}
          style={styles.title}
          numberOfLines={1}
          adjustsFontSizeToFit
          minimumFontScale={0.85}
        >
          Attendance History
        </Text>
        <View style={[styles.headerSide, styles.headerSideRight]}>
          {canOpenCalendar ? (
            <Pressable
              onPress={() => navigation.navigate('AttendanceCalendar')}
              accessibilityRole="button"
              accessibilityLabel="Open attendance calendar"
              testID="attendance-calendar-shortcut"
              style={({ pressed }) => [
                styles.calendarButton,
                pressed ? styles.calendarButtonPressed : null,
              ]}
            >
              <Ionicons name="calendar-outline" size={13} color="#D71920" />
              <Text allowFontScaling={false} style={styles.calendarButtonText}>
                Calendar
              </Text>
            </Pressable>
          ) : null}
        </View>
      </View>

      {loading ? (
        <View style={styles.center}>
          <ActivityIndicator size="small" color="#D71920" />
        </View>
      ) : error ? (
        <View style={styles.center}>
          <Text allowFontScaling={false} style={styles.error}>
            {error}
          </Text>
          <Pressable
            onPress={() => {
              void load();
            }}
            style={styles.retry}
          >
            <Text style={styles.retryText}>Retry</Text>
          </Pressable>
        </View>
      ) : (
        <FlatList
          data={history?.records ?? []}
          keyExtractor={(item) => item.attendanceId || `${item.date}-${item.startedAt}`}
          renderItem={({ item }) => <HistoryRow record={item} />}
          contentContainerStyle={styles.list}
          refreshControl={
            <RefreshControl
              refreshing={refreshing}
              onRefresh={() => {
                void load(true);
              }}
              tintColor="#D71920"
            />
          }
          ListEmptyComponent={
            <View style={styles.center}>
              <Text allowFontScaling={false} style={styles.empty}>
                No attendance history found.
              </Text>
            </View>
          }
        />
      )}
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: { flex: 1, backgroundColor: '#F3F5F8' },
  header: {
    minHeight: 56,
    paddingHorizontal: 14,
    flexDirection: 'row',
    alignItems: 'center',
    backgroundColor: '#FFFFFF',
    borderBottomWidth: StyleSheet.hairlineWidth,
    borderBottomColor: '#E2E8F0',
  },
  back: {
    width: 36,
    height: 36,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 18,
    backgroundColor: '#EEF2F6',
  },
  headerSide: {
    width: 82,
    alignItems: 'flex-start',
    justifyContent: 'center',
  },
  headerSideRight: { alignItems: 'flex-end' },
  title: {
    flex: 1,
    textAlign: 'center',
    color: '#0F172A',
    fontFamily: fonts.bold,
    fontSize: 17,
  },
  calendarButton: {
    height: 30,
    paddingHorizontal: 7,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 4,
    borderRadius: 15,
    borderWidth: 1,
    borderColor: '#F3B4B7',
    backgroundColor: '#FDECEC',
  },
  calendarButtonPressed: { opacity: 0.78 },
  calendarButtonText: {
    color: '#D71920',
    fontFamily: fonts.bold,
    fontSize: 11,
  },
  list: { padding: 14, gap: 10, flexGrow: 1 },
  row: {
    padding: 14,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    backgroundColor: '#FFFFFF',
  },
  rowTop: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' },
  date: { color: '#0F172A', fontFamily: fonts.bold, fontSize: 14 },
  statusPill: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    paddingHorizontal: 9,
    paddingVertical: 4,
    borderRadius: 10,
    backgroundColor: '#EEF2F6',
  },
  dot: { width: 6, height: 6, borderRadius: 3 },
  dotActive: { backgroundColor: '#16A34A' },
  dotIdle: { backgroundColor: '#94A3B8' },
  status: { color: '#475569', fontFamily: fonts.regular, fontSize: 11 },
  times: { marginTop: 10, flexDirection: 'row', gap: 14, alignItems: 'center' },
  timeLabel: { color: '#475569', fontFamily: fonts.regular, fontSize: 11.5 },
  duration: {
    marginLeft: 'auto',
    color: '#94A3B8',
    fontFamily: fonts.regular,
    fontSize: 11,
  },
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
