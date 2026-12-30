import Ionicons from '@expo/vector-icons/Ionicons';
import { useFocusEffect } from '@react-navigation/native';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { useCallback, useRef, useState } from 'react';
import {
  ActivityIndicator,
  FlatList,
  Pressable,
  RefreshControl,
  ScrollView,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import WorkspaceHeader from '../../components/common/WorkspaceHeader';
import { formatDisplayDate } from '../../components/expenses/expenseFormat';
import { fonts } from '../../constants/theme';
import type { AppStackParamList } from '../../navigation/AppNavigator';
import { ApiError } from '../../services/api/apiClient';
import { getGrievances } from '../../services/api/grievanceService';
import type { GrievanceRow } from '../../types/grievance.types';

type Props = NativeStackScreenProps<AppStackParamList, 'Grievance'>;
type StatusFilter = '' | '0' | '1' | '2';
type LoadMode = 'focus' | 'refresh';

const STATUS_FILTERS: { label: string; value: StatusFilter }[] = [
  { label: 'All', value: '' },
  { label: 'Open', value: '0' },
  { label: 'In Review', value: '1' },
  { label: 'Resolved', value: '2' },
];

interface PillTone {
  backgroundColor: string;
  borderColor: string;
  color: string;
}

const PRIORITY_TONES: Record<'low' | 'medium' | 'high', PillTone> = {
  low: { backgroundColor: '#DCFCE7', borderColor: '#CBD5E1', color: '#475569' },
  medium: { backgroundColor: '#FEF3C7', borderColor: '#FDE68A', color: '#B45309' },
  high: { backgroundColor: '#FDECEC', borderColor: '#F3B4B7', color: '#B3141A' },
};

const STATUS_TONES: Record<'open' | 'review' | 'resolved' | 'closed', PillTone> = {
  open: { backgroundColor: '#FEF3C7', borderColor: '#FDE68A', color: '#B45309' },
  review: { backgroundColor: '#DBEAFE', borderColor: '#BFDBFE', color: '#1D4ED8' },
  resolved: { backgroundColor: '#DCFCE7', borderColor: '#DCFCE7', color: '#15803D' },
  closed: { backgroundColor: '#EEF2F6', borderColor: '#CBD5E1', color: '#475569' },
};

function messageFor(error: unknown): string {
  if (error instanceof ApiError) {
    return error.serverMessage || error.message;
  }
  return 'Grievances could not be loaded.';
}

function priorityMeta(priority: string | null | undefined): { label: string; tone: PillTone } {
  const key = (priority ?? '').trim().toUpperCase();
  if (key === 'HIGH') {
    return { label: 'High', tone: PRIORITY_TONES.high };
  }
  if (key === 'MEDIUM') {
    return { label: 'Medium', tone: PRIORITY_TONES.medium };
  }
  return { label: 'Low', tone: PRIORITY_TONES.low };
}

function statusMeta(
  status: string | null | undefined,
  statusLabel: string | null | undefined,
): { label: string; tone: PillTone } {
  const code = (status ?? '').trim();
  const label = (statusLabel ?? '').trim();
  if (code === '1') {
    return { label: label || 'In Review', tone: STATUS_TONES.review };
  }
  if (code === '2') {
    return { label: label || 'Resolved', tone: STATUS_TONES.resolved };
  }
  if (code === '3') {
    return { label: label || 'Closed', tone: STATUS_TONES.closed };
  }
  if (code === '0') {
    return { label: label || 'Open', tone: STATUS_TONES.open };
  }
  const lower = label.toLowerCase();
  if (lower.includes('review')) {
    return { label, tone: STATUS_TONES.review };
  }
  if (lower.includes('resolv')) {
    return { label, tone: STATUS_TONES.resolved };
  }
  if (lower.includes('clos')) {
    return { label, tone: STATUS_TONES.closed };
  }
  return { label: label || 'Open', tone: STATUS_TONES.open };
}

function GrievanceCard({
  row,
  expanded,
  onToggle,
}: {
  row: GrievanceRow;
  expanded: boolean;
  onToggle: () => void;
}) {
  const status = statusMeta(row.status, row.statusLabel);
  const priority = priorityMeta(row.priority);
  const created = formatDisplayDate(row.createdAt) || (row.createdAt ?? '').trim();
  const updated = formatDisplayDate(row.updatedAt) || (row.updatedAt ?? '').trim();
  const subject = (row.subject ?? '').trim() || 'Grievance';
  const category = (row.category ?? '').trim();
  const description = (row.description ?? '').trim();
  const resolution = (row.resolutionRemarks ?? '').trim();
  const showUpdated = expanded && !!updated && updated !== created;

  return (
    <Pressable
      onPress={onToggle}
      accessibilityRole="button"
      accessibilityLabel={`${subject}. ${status.label} grievance. ${expanded ? 'Collapse details' : 'Expand details'}`}
      accessibilityState={{ expanded }}
      testID={`grievance-card-${row.id}`}
      style={({ pressed }) => [styles.card, pressed ? styles.cardPressed : null]}
    >
      <View style={styles.cardTop}>
        <Text
          allowFontScaling={false}
          style={styles.subject}
          numberOfLines={expanded ? undefined : 2}
        >
          {subject}
        </Text>
        <Ionicons name={expanded ? 'chevron-up' : 'chevron-down'} size={18} color="#94A3B8" />
      </View>

      <View style={styles.pillRow}>
        <View
          style={[
            styles.pill,
            {
              backgroundColor: priority.tone.backgroundColor,
              borderColor: priority.tone.borderColor,
            },
          ]}
        >
          <Ionicons name="flag-outline" size={10} color={priority.tone.color} />
          <Text allowFontScaling={false} style={[styles.pillText, { color: priority.tone.color }]}>
            {priority.label}
          </Text>
        </View>
        <View
          style={[
            styles.pill,
            {
              backgroundColor: status.tone.backgroundColor,
              borderColor: status.tone.borderColor,
            },
          ]}
        >
          <Text allowFontScaling={false} style={[styles.pillText, { color: status.tone.color }]}>
            {status.label}
          </Text>
        </View>
      </View>

      <View style={styles.metaRow}>
        {category ? (
          <View style={styles.metaItem}>
            <Ionicons name="pricetag-outline" size={12} color="#94A3B8" />
            <Text allowFontScaling={false} style={styles.category} numberOfLines={1}>
              {category}
            </Text>
          </View>
        ) : (
          <View style={styles.metaItem} />
        )}
        {created ? (
          <View style={styles.metaItem}>
            <Ionicons name="calendar-outline" size={12} color="#94A3B8" />
            <Text allowFontScaling={false} style={styles.date}>
              {created}
            </Text>
          </View>
        ) : null}
      </View>

      {description ? (
        <Text
          allowFontScaling={false}
          style={styles.description}
          numberOfLines={expanded ? undefined : 2}
        >
          {description}
        </Text>
      ) : null}

      {expanded ? (
        <View style={styles.resolutionBox}>
          <Text allowFontScaling={false} style={styles.resolutionLabel}>
            Resolution remarks
          </Text>
          <Text
            allowFontScaling={false}
            style={resolution ? styles.resolutionText : styles.resolutionEmpty}
          >
            {resolution || 'No resolution remarks yet.'}
          </Text>
          {showUpdated ? (
            <Text allowFontScaling={false} style={styles.updated}>
              Last updated {updated}
            </Text>
          ) : null}
        </View>
      ) : null}
    </Pressable>
  );
}

export default function GrievanceScreen({ navigation }: Props) {
  const [status, setStatus] = useState<StatusFilter>('');
  const [data, setData] = useState<{ status: StatusFilter; rows: GrievanceRow[] } | null>(null);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [expandedId, setExpandedId] = useState<string | null>(null);
  const requestId = useRef(0);

  const load = useCallback(
    async (mode: LoadMode = 'focus') => {
      const id = requestId.current + 1;
      requestId.current = id;
      if (mode === 'refresh') {
        setRefreshing(true);
      } else {
        setLoading(true);
      }
      setError(null);
      try {
        const rows = await getGrievances(status);
        if (requestId.current === id) {
          setData({ status, rows });
        }
      } catch (loadError) {
        if (requestId.current === id) {
          setError(messageFor(loadError));
        }
      } finally {
        if (requestId.current === id) {
          setLoading(false);
          setRefreshing(false);
        }
      }
    },
    [status],
  );

  useFocusEffect(
    useCallback(() => {
      void load('focus');
    }, [load]),
  );

  const rows = data?.status === status ? data.rows : null;
  const initialLoading = loading && rows === null;
  const activeFilterLabel =
    STATUS_FILTERS.find((item) => item.value === status)?.label ?? 'All';

  const changeFilter = (next: StatusFilter) => {
    if (next === status) {
      return;
    }
    setExpandedId(null);
    setStatus(next);
  };

  return (
    <SafeAreaView style={styles.safeArea} edges={['top', 'left', 'right', 'bottom']}>
      <WorkspaceHeader title="Grievance" onBack={() => navigation.goBack()} />

      <View style={styles.filterWrap}>
        <ScrollView
          horizontal
          showsHorizontalScrollIndicator={false}
          contentContainerStyle={styles.filterRow}
        >
          {STATUS_FILTERS.map((item) => {
            const active = item.value === status;
            return (
              <Pressable
                key={item.label}
                onPress={() => changeFilter(item.value)}
                accessibilityRole="button"
                accessibilityLabel={`Filter ${item.label} grievances`}
                accessibilityState={{ selected: active }}
                testID={`grievance-filter-${item.value || 'all'}`}
                style={({ pressed }) => [
                  styles.filterChip,
                  active ? styles.filterChipActive : null,
                  pressed ? styles.filterChipPressed : null,
                ]}
              >
                <Text
                  allowFontScaling={false}
                  style={[styles.filterChipText, active ? styles.filterChipTextActive : null]}
                >
                  {item.label}
                </Text>
              </Pressable>
            );
          })}
        </ScrollView>
      </View>

      <Pressable
        onPress={() => navigation.navigate('RaiseGrievance')}
        accessibilityRole="button"
        accessibilityLabel="Raise grievance"
        testID="raise-grievance-button"
        style={({ pressed }) => [styles.raiseButton, pressed ? styles.raiseButtonPressed : null]}
      >
        <Ionicons name="add" size={18} color="#FFFFFF" />
        <Text allowFontScaling={false} style={styles.raiseButtonText}>
          Raise Grievance
        </Text>
      </Pressable>

      {initialLoading ? (
        <View style={styles.center} testID="grievances-loading">
          <ActivityIndicator size="small" color="#D71920" />
        </View>
      ) : error ? (
        <View style={styles.center}>
          <View style={styles.errorIcon}>
            <Ionicons name="alert-circle-outline" size={28} color="#B3141A" />
          </View>
          <Text allowFontScaling={false} style={styles.error}>
            {error}
          </Text>
          <Pressable
            onPress={() => {
              void load('focus');
            }}
            accessibilityRole="button"
            accessibilityLabel="Retry loading grievances"
            testID="retry-grievances"
            style={styles.retry}
          >
            <Text allowFontScaling={false} style={styles.retryText}>
              Retry
            </Text>
          </Pressable>
        </View>
      ) : (
        <FlatList
          data={rows ?? []}
          keyExtractor={(item) => item.id}
          renderItem={({ item }) => (
            <GrievanceCard
              row={item}
              expanded={expandedId === item.id}
              onToggle={() =>
                setExpandedId((current) => (current === item.id ? null : item.id))
              }
            />
          )}
          contentContainerStyle={styles.list}
          showsVerticalScrollIndicator={false}
          keyboardShouldPersistTaps="handled"
          refreshControl={
            <RefreshControl
              refreshing={refreshing}
              onRefresh={() => {
                void load('refresh');
              }}
              tintColor="#D71920"
              colors={['#D71920']}
            />
          }
          ListEmptyComponent={
            <View style={styles.empty}>
              <Ionicons name="chatbox-ellipses-outline" size={30} color="#CBD5E1" />
              <Text allowFontScaling={false} style={styles.emptyTitle}>
                {status === ''
                  ? 'No grievances raised yet'
                  : `No ${activeFilterLabel.toLowerCase()} grievances`}
              </Text>
              <Text allowFontScaling={false} style={styles.emptyText}>
                {status === ''
                  ? 'Tap Raise Grievance to report an issue. Your submissions and their status will appear here.'
                  : 'Try a different status filter or raise a new grievance.'}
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
  filterWrap: { paddingTop: 12, paddingBottom: 10 },
  filterRow: { paddingHorizontal: 14, gap: 8 },
  filterChip: {
    paddingHorizontal: 14,
    paddingVertical: 8,
    borderRadius: 999,
    borderWidth: 1,
    borderColor: '#CBD5E1',
    backgroundColor: '#FFFFFF',
  },
  filterChipActive: { borderColor: '#D71920', backgroundColor: '#FDECEC' },
  filterChipPressed: { opacity: 0.82 },
  filterChipText: { color: '#475569', fontFamily: fonts.regular, fontSize: 12 },
  filterChipTextActive: { color: '#D71920', fontFamily: fonts.bold },
  raiseButton: {
    minHeight: 44,
    marginHorizontal: 14,
    marginBottom: 10,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 7,
    borderRadius: 10,
    backgroundColor: '#D71920',
  },
  raiseButtonPressed: { opacity: 0.88 },
  raiseButtonText: { color: '#FFFFFF', fontFamily: fonts.bold, fontSize: 13.5 },
  list: { paddingHorizontal: 14, paddingBottom: 30, gap: 10, flexGrow: 1 },
  card: {
    padding: 13,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    backgroundColor: '#FFFFFF',
  },
  cardPressed: { backgroundColor: '#FDECEC', borderColor: '#FDECEC' },
  cardTop: { flexDirection: 'row', alignItems: 'flex-start', gap: 8 },
  subject: { flex: 1, color: '#0F172A', fontFamily: fonts.bold, fontSize: 14, lineHeight: 19 },
  pillRow: { marginTop: 8, flexDirection: 'row', alignItems: 'center', flexWrap: 'wrap', gap: 6 },
  pill: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 4,
    paddingHorizontal: 8,
    paddingVertical: 3,
    borderRadius: 999,
    borderWidth: 1,
  },
  pillText: { fontFamily: fonts.bold, fontSize: 10.5 },
  metaRow: {
    marginTop: 8,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: 10,
  },
  metaItem: { flexDirection: 'row', alignItems: 'center', gap: 5, flexShrink: 1 },
  category: { color: '#64748B', fontFamily: fonts.regular, fontSize: 11.5, flexShrink: 1 },
  date: { color: '#94A3B8', fontFamily: fonts.regular, fontSize: 11 },
  description: { marginTop: 7, color: '#475569', fontFamily: fonts.regular, fontSize: 12.5, lineHeight: 18 },
  resolutionBox: {
    marginTop: 10,
    paddingTop: 10,
    borderTopWidth: 1,
    borderTopColor: '#EEF2F6',
    gap: 4,
  },
  resolutionLabel: {
    color: '#B3141A',
    fontFamily: fonts.bold,
    fontSize: 10.5,
    letterSpacing: 0.3,
    textTransform: 'uppercase',
  },
  resolutionText: { color: '#1E293B', fontFamily: fonts.regular, fontSize: 12.5, lineHeight: 18 },
  resolutionEmpty: { color: '#94A3B8', fontFamily: fonts.regular, fontSize: 12.5, lineHeight: 18 },
  updated: { marginTop: 4, color: '#94A3B8', fontFamily: fonts.regular, fontSize: 10.5 },
  center: { flex: 1, alignItems: 'center', justifyContent: 'center', gap: 10, padding: 24 },
  errorIcon: {
    width: 54,
    height: 54,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 27,
    backgroundColor: '#FDECEC',
  },
  error: { color: '#B3141A', fontFamily: fonts.regular, fontSize: 13, textAlign: 'center', lineHeight: 18 },
  retry: {
    paddingHorizontal: 18,
    paddingVertical: 9,
    borderRadius: 9,
    backgroundColor: '#EEF2F6',
  },
  retryText: { color: '#1E293B', fontFamily: fonts.bold, fontSize: 12.5 },
  empty: { flex: 1, alignItems: 'center', justifyContent: 'center', paddingVertical: 70, gap: 6 },
  emptyTitle: { color: '#475569', fontFamily: fonts.bold, fontSize: 13.5, textAlign: 'center' },
  emptyText: {
    color: '#94A3B8',
    fontFamily: fonts.regular,
    fontSize: 12,
    lineHeight: 17,
    textAlign: 'center',
    paddingHorizontal: 24,
  },
});
