import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { useCallback, useEffect, useRef, useState } from 'react';
import {
  FlatList,
  Platform,
  Pressable,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import ActivityHeader from '../../components/activities/ActivityHeader';
import ActivitySearchField from '../../components/activities/ActivitySearchField';
import ActivitySelectCard from '../../components/activities/ActivitySelectCard';
import LoadingScreen from '../../components/common/LoadingScreen';
import { fonts } from '../../constants/theme';
import type { AppStackParamList } from '../../navigation/AppNavigator';
import { ApiError } from '../../services/api/apiClient';
import { getActivityCategories } from '../../services/api/workspaceService';
import type { ActivityCategory } from '../../types/workspace.types';

type Props = NativeStackScreenProps<AppStackParamList, 'AddActivity'>;

function messageFor(error: unknown): string {
  if (error instanceof ApiError) {
    return error.serverMessage || error.message;
  }
  return 'Activities could not be loaded.';
}

export default function ActivityCategoryScreen({ navigation }: Props) {
  const [categories, setCategories] = useState<ActivityCategory[] | null>(null);
  const [search, setSearch] = useState('');
  const [query, setQuery] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const requestId = useRef(0);
  const navigating = useRef(false);

  useEffect(() => {
    const timer = setTimeout(() => setQuery(search.trim()), 300);
    return () => clearTimeout(timer);
  }, [search]);

  const load = useCallback(async () => {
    const id = requestId.current + 1;
    requestId.current = id;
    setLoading(true);
    setError(null);
    try {
      const rows = await getActivityCategories(query);
      if (requestId.current === id) {
        setCategories(rows);
      }
    } catch (loadError) {
      if (requestId.current === id) {
        setError(messageFor(loadError));
      }
    } finally {
      if (requestId.current === id) {
        setLoading(false);
      }
    }
  }, [query]);

  useEffect(() => {
    void load();
  }, [load]);

  const openCategory = (category: ActivityCategory) => {
    if (navigating.current) {
      return;
    }
    navigating.current = true;
    setTimeout(() => {
      navigating.current = false;
    }, 700);
    navigation.navigate('ActivityItems', {
      categoryId: category.id,
      categoryCode: category.code,
      categoryName: category.name,
    });
  };

  const renderEmpty = () => {
    if (error) {
      return (
        <View style={styles.center}>
          <Text style={styles.errorText}>{error}</Text>
          <Pressable
            onPress={() => {
              void load();
            }}
            accessibilityRole="button"
            accessibilityLabel="Retry activity categories"
            style={styles.retry}
          >
            <Text style={styles.retryText}>Retry</Text>
          </Pressable>
        </View>
      );
    }
    return (
      <View style={styles.center}>
        <Text style={styles.emptyText}>
          {search ? 'No activities found' : 'No activities available'}
        </Text>
      </View>
    );
  };

  return (
    <SafeAreaView
      style={[styles.safeArea, Platform.OS === 'web' ? styles.webStatusBar : null]}
      edges={['top', 'left', 'right']}
      testID="activity-category-screen"
    >
      <ActivityHeader title="Select activity" onBack={() => navigation.goBack()} />
      <View style={styles.body}>
        <View style={styles.searchWrap}>
          <ActivitySearchField value={search} onChangeText={setSearch} variant="outlined" />
        </View>
        {loading && (categories?.length ?? 0) === 0 ? (
          <LoadingScreen testID="activity-categories-loading" />
        ) : (
          <FlatList
            data={categories ?? []}
            keyExtractor={(item) => item.id}
            renderItem={({ item }) => (
              <ActivitySelectCard
                label={item.name}
                variant="category"
                testID={`activity-category-${item.id}`}
                onPress={() => openCategory(item)}
              />
            )}
            contentContainerStyle={styles.list}
            keyboardShouldPersistTaps="handled"
            showsVerticalScrollIndicator={false}
            ListEmptyComponent={renderEmpty}
          />
        )}
      </View>
      {Platform.OS === 'web' ? <View style={styles.webNavBar} /> : null}
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: { flex: 1, backgroundColor: '#0F2430' },
  webStatusBar: { paddingTop: 42 },
  body: { flex: 1, backgroundColor: '#F3F5F8' },
  searchWrap: { marginTop: 9 },
  list: {
    paddingTop: 28,
    paddingBottom: 20,
    flexGrow: 1,
  },
  center: {
    flex: 1,
    minHeight: 220,
    alignItems: 'center',
    justifyContent: 'center',
    paddingHorizontal: 28,
    gap: 12,
  },
  errorText: {
    color: '#B3141A',
    fontFamily: fonts.regular,
    fontSize: 13,
    textAlign: 'center',
  },
  emptyText: {
    color: '#64748B',
    fontFamily: fonts.regular,
    fontSize: 14,
    textAlign: 'center',
  },
  retry: {
    paddingHorizontal: 18,
    paddingVertical: 9,
    borderRadius: 8,
    backgroundColor: '#EEF2F6',
  },
  retryText: { color: '#0F172A', fontFamily: fonts.bold, fontSize: 12.5 },
  webNavBar: { height: 48.5, backgroundColor: '#0F172A' },
});