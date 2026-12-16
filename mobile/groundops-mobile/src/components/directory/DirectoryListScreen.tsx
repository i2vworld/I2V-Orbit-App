import Ionicons from '@expo/vector-icons/Ionicons';
import { useCallback, useEffect, useState } from 'react';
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
import ScreenHeader from '../common/ScreenHeader';
import { fonts } from '../../constants/theme';
import { ApiError } from '../../services/api/apiClient';
import type {
  MobileDirectoryItem,
  PageResponse,
} from '../../types/attendance.types';

interface DirectoryListScreenProps {
  title: string;
  emptyText: string;
  onBack: () => void;
  load: (search: string) => Promise<PageResponse<MobileDirectoryItem>>;
}

function messageFor(error: unknown): string {
  if (error instanceof ApiError) {
    return error.serverMessage || error.message;
  }
  return 'Directory could not be loaded.';
}

export default function DirectoryListScreen({
  title,
  emptyText,
  onBack,
  load,
}: DirectoryListScreenProps) {
  const [search, setSearch] = useState('');
  const [data, setData] = useState<PageResponse<MobileDirectoryItem> | null>(null);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const fetch = useCallback(
    async (value: string, refresh = false) => {
      if (refresh) {
        setRefreshing(true);
      } else {
        setLoading(true);
      }
      setError(null);
      try {
        setData(await load(value));
      } catch (loadError) {
        setError(messageFor(loadError));
      } finally {
        setLoading(false);
        setRefreshing(false);
      }
    },
    [load],
  );

  useEffect(() => {
    const timer = setTimeout(() => {
      void fetch(search);
    }, 250);
    return () => clearTimeout(timer);
  }, [fetch, search]);

  return (
    <SafeAreaView style={styles.safeArea} edges={['top', 'left', 'right', 'bottom']}>
      <ScreenHeader title={title} onBack={onBack} />
      <View style={styles.searchWrap}>
        <Ionicons name="search-outline" size={18} color="#8B929A" />
        <TextInput
          value={search}
          onChangeText={setSearch}
          placeholder="Search"
          placeholderTextColor="#8B929A"
          style={styles.search}
          autoCapitalize="none"
          autoCorrect={false}
        />
      </View>
      {loading ? (
        <View style={styles.center}>
          <ActivityIndicator size="small" color="#E00000" />
        </View>
      ) : error ? (
        <View style={styles.center}>
          <Text style={styles.error}>{error}</Text>
          <Pressable
            onPress={() => {
              void fetch(search);
            }}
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
              onRefresh={() => {
                void fetch(search, true);
              }}
              tintColor="#E00000"
            />
          }
          ListEmptyComponent={
            <View style={styles.center}>
              <Text style={styles.empty}>{emptyText}</Text>
            </View>
          }
          renderItem={({ item }) => (
            <View style={styles.row}>
              <View style={styles.rowTop}>
                <Text allowFontScaling={false} style={styles.name}>
                  {item.name || '—'}
                </Text>
                <View
                  style={[
                    styles.statusDot,
                    item.active ? styles.activeDot : styles.inactiveDot,
                  ]}
                />
              </View>
              <Text allowFontScaling={false} style={styles.meta}>
                {[item.code, item.type, item.mobile].filter(Boolean).join(' · ') || '—'}
              </Text>
              <Text allowFontScaling={false} style={styles.location}>
                {[item.unitName, item.squadName, item.territoryName]
                  .filter(Boolean)
                  .join(' / ') || '—'}
              </Text>
            </View>
          )}
        />
      )}
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: { flex: 1, backgroundColor: '#F5F6F7' },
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
    borderColor: '#E0E2E5',
    backgroundColor: '#FFFFFF',
  },
  search: {
    flex: 1,
    color: '#17191C',
    fontFamily: fonts.regular,
    fontSize: 13,
  },
  list: { padding: 14, gap: 10, flexGrow: 1 },
  row: {
    padding: 14,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: '#E5E6E8',
    backgroundColor: '#FFFFFF',
  },
  rowTop: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: 10,
  },
  name: {
    flex: 1,
    color: '#17191C',
    fontFamily: fonts.bold,
    fontSize: 14,
  },
  statusDot: { width: 8, height: 8, borderRadius: 4 },
  activeDot: { backgroundColor: '#1AA650' },
  inactiveDot: { backgroundColor: '#D92D3A' },
  meta: {
    marginTop: 6,
    color: '#62676E',
    fontFamily: fonts.regular,
    fontSize: 12,
  },
  location: {
    marginTop: 5,
    color: '#8A8F96',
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
