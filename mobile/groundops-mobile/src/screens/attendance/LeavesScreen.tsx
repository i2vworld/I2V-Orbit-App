import Ionicons from '@expo/vector-icons/Ionicons';
import { useFocusEffect, useNavigation } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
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
import WorkspaceHeader from '../../components/common/WorkspaceHeader';
import { fonts } from '../../constants/theme';
import { useAuth } from '../../hooks/useAuth';
import type { AppStackParamList } from '../../navigation/AppNavigator';
import { ApiError } from '../../services/api/apiClient';
import { getMyLeaves } from '../../services/api/leaveService';
import type { LeavePage, LeaveRecord } from '../../types/attendance.types';
import { formatLegacyDate } from '../../utils/dateTime';

type Tab = 'pending' | 'completed';

function messageFor(error: unknown): string {
  if (error instanceof ApiError) {
    return error.serverMessage || error.message;
  }
  return 'Leaves could not be loaded.';
}

function LeaveRowView({ leave }: { leave: LeaveRecord }) {
  return (
    <View style={styles.row}>
      <View style={styles.rowTop}>
        <Text allowFontScaling={false} style={styles.purpose} numberOfLines={1}>
          {leave.purpose || 'Leave'}
        </Text>
        <Text allowFontScaling={false} style={styles.status}>
          {leave.statusLabel}
        </Text>
      </View>
      <Text allowFontScaling={false} style={styles.dates}>
        {formatLegacyDate(leave.fromDate)} - {formatLegacyDate(leave.toDate)}
      </Text>
      {leave.remarks ? (
        <Text allowFontScaling={false} style={styles.remarks} numberOfLines={2}>
          {leave.remarks}
        </Text>
      ) : null}
    </View>
  );
}

export default function LeavesScreen() {
  const navigation = useNavigation<NativeStackNavigationProp<AppStackParamList>>();
  const { session } = useAuth();
  const [tab, setTab] = useState<Tab>('pending');
  const [leaves, setLeaves] = useState<LeavePage | null>(null);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(
    async (isRefresh = false) => {
      if (!session?.username) {
        setLoading(false);
        return;
      }
      if (isRefresh) {
        setRefreshing(true);
      } else {
        setLoading(true);
      }
      setError(null);
      try {
        setLeaves(await getMyLeaves(session.username));
      } catch (loadError) {
        setError(messageFor(loadError));
      } finally {
        setLoading(false);
        setRefreshing(false);
      }
    },
    [session?.username],
  );

  useFocusEffect(
    useCallback(() => {
      void load();
    }, [load]),
  );

  const visible = useMemo(
    () =>
      (leaves?.content ?? []).filter((leave) =>
        tab === 'pending' ? leave.statusCode === 0 : leave.statusCode !== 0,
      ),
    [leaves?.content, tab],
  );

  return (
    <SafeAreaView style={styles.safeArea} edges={['top', 'left', 'right', 'bottom']}>
      <WorkspaceHeader title="Leaves" onBack={() => navigation.goBack()} />

      <View style={styles.tabs}>
        <Pressable
          onPress={() => setTab('pending')}
          accessibilityRole="button"
          accessibilityLabel="To be approved"
          style={[styles.tab, tab === 'pending' ? styles.tabActive : null]}
        >
          <Text
            allowFontScaling={false}
            style={[styles.tabText, tab === 'pending' ? styles.tabTextActive : null]}
          >
            To be approved
          </Text>
        </Pressable>
        <Pressable
          onPress={() => setTab('completed')}
          accessibilityRole="button"
          accessibilityLabel="Approved or rejected"
          style={[styles.tab, tab === 'completed' ? styles.tabActive : null]}
        >
          <Text
            allowFontScaling={false}
            style={[styles.tabText, tab === 'completed' ? styles.tabTextActive : null]}
          >
            Approved / Rejected
          </Text>
        </Pressable>
      </View>

      <Pressable
        onPress={() => navigation.navigate('AddLeave')}
        accessibilityRole="button"
        accessibilityLabel="New leave request"
        style={styles.addButton}
      >
        <Ionicons name="add" size={18} color="#FFFFFF" />
        <Text style={styles.addText}>New leave request</Text>
      </Pressable>

      {loading && !leaves ? (
        <View style={styles.center}>
          <ActivityIndicator size="small" color="#E00000" />
        </View>
      ) : error ? (
        <View style={styles.center}>
          <Text style={styles.error}>{error}</Text>
          <Pressable onPress={() => { void load(); }} style={styles.retry}>
            <Text style={styles.retryText}>Retry</Text>
          </Pressable>
        </View>
      ) : (
        <FlatList
          data={visible}
          keyExtractor={(item) => item.id}
          renderItem={({ item }) => <LeaveRowView leave={item} />}
          contentContainerStyle={styles.list}
          refreshControl={
            <RefreshControl
              refreshing={refreshing}
              onRefresh={() => { void load(true); }}
              tintColor="#E00000"
            />
          }
          ListEmptyComponent={
            <View style={styles.empty}>
              <Text style={styles.emptyTitle}>No leave requests</Text>
              <Text style={styles.emptyText}>
                {tab === 'pending'
                  ? 'Leave requests awaiting approval will appear here.'
                  : 'Approved and rejected leave requests will appear here.'}
              </Text>
            </View>
          }
        />
      )}
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: { flex: 1, backgroundColor: '#F5F6F7' },
  tabs: {
    margin: 14,
    marginBottom: 10,
    padding: 3,
    flexDirection: 'row',
    borderRadius: 10,
    backgroundColor: '#E9EAEC',
  },
  tab: { flex: 1, minHeight: 36, alignItems: 'center', justifyContent: 'center', borderRadius: 8 },
  tabActive: { backgroundColor: '#FFFFFF' },
  tabText: { color: '#6E737A', fontFamily: fonts.bold, fontSize: 11.5, textAlign: 'center' },
  tabTextActive: { color: '#17191C' },
  addButton: {
    minHeight: 42,
    marginHorizontal: 14,
    marginBottom: 10,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 7,
    borderRadius: 9,
    backgroundColor: '#D90000',
  },
  addText: { color: '#FFFFFF', fontFamily: fonts.bold, fontSize: 13 },
  list: { paddingHorizontal: 14, paddingBottom: 30, gap: 10, flexGrow: 1 },
  row: {
    padding: 13,
    borderRadius: 11,
    borderWidth: 1,
    borderColor: '#E5E6E8',
    backgroundColor: '#FFFFFF',
  },
  rowTop: { flexDirection: 'row', alignItems: 'center', gap: 10 },
  purpose: { flex: 1, color: '#17191C', fontFamily: fonts.bold, fontSize: 13.5 },
  status: { color: '#6E737A', fontFamily: fonts.regular, fontSize: 10.5 },
  dates: { marginTop: 5, color: '#62676E', fontFamily: fonts.regular, fontSize: 11.5 },
  remarks: { marginTop: 5, color: '#8A8F96', fontFamily: fonts.regular, fontSize: 11 },
  center: { flex: 1, alignItems: 'center', justifyContent: 'center', gap: 10, padding: 24 },
  error: { color: '#B4232E', fontFamily: fonts.regular, fontSize: 13, textAlign: 'center' },
  retry: { paddingHorizontal: 16, paddingVertical: 8, borderRadius: 8, backgroundColor: '#F0F0F2' },
  retryText: { color: '#22252A', fontFamily: fonts.bold, fontSize: 12 },
  empty: { flex: 1, alignItems: 'center', justifyContent: 'center', paddingVertical: 70, gap: 6 },
  emptyTitle: { color: '#4B5057', fontFamily: fonts.bold, fontSize: 13.5, textAlign: 'center' },
  emptyText: {
    color: '#8A8F96',
    fontFamily: fonts.regular,
    fontSize: 12,
    lineHeight: 17,
    textAlign: 'center',
    paddingHorizontal: 24,
  },
});