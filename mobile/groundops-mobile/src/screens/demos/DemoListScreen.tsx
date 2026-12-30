import Ionicons from '@expo/vector-icons/Ionicons';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import { useFocusEffect, useNavigation } from '@react-navigation/native';
import { useCallback, useEffect, useRef, useState } from 'react';
import {
  ActivityIndicator,
  FlatList,
  Pressable,
  RefreshControl,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import WorkspaceHeader from '../../components/common/WorkspaceHeader';
import { fonts } from '../../constants/theme';
import { useAuth } from '../../hooks/useAuth';
import type { AppStackParamList } from '../../navigation/AppNavigator';
import { ApiError } from '../../services/api/apiClient';
import { getDemos } from '../../services/api/workspaceService';
import { isOfflineError } from '../../services/offline/offlineMutations';
import {
  demosCacheKey,
  readCache,
  writeCache,
} from '../../services/offline/readCache';
import type {
  DemoMetrics,
  DemoPage,
  DemoRow,
} from '../../types/workspace.types';
import { formatIsoDate } from '../../utils/dateTime';

interface DemoListScreenProps {
  source: 'CP' | 'SEED';
}

function messageFor(error: unknown): string {
  if (error instanceof ApiError) {
    return error.serverMessage || error.message;
  }
  return 'Demos could not be loaded.';
}

function money(value: number): string {
  return `INR ${Number.isFinite(value) ? value.toLocaleString('en-IN', { maximumFractionDigits: 2 }) : '0'}`;
}

const EMPTY_DEMO_METRICS: DemoMetrics = {
  demos: 0,
  observations: 0,
  fieldDays: 0,
  expense: 0,
};

function filterDemoRows(rows: DemoRow[], search: string): DemoRow[] {
  const needle = search.trim().toLowerCase();
  if (!needle) {
    return rows;
  }
  return rows.filter((row) =>
    [row.farmerName, row.crop, row.brand, row.farmerMobile].some(
      (value) =>
        typeof value === 'string' && value.toLowerCase().includes(needle),
    ),
  );
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value);
}

/**
 * Loads a demo page. Successful empty-search pages are cached for offline
 * fallback; offline searches are answered from that cached source page by
 * filtering client-side across farmer name, crop, brand and farmer mobile.
 */
async function loadDemoPage(
  source: 'CP' | 'SEED',
  search: string,
  username: string,
): Promise<DemoPage> {
  const keyword = search.trim();
  const key = username ? demosCacheKey(source, username) : '';
  try {
    const page = await getDemos(source, keyword);
    if (!keyword && key) {
      await writeCache(key, page);
    }
    return page;
  } catch (error) {
    if (!isOfflineError(error) || !key) {
      throw error;
    }
    const cached = await readCache<DemoPage>(key);
    if (!isRecord(cached) || !Array.isArray(cached.content)) {
      throw error;
    }
    const content = cached.content as DemoRow[];
    const metrics =
      isRecord(cached.metrics) && typeof cached.metrics === 'object'
        ? (cached.metrics as unknown as DemoMetrics)
        : EMPTY_DEMO_METRICS;
    return {
      source,
      metrics,
      content: keyword ? filterDemoRows(content, keyword) : content,
    };
  }
}

function DemoRowView({ row }: { row: DemoRow }) {
  const subtitle = [row.crop, row.brand].filter(Boolean).join(' / ');
  return (
    <View style={styles.row}>
      <View style={styles.rowTop}>
        <Text allowFontScaling={false} style={styles.farmer} numberOfLines={1}>
          {row.farmerName || 'Unnamed farmer'}
        </Text>
        <Text allowFontScaling={false} style={styles.status}>
          {row.status || '-'}
        </Text>
      </View>
      {subtitle ? (
        <Text allowFontScaling={false} style={styles.subtitle} numberOfLines={1}>
          {subtitle}
        </Text>
      ) : null}
      <View style={styles.rowMeta}>
        <Text allowFontScaling={false} style={styles.meta}>
          {formatIsoDate(row.demoDate)}
        </Text>
        {row.acres ? (
          <Text allowFontScaling={false} style={styles.meta}>
            {row.acres} acres
          </Text>
        ) : null}
      </View>
    </View>
  );
}

function DemoListScreen({ source }: DemoListScreenProps) {
  const navigation = useNavigation<NativeStackNavigationProp<AppStackParamList>>();
  const { session } = useAuth();
  const username = session?.username ?? '';
  const [page, setPage] = useState<DemoPage | null>(null);
  const [search, setSearch] = useState('');
  const [query, setQuery] = useState('');
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const requestId = useRef(0);

  useEffect(() => {
    const timer = setTimeout(() => setQuery(search.trim()), 350);
    return () => clearTimeout(timer);
  }, [search]);

  const load = useCallback(
    async (isRefresh = false) => {
      const id = requestId.current + 1;
      requestId.current = id;
      if (isRefresh) {
        setRefreshing(true);
      } else {
        setLoading(true);
      }
      setError(null);
      try {
        const result = await loadDemoPage(source, query, username);
        if (requestId.current === id) {
          setPage(result);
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
    [query, source, username],
  );

  useFocusEffect(
    useCallback(() => {
      void load();
    }, [load]),
  );

  const title = source === 'CP' ? 'CP Demo' : 'Seed Demo';
  const metrics = page?.metrics;

  const header = (
    <View style={styles.headerContent}>
      <Text allowFontScaling={false} style={styles.heading}>
        {title} summary
      </Text>
      <View style={styles.metrics}>
        <View style={styles.metric}>
          <Text style={styles.metricLabel}>Demos</Text>
          <Text style={styles.metricValue}>{metrics?.demos ?? 0}</Text>
        </View>
        <View style={styles.metric}>
          <Text style={styles.metricLabel}>Observations</Text>
          <Text style={styles.metricValue}>{metrics?.observations ?? 0}</Text>
        </View>
        <View style={styles.metric}>
          <Text style={styles.metricLabel}>Field days</Text>
          <Text style={styles.metricValue}>{metrics?.fieldDays ?? 0}</Text>
        </View>
        <View style={styles.metric}>
          <Text style={styles.metricLabel}>Expense</Text>
          <Text style={styles.metricValue}>{money(metrics?.expense ?? 0)}</Text>
        </View>
      </View>

      <View style={styles.searchWrap}>
        <Ionicons name="search-outline" size={18} color="#94A3B8" />
        <TextInput
          allowFontScaling={false}
          value={search}
          onChangeText={setSearch}
          placeholder="Search farmer, crop or brand"
          placeholderTextColor="#94A3B8"
          style={styles.searchInput}
        />
        {search ? (
          <Pressable onPress={() => setSearch('')} accessibilityLabel="Clear search">
            <Ionicons name="close-circle" size={18} color="#94A3B8" />
          </Pressable>
        ) : null}
      </View>

      <Pressable
        onPress={() => navigation.navigate('AddDemo', { source })}
        accessibilityRole="button"
        accessibilityLabel="Add demo"
        style={styles.addButton}
      >
        <Ionicons name="add" size={18} color="#FFFFFF" />
        <Text style={styles.addButtonText}>Add Demo</Text>
      </Pressable>
    </View>
  );

  return (
    <SafeAreaView style={styles.safeArea} edges={['top', 'left', 'right', 'bottom']}>
      <WorkspaceHeader title={title} onBack={() => navigation.goBack()} />
      {loading && !page ? (
        <View style={styles.center}>
          <ActivityIndicator size="small" color="#D71920" />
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
          renderItem={({ item }) => <DemoRowView row={item} />}
          ListHeaderComponent={header}
          ListEmptyComponent={
            <View style={styles.empty}>
              <Text style={styles.emptyTitle}>No {title.toLowerCase()} records found</Text>
              <Text style={styles.emptyText}>Create a demo to see it here.</Text>
            </View>
          }
          contentContainerStyle={styles.list}
          refreshControl={
            <RefreshControl
              refreshing={refreshing}
              onRefresh={() => { void load(true); }}
              tintColor="#D71920"
            />
          }
        />
      )}
    </SafeAreaView>
  );
}

export function CpdemosScreen() {
  return <DemoListScreen source="CP" />;
}

export function SeedDemosScreen() {
  return <DemoListScreen source="SEED" />;
}

const styles = StyleSheet.create({
  safeArea: { flex: 1, backgroundColor: '#F3F5F8' },
  list: { padding: 14, gap: 10, paddingBottom: 30 },
  headerContent: { gap: 12, marginBottom: 4 },
  heading: { color: '#0F172A', fontFamily: fonts.bold, fontSize: 18 },
  metrics: { flexDirection: 'row', flexWrap: 'wrap', gap: 8 },
  metric: {
    width: '48.5%',
    padding: 11,
    borderRadius: 10,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    backgroundColor: '#FFFFFF',
  },
  metricLabel: { color: '#64748B', fontFamily: fonts.regular, fontSize: 10.5 },
  metricValue: { marginTop: 3, color: '#0F172A', fontFamily: fonts.bold, fontSize: 17 },
  searchWrap: {
    minHeight: 44,
    paddingHorizontal: 12,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    borderRadius: 9,
    borderWidth: 1,
    borderColor: '#CBD5E1',
    backgroundColor: '#FFFFFF',
  },
  searchInput: { flex: 1, color: '#0F172A', fontFamily: fonts.regular, fontSize: 13 },
  addButton: {
    minHeight: 42,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 7,
    borderRadius: 9,
    backgroundColor: '#D71920',
  },
  addButtonText: { color: '#FFFFFF', fontFamily: fonts.bold, fontSize: 13 },
  row: {
    padding: 13,
    borderRadius: 11,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    backgroundColor: '#FFFFFF',
  },
  rowTop: { flexDirection: 'row', alignItems: 'center', gap: 8 },
  farmer: { flex: 1, color: '#0F172A', fontFamily: fonts.bold, fontSize: 13.5 },
  status: { color: '#94A3B8', fontFamily: fonts.regular, fontSize: 10.5 },
  subtitle: { marginTop: 4, color: '#475569', fontFamily: fonts.regular, fontSize: 12 },
  rowMeta: { marginTop: 7, flexDirection: 'row', gap: 12 },
  meta: { color: '#94A3B8', fontFamily: fonts.regular, fontSize: 10.5 },
  center: { flex: 1, alignItems: 'center', justifyContent: 'center', gap: 10, padding: 24 },
  error: { color: '#B3141A', fontFamily: fonts.regular, fontSize: 13, textAlign: 'center' },
  retry: { paddingHorizontal: 16, paddingVertical: 8, borderRadius: 8, backgroundColor: '#EEF2F6' },
  retryText: { color: '#1E293B', fontFamily: fonts.bold, fontSize: 12 },
  empty: { alignItems: 'center', paddingVertical: 50, gap: 5 },
  emptyTitle: { color: '#475569', fontFamily: fonts.bold, fontSize: 13.5, textAlign: 'center' },
  emptyText: { color: '#94A3B8', fontFamily: fonts.regular, fontSize: 12 },
});
