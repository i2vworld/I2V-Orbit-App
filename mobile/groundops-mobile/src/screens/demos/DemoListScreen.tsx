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
import type { AppStackParamList } from '../../navigation/AppNavigator';
import { ApiError } from '../../services/api/apiClient';
import { getDemos } from '../../services/api/workspaceService';
import type { DemoPage, DemoRow } from '../../types/workspace.types';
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
        const result = await getDemos(source, query);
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
    [query, source],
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
        <Ionicons name="search-outline" size={18} color="#8A8F96" />
        <TextInput
          allowFontScaling={false}
          value={search}
          onChangeText={setSearch}
          placeholder="Search farmer, crop or brand"
          placeholderTextColor="#9AA0A7"
          style={styles.searchInput}
        />
        {search ? (
          <Pressable onPress={() => setSearch('')} accessibilityLabel="Clear search">
            <Ionicons name="close-circle" size={18} color="#9AA0A7" />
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
              tintColor="#E00000"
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
  safeArea: { flex: 1, backgroundColor: '#F5F6F7' },
  list: { padding: 14, gap: 10, paddingBottom: 30 },
  headerContent: { gap: 12, marginBottom: 4 },
  heading: { color: '#17191C', fontFamily: fonts.bold, fontSize: 18 },
  metrics: { flexDirection: 'row', flexWrap: 'wrap', gap: 8 },
  metric: {
    width: '48.5%',
    padding: 11,
    borderRadius: 10,
    borderWidth: 1,
    borderColor: '#E3E5E8',
    backgroundColor: '#FFFFFF',
  },
  metricLabel: { color: '#7B8088', fontFamily: fonts.regular, fontSize: 10.5 },
  metricValue: { marginTop: 3, color: '#17191C', fontFamily: fonts.bold, fontSize: 17 },
  searchWrap: {
    minHeight: 44,
    paddingHorizontal: 12,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    borderRadius: 9,
    borderWidth: 1,
    borderColor: '#D9DCE0',
    backgroundColor: '#FFFFFF',
  },
  searchInput: { flex: 1, color: '#17191C', fontFamily: fonts.regular, fontSize: 13 },
  addButton: {
    minHeight: 42,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 7,
    borderRadius: 9,
    backgroundColor: '#D90000',
  },
  addButtonText: { color: '#FFFFFF', fontFamily: fonts.bold, fontSize: 13 },
  row: {
    padding: 13,
    borderRadius: 11,
    borderWidth: 1,
    borderColor: '#E5E6E8',
    backgroundColor: '#FFFFFF',
  },
  rowTop: { flexDirection: 'row', alignItems: 'center', gap: 8 },
  farmer: { flex: 1, color: '#17191C', fontFamily: fonts.bold, fontSize: 13.5 },
  status: { color: '#8A8F96', fontFamily: fonts.regular, fontSize: 10.5 },
  subtitle: { marginTop: 4, color: '#62676E', fontFamily: fonts.regular, fontSize: 12 },
  rowMeta: { marginTop: 7, flexDirection: 'row', gap: 12 },
  meta: { color: '#8A8F96', fontFamily: fonts.regular, fontSize: 10.5 },
  center: { flex: 1, alignItems: 'center', justifyContent: 'center', gap: 10, padding: 24 },
  error: { color: '#B4232E', fontFamily: fonts.regular, fontSize: 13, textAlign: 'center' },
  retry: { paddingHorizontal: 16, paddingVertical: 8, borderRadius: 8, backgroundColor: '#F0F0F2' },
  retryText: { color: '#22252A', fontFamily: fonts.bold, fontSize: 12 },
  empty: { alignItems: 'center', paddingVertical: 50, gap: 5 },
  emptyTitle: { color: '#4B5057', fontFamily: fonts.bold, fontSize: 13.5, textAlign: 'center' },
  emptyText: { color: '#8A8F96', fontFamily: fonts.regular, fontSize: 12 },
});
