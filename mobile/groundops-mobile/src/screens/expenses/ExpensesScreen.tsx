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
import { expenseStatusKind } from '../../components/expenses/expenseFormat';
import { fonts } from '../../constants/theme';
import { useAuth } from '../../hooks/useAuth';
import type { ExpenseStackParamList } from '../../navigation/AppNavigator';
import { ApiError } from '../../services/api/apiClient';
import { getExpenses } from '../../services/api/workspaceService';
import {
  cachedOrFetch,
  expensesCacheKey,
} from '../../services/offline/readCache';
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

function ExpenseRowView({ row, onPress }: { row: ExpenseRow; onPress: () => void }) {
  const pending = expenseStatusKind(row.status, row.statusLabel) === 'pending';
  return (
    <Pressable
      onPress={onPress}
      accessibilityRole="button"
      accessibilityLabel={`Open expense ${row.expenseType || 'Expense'}`}
      testID={`expense-row-${row.id}`}
      style={({ pressed }) => [styles.row, pressed ? styles.rowPressed : null]}
    >
      <View style={styles.rowBody}>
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
          <View style={styles.metaRight}>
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
            {pending ? (
              <View style={styles.reviewHint}>
                <Text allowFontScaling={false} style={styles.reviewHintText}>
                  Review
                </Text>
              </View>
            ) : null}
          </View>
        </View>
        {row.remarks ? (
          <Text allowFontScaling={false} style={styles.remarks} numberOfLines={2}>
            {row.remarks}
          </Text>
        ) : null}
      </View>
      <Ionicons name="chevron-forward" size={18} color="#94A3B8" />
    </Pressable>
  );
}

export default function ExpensesScreen() {
  const navigation = useNavigation<NativeStackNavigationProp<ExpenseStackParamList>>();
  const { session } = useAuth();
  const username = session?.username ?? '';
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
        const next = username
          ? await cachedOrFetch(expensesCacheKey(tab, username), () =>
              getExpenses(tab),
            )
          : await getExpenses(tab);
        setPage(next);
      } catch (loadError) {
        setError(messageFor(loadError));
      } finally {
        setLoading(false);
        setRefreshing(false);
      }
    },
    [tab, username],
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
        testID="add-expense-button"
        style={({ pressed }) => [styles.addButton, pressed ? styles.addButtonPressed : null]}
      >
        <Ionicons name="add" size={18} color="#FFFFFF" />
        <Text allowFontScaling={false} style={styles.addText}>
          Add Expense
        </Text>
      </Pressable>

      {loading && !page ? (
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
            accessibilityRole="button"
            accessibilityLabel="Retry loading expenses"
            style={styles.retry}
          >
            <Text allowFontScaling={false} style={styles.retryText}>
              Retry
            </Text>
          </Pressable>
        </View>
      ) : (
        <FlatList
          data={page?.content ?? []}
          keyExtractor={(item) => item.id}
          renderItem={({ item }) => (
            <ExpenseRowView
              row={item}
              onPress={() => navigation.navigate('ExpenseDetail', { expenseId: item.id })}
            />
          )}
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
            <View style={styles.empty}>
              <Ionicons name="receipt-outline" size={30} color="#CBD5E1" />
              <Text allowFontScaling={false} style={styles.emptyTitle}>
                No expenses to display
              </Text>
              <Text allowFontScaling={false} style={styles.emptyText}>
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
  safeArea: { flex: 1, backgroundColor: '#F3F5F8' },
  tabs: {
    margin: 14,
    marginBottom: 10,
    padding: 3,
    flexDirection: 'row',
    borderRadius: 10,
    backgroundColor: '#EEF2F6',
  },
  tab: { flex: 1, minHeight: 36, alignItems: 'center', justifyContent: 'center', borderRadius: 8 },
  tabActive: { backgroundColor: '#FFFFFF' },
  tabText: { color: '#64748B', fontFamily: fonts.bold, fontSize: 11.5, textAlign: 'center' },
  tabTextActive: { color: '#0F172A' },
  addButton: {
    minHeight: 42,
    marginHorizontal: 14,
    marginBottom: 10,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 7,
    borderRadius: 9,
    backgroundColor: '#D71920',
  },
  addButtonPressed: { opacity: 0.88 },
  addText: { color: '#FFFFFF', fontFamily: fonts.bold, fontSize: 13 },
  list: { paddingHorizontal: 14, paddingBottom: 30, gap: 10, flexGrow: 1 },
  row: {
    padding: 13,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    borderRadius: 11,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    backgroundColor: '#FFFFFF',
  },
  rowPressed: { backgroundColor: '#FDECEC', borderColor: '#FDECEC' },
  rowBody: { flex: 1 },
  rowTop: { flexDirection: 'row', alignItems: 'center', gap: 10 },
  type: { flex: 1, color: '#0F172A', fontFamily: fonts.bold, fontSize: 13.5 },
  amount: { color: '#0F172A', fontFamily: fonts.bold, fontSize: 13.5 },
  rowMeta: { marginTop: 5, flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' },
  meta: { color: '#94A3B8', fontFamily: fonts.regular, fontSize: 10.5 },
  metaRight: { flexDirection: 'row', alignItems: 'center', gap: 7 },
  status: { color: '#B45309', fontFamily: fonts.bold, fontSize: 10.5 },
  approved: { color: '#15803D' },
  rejected: { color: '#B3141A' },
  reviewHint: {
    paddingHorizontal: 7,
    paddingVertical: 2.5,
    borderRadius: 999,
    backgroundColor: '#FDECEC',
  },
  reviewHintText: { color: '#B3141A', fontFamily: fonts.bold, fontSize: 9.5, letterSpacing: 0.2 },
  remarks: { marginTop: 6, color: '#64748B', fontFamily: fonts.regular, fontSize: 11.5 },
  center: { flex: 1, alignItems: 'center', justifyContent: 'center', gap: 10, padding: 24 },
  error: { color: '#B3141A', fontFamily: fonts.regular, fontSize: 13, textAlign: 'center' },
  retry: { paddingHorizontal: 16, paddingVertical: 8, borderRadius: 8, backgroundColor: '#EEF2F6' },
  retryText: { color: '#1E293B', fontFamily: fonts.bold, fontSize: 12 },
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
