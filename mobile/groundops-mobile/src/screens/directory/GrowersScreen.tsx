import Ionicons from '@expo/vector-icons/Ionicons';
import { useFocusEffect } from '@react-navigation/native';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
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
import ScreenHeader from '../../components/common/ScreenHeader';
import { formatDisplayDate } from '../../components/expenses/expenseFormat';
import { fonts } from '../../constants/theme';
import type { AppStackParamList } from '../../navigation/AppNavigator';
import { ApiError } from '../../services/api/apiClient';
import { getGrowers } from '../../services/api/growersService';
import type { GrowerRecord } from '../../types/growers.types';

type Props = NativeStackScreenProps<AppStackParamList, 'Growers'>;

const SEARCH_DEBOUNCE_MS = 300;

interface LoadOptions {
  refresh?: boolean;
  silent?: boolean;
}

function messageFor(error: unknown): string {
  if (error instanceof ApiError) {
    return error.serverMessage || error.message;
  }
  return 'Growers could not be loaded.';
}

function demosLabel(count: number): string {
  return `${count} ${count === 1 ? 'demo' : 'demos'}`;
}

function GrowerCard({ grower }: { grower: GrowerRecord }) {
  const name = grower.name || 'Unnamed grower';
  const mobile = grower.mobile ?? '';
  const village = grower.village ?? '';
  const cropBrand = [grower.crop, grower.brand].filter(Boolean).join(' · ');
  const lastDemo = formatDisplayDate(grower.lastDemoDate);

  return (
    <View style={styles.card}>
      <Text allowFontScaling={false} style={styles.name} numberOfLines={2}>
        {name}
      </Text>
      <View style={styles.infoRow}>
        <Ionicons name="call-outline" size={13} color="#64748B" />
        <Text
          allowFontScaling={false}
          style={[styles.infoText, mobile ? null : styles.infoMuted]}
        >
          {mobile || 'Mobile not available'}
        </Text>
      </View>
      <View style={styles.infoRow}>
        <Ionicons name="location-outline" size={13} color="#64748B" />
        <Text
          allowFontScaling={false}
          style={[styles.infoText, village ? null : styles.infoMuted]}
        >
          {village || 'Village not specified'}
        </Text>
      </View>
      <View style={styles.infoRow}>
        <Ionicons name="leaf-outline" size={13} color="#64748B" />
        <Text
          allowFontScaling={false}
          style={[styles.infoText, cropBrand ? null : styles.infoMuted]}
        >
          {cropBrand || 'Crop / brand not specified'}
        </Text>
      </View>
      <View style={styles.statsRow}>
        <Ionicons name="flask-outline" size={13} color="#475569" />
        <Text allowFontScaling={false} style={styles.statsText}>
          <Text style={styles.statsStrong}>{demosLabel(grower.demoCount)}</Text>
          {lastDemo ? ` · Last demo ${lastDemo}` : ''}
        </Text>
      </View>
    </View>
  );
}

export default function GrowersScreen({ navigation }: Props) {
  const [search, setSearch] = useState('');
  const [query, setQuery] = useState('');
  const [data, setData] = useState<GrowerRecord[] | null>(null);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const requestIdRef = useRef(0);
  const loadedQueryRef = useRef<string | null>(null);

  useEffect(() => {
    const timer = setTimeout(() => {
      setQuery(search.trim());
    }, SEARCH_DEBOUNCE_MS);
    return () => clearTimeout(timer);
  }, [search]);

  const load = useCallback(async (value: string, options: LoadOptions = {}) => {
    const { refresh = false, silent = false } = options;
    const requestId = ++requestIdRef.current;
    if (refresh) {
      setRefreshing(true);
    } else if (!silent) {
      setLoading(true);
    }
    setError(null);
    try {
      const result = await getGrowers(value);
      if (requestId !== requestIdRef.current) {
        return;
      }
      setData(result.content);
      loadedQueryRef.current = value.trim();
    } catch (loadError) {
      if (requestId !== requestIdRef.current) {
        return;
      }
      setError(messageFor(loadError));
    } finally {
      if (requestId === requestIdRef.current) {
        setLoading(false);
        setRefreshing(false);
      }
    }
  }, []);

  useFocusEffect(
    useCallback(() => {
      const silent = loadedQueryRef.current === query;
      void load(query, { silent });
    }, [load, query]),
  );

  const hasQuery = query.length > 0;

  return (
    <SafeAreaView style={styles.safeArea} edges={['top', 'left', 'right', 'bottom']}>
      <ScreenHeader title="Growers" onBack={() => navigation.goBack()} />
      <View style={styles.searchWrap}>
        <Ionicons name="search-outline" size={18} color="#94A3B8" />
        <TextInput
          value={search}
          onChangeText={setSearch}
          placeholder="Search grower, mobile, village or crop"
          placeholderTextColor="#94A3B8"
          style={styles.search}
          autoCapitalize="none"
          autoCorrect={false}
          returnKeyType="search"
          accessibilityLabel="Search growers"
          testID="growers-search-input"
        />
        {search.length > 0 ? (
          <Pressable
            onPress={() => setSearch('')}
            accessibilityRole="button"
            accessibilityLabel="Clear search"
            hitSlop={8}
            style={styles.clearButton}
          >
            <Ionicons name="close-circle" size={17} color="#94A3B8" />
          </Pressable>
        ) : null}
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
              void load(query);
            }}
            accessibilityRole="button"
            accessibilityLabel="Retry loading growers"
            testID="growers-retry"
            style={styles.retry}
          >
            <Text allowFontScaling={false} style={styles.retryText}>
              Retry
            </Text>
          </Pressable>
        </View>
      ) : (
        <FlatList
          data={data ?? []}
          keyExtractor={(item) => item.id}
          renderItem={({ item }) => <GrowerCard grower={item} />}
          contentContainerStyle={styles.list}
          keyboardShouldPersistTaps="handled"
          keyboardDismissMode="on-drag"
          refreshControl={
            <RefreshControl
              refreshing={refreshing}
              onRefresh={() => {
                void load(query, { refresh: true });
              }}
              tintColor="#D71920"
              colors={['#D71920']}
            />
          }
          ListHeaderComponent={
            data && data.length > 0 ? (
              <Text allowFontScaling={false} style={styles.summary}>
                {data.length} {data.length === 1 ? 'grower' : 'growers'}
                {hasQuery ? ` matching "${query}"` : ''}
              </Text>
            ) : undefined
          }
          ListEmptyComponent={
            <View style={styles.empty}>
              <Ionicons name="people-outline" size={30} color="#CBD5E1" />
              <Text allowFontScaling={false} style={styles.emptyTitle}>
                No growers found
              </Text>
              <Text allowFontScaling={false} style={styles.emptyText}>
                {hasQuery
                  ? `No growers match "${query}". Try a different name, mobile, village or crop.`
                  : 'Growers will appear here once they are available for your account.'}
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
  searchWrap: {
    margin: 14,
    marginBottom: 0,
    minHeight: 42,
    paddingHorizontal: 12,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    borderRadius: 9,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    backgroundColor: '#FFFFFF',
  },
  search: {
    flex: 1,
    color: '#0F172A',
    fontFamily: fonts.regular,
    fontSize: 13,
  },
  clearButton: { padding: 2 },
  list: { padding: 14, paddingBottom: 30, gap: 10, flexGrow: 1 },
  summary: {
    paddingBottom: 4,
    color: '#64748B',
    fontFamily: fonts.regular,
    fontSize: 12,
  },
  card: {
    padding: 14,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: '#E2E8F0',
    backgroundColor: '#FFFFFF',
  },
  name: { color: '#0F172A', fontFamily: fonts.bold, fontSize: 14.5 },
  infoRow: {
    marginTop: 6,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
  },
  infoText: {
    flex: 1,
    color: '#475569',
    fontFamily: fonts.regular,
    fontSize: 12.5,
  },
  infoMuted: { color: '#94A3B8' },
  statsRow: {
    marginTop: 11,
    paddingTop: 9,
    borderTopWidth: 1,
    borderTopColor: '#EEF2F6',
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
  },
  statsText: {
    flex: 1,
    color: '#475569',
    fontFamily: fonts.regular,
    fontSize: 11.5,
  },
  statsStrong: { color: '#1E293B', fontFamily: fonts.bold },
  center: {
    flex: 1,
    minHeight: 220,
    alignItems: 'center',
    justifyContent: 'center',
    paddingHorizontal: 24,
    gap: 10,
  },
  error: { color: '#B3141A', fontFamily: fonts.regular, fontSize: 13, textAlign: 'center' },
  retry: {
    paddingHorizontal: 16,
    paddingVertical: 8,
    borderRadius: 8,
    backgroundColor: '#EEF2F6',
  },
  retryText: { color: '#1E293B', fontFamily: fonts.bold, fontSize: 12 },
  empty: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
    paddingVertical: 70,
    gap: 6,
  },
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
