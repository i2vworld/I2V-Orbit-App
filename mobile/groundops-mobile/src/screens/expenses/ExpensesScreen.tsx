import Ionicons from '@expo/vector-icons/Ionicons';
import { useFocusEffect, useNavigation } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import { useCallback, useState } from 'react';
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
import type { AppStackParamList } from '../../navigation/AppNavigator';
import { ApiError } from '../../services/api/apiClient';
import { getExpenses } from '../../services/api/workspaceService';
import type { ExpensePage, ExpenseRow } from '../../types/workspace.types';

type Tab = 'pending' | 'submitted';

function messageFor(error: unknown): string {
  if (error instanceof ApiError) {
    return error.serverMessage || error.message;
  }
  return 'Expenses could not be loaded.';
}

function money(value: string | null): string {
  const amount = Number(value);
  return `INR ${Number.isFinite(amount) ? amount.toLocaleString('en-IN', { maximumFractionDigits: 2 }) : '0'}`;
}

function ExpenseRowView({ row }: { row: ExpenseRow }) {
  return (
    <View style={styles.row}>
      <View style={styles.rowTop}>
        <Text allowFontScaling={false} style={styles.type} numberOfLines={1}>
          {row.expenseType || 'Expense'}
        </Text>
        <Text allowFontScaling={false} style={styles.amount}>
          {money(row.amount)}
        </Text>
      </View>
      <View style={styles.rowMeta}>
        <Text allowFontScaling={false} style={styles.meta}>
          {row.claimedOn || '-'}
        </Text>
        <Text
          allowFontScaling={false}
          style={[
            styles.status,
            row.status === '1' ? styles.approved : null,
            row.status === '2' ? styles.rejected : null,
          ]}
        >
          {row.statusLabel || 'Pending'}
        </Text>
      </View>
      {row.remarks ? (
        <Text allowFontScaling={false} style={styles.remarks} numberOfLines={2}>
          {row.remarks}
        </Text>
      ) : null}
    </View>
  );
}

export default function ExpensesScreen() {
  const navigation = useNavigation<NativeStackNavigationProp<AppStackParamList>>();
  const [tab, setTab] = useState<Tab>('pending');
  const [page, setPage] = useState<ExpensePage | null>(null);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(
    async (isRefresh = false) => {
      if (isRefresh) {
        setRefreshing(true);
      } else {
        setLoading(true);
      }
      setError(null);
      try {
        setPage(await getExpenses(tab));
      } catch (loadError) {
        setError(messageFor(loadError));
      } finally {
        setLoading(false);
        setRefreshing(false);
      }
    },
    [tab],
  );

  useFocusEffect(
    useCallback(() => {
      void load();
    }, [load]),
  );

  return (
    <SafeAreaView style={styles.safeArea} edges={['top', 'left', 'right', 'bottom']}>
      <WorkspaceHeader title="Expenses" onBack={() => navigation.goBack()} />
      <View style={styles.tabs}>
        <Pressable
          onPress={() => setTab('pending')}
          accessibilityRole="button"
          accessibilityLabel="My approval pending"
          style={[styles.tab, tab === 'pending' ? styles.tabActive : null]}
        >
          <Text
            allowFontScaling={false}
            style={[styles.tabText, tab === 'pending' ? styles.tabTextActive : null]}
          >
            My approval pending
          </Text>
        </Pressable>
        <Pressable
          onPress={() => setTab('submitted')}
          accessibilityRole="button"
          accessibilityLabel="Expenses submitted"
          style={[styles.tab, tab === 'submitted' ? styles.tabActive : null]}
        >
          <Text
            allowFontScaling={false}
            style={[styles.tabText, tab === 'submitted' ? styles.tabTextActive : null]}
          >
            Expenses submitted
          </Text>
        </Pressable>
      </View>

      <Pressable
        onPress={() => navigation.navigate('AddExpense')}
        accessibilityRole="button"
        accessibilityLabel="Add expense"
        style={styles.addButton}
      >
        <Ionicons name="add" size={18} color="#FFFFFF" />
        <Text style={styles.addText}>Add Expense</Text>
      </Pressable>

      {loading && !page ? (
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
          data={page?.content ?? []}
          keyExtractor={(item) => item.id}
          renderItem={({ item }) => <ExpenseRowView row={item} />}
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
              <Text style={styles.emptyTitle}>No expenses to display</Text>
              <Text style={styles.emptyText}>
                {tab === 'pending'
                  ? 'Claims awaiting your approval will appear here.'
                  : 'Expenses you submit will appear here.'}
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
  type: { flex: 1, color: '#17191C', fontFamily: fonts.bold, fontSize: 13.5 },
  amount: { color: '#17191C', fontFamily: fonts.bold, fontSize: 13.5 },
  rowMeta: { marginTop: 5, flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' },
  meta: { color: '#8A8F96', fontFamily: fonts.regular, fontSize: 10.5 },
  status: { color: '#9A6B00', fontFamily: fonts.bold, fontSize: 10.5 },
  approved: { color: '#1E7A3C' },
  rejected: { color: '#B4232E' },
  remarks: { marginTop: 6, color: '#6E737A', fontFamily: fonts.regular, fontSize: 11.5 },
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